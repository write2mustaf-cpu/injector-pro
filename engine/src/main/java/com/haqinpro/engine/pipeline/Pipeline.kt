package com.haqinpro.engine.pipeline

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.model.AnalysisReport
import com.haqinpro.core.model.FabPlacement
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.core.model.PayloadConfig
import com.haqinpro.core.model.Stage
import com.haqinpro.core.model.StageStatus
import com.haqinpro.core.model.TargetMode
import com.haqinpro.core.model.TriggerWhen
import com.haqinpro.core.model.ultimate.ProtectionLevel
import com.haqinpro.engine.protection.ProtectionCore
import com.haqinpro.core.util.IoUtils
import com.haqinpro.core.util.Formatters
import com.haqinpro.core.util.StorageProbe
import com.haqinpro.engine.analysis.ApkAnalyzer
import com.haqinpro.engine.analysis.UnpackedApk
import com.haqinpro.engine.dex.DexAnalyzer
import com.haqinpro.engine.dex.DexInjector
import com.haqinpro.engine.dex.InjectionScanner
import com.haqinpro.engine.log.EngineLogger
import com.haqinpro.engine.payload.PayloadBuilder
import com.haqinpro.engine.sign.ApkSignerWrapper
import com.haqinpro.engine.sign.SignOptions
import com.haqinpro.engine.sign.SigningKey
import com.haqinpro.engine.dex.InjectionAudit
import com.haqinpro.engine.dex.InjectionAuditor
import com.haqinpro.engine.verify.ApkVerifierWrapper
import com.haqinpro.engine.verify.PackageRepair
import com.haqinpro.engine.verify.VerifyReport
import java.io.File

data class PipelineRequest(
    val projectId: String,
    val inputApk: File,
    val spec: InjectionSpec,
    val workRoot: File,
    val outputFile: File,
    val signingKey: SigningKey,
    val signOptions: SignOptions = SignOptions(),
    val quickTest: Boolean = false,
    val keepWorkspace: Boolean = false,
    val protection: ProtectionLevel = ProtectionLevel.NONE,
    /** Reuse the aligned package from a previous attempt when nothing that affects it changed. */
    val allowResume: Boolean = true,
)

data class PipelineResult(
    val output: File,
    val analysis: AnalysisReport,
    val verification: VerifyReport,
    val repack: RepackStats,
    val signSchemes: List<String>,
    val payloadPackage: String,
    val injectedTargets: List<String>,
    val audit: InjectionAudit? = null,
    val durationMs: Long,
    val protection: ProtectionLevel = ProtectionLevel.NONE,
    val protectionNotes: List<String> = emptyList(),
    /** Stage the work was picked up from, or null when the package was built from scratch. */
    val resumedFrom: Stage? = null,
    /** The trial copy a quick-test run leaves next to the output, already verified on disk. */
    val trial: File? = null,
)

interface StageListener {
    fun onStage(stage: Stage, status: StageStatus, message: String, detail: String? = null)
}

/**
 * The processing line. Every stage is explicit, logged, and leaves its artifacts on
 * disk, so a failure at (for example) signing can be retried without repeating the
 * injection work.
 */
class Pipeline(
    private val payloadBuilder: PayloadBuilder,
    private val logger: EngineLogger,
    private val storage: StorageProbe,
    private val analyzer: ApkAnalyzer = ApkAnalyzer(),
    private val builder: ApkBuilder = ApkBuilder(),
    private val signer: ApkSignerWrapper = ApkSignerWrapper(),
    private val verifier: ApkVerifierWrapper = ApkVerifierWrapper(),
    private val repair: PackageRepair = PackageRepair(),
    private val auditor: InjectionAuditor = InjectionAuditor(),
) {

    fun execute(request: PipelineRequest, listener: StageListener): PipelineResult {
        val startedAt = System.currentTimeMillis()
        val workspace = File(request.workRoot, request.projectId)
        workspace.mkdirs()
        val dexWork = File(workspace, "dex")
        val unsignedApk = File(workspace, "unsigned.apk")
        val signedApk = File(workspace, "signed.apk")
        // Keep the original extension: container resolution depends on the archive layout,
        // and a renamed .apks must not be mistaken for a plain APK.
        val inputExtension = request.inputApk.extension.lowercase().ifBlank { "apk" }
        val localInput = File(workspace, "input.$inputExtension")

        // Refusing here is the cheapest failure in the whole line, but it must still leave a log
        // entry and no half-built project behind: the user sees the numbers, then a clean slate.
        val needed = estimateNeeded(request.inputApk)
        val usable = storage.availableBytes(workspace)
        try {
            IoUtils.requireFreeSpace(workspace, needed, usable)
        } catch (error: EngineException) {
            logger.error(
                "SELECTED",
                "مساحة غير كافية: المطلوب ${Formatters.bytes(needed)} والمتاح ${Formatters.bytes(usable)}",
            )
            IoUtils.deleteRecursively(workspace)
            throw error
        }

        val cache = ResumeCache(workspace)
        val fingerprint = if (request.allowResume) {
            runCatching { cache.fingerprint(request) }.getOrNull()
        } else {
            null
        }
        val resumed = fingerprint?.let { cache.load(it) }
        if (resumed == null) {
            cache.discardReason?.let { logger.warn("SIGNED", "$it") }
        }

        val signerDigest = sha256(request.signingKey.certificates.first().encoded)
        val protectionCore = ProtectionCore()

        var analysis: AnalysisReport
        var repack: RepackStats
        var planned: List<String>
        var injectedTargets: List<String>
        var hookClass: String
        var payloadPackage: String

        if (resumed != null) {
            cache.artifactFile.copyTo(unsignedApk, overwrite = true)
            analysis = resumed.analysis
            repack = resumed.repack.toStats()
            planned = resumed.targets
            injectedTargets = resumed.injectedTargets.ifEmpty { resumed.targets }
            hookClass = resumed.hookClass
            payloadPackage = resumed.payloadPackage
            RESUME_STAGES.forEach { skipped ->
                logger.info(skipped.name, "استئناف: ${skipped.labelAr} من نتيجة سابقة")
                listener.onStage(skipped, StageStatus.SKIPPED, skipped.labelAr, "استئناف")
            }
            logger.success(
                "SIGNED",
                "استُئنف البناء من حزمة محاذاة سابقة (${analysis.packageName}) — البدء من التوقيع",
            )
        } else {
            val input = stage(Stage.SELECTED, listener) {
                if (request.inputApk.absolutePath != localInput.absolutePath) {
                    request.inputApk.inputStream().use { inputStream ->
                        localInput.outputStream().use { output ->
                            IoUtils.copy(inputStream, output)
                        }
                    }
                }
                logger.info("SELECTED", "نسخ المدخل (${localInput.length()} بايت) إلى مساحة العمل")
                localInput
            }

            val unpacked = stage(Stage.UNPACKED, listener) {
                IoUtils.deleteRecursively(dexWork)
                val result = analyzer.unpack(input, workspace) { logger.info("UNPACKED", it) }
                logger.info(
                    "UNPACKED",
                    "الحزمة: ${result.manifest.packageName} · ${result.dexFiles.size} dex · " +
                        "${result.abis.size} معمارية · حاوية ${result.container}"
                )
                if (result.splitNames.isNotEmpty()) {
                    throw EngineException(
                        ErrorCode.SPLIT_APK,
                        "هذه حزمة مقسّمة (${result.splitNames.size} جزء إضافي: " +
                            "${result.splitNames.take(3).joinToString()}). تعديل الجزء الأساسي وحده ينتج حزمة " +
                            "لا تُثبَّت فوق التطبيق الأصلي. وحّد الأجزاء أولاً: " +
                            "bundletool build-apks --mode=universal --bundle=app.aab --output=app.apks ثم اختر app.apks."
                    )
                }
                result
            }

            val report = stage(Stage.ANALYZED, listener) {
                val report = analyzer.analyze(unpacked) { logger.info("ANALYZED", it) }
                report.blockers.forEach { logger.warn("ANALYZED", "${it.titleAr}: ${it.detailAr}") }
                report
            }

            val plan = stage(Stage.CONFIGURED, listener) { buildPlan(request.spec, report, request.projectId) }

            val injection = stage(Stage.INJECTED, listener) {
                inject(unpacked, plan, dexWork, request.protection, signerDigest)
            }

            val stats = stage(Stage.BUILT, listener) {
                IoUtils.deleteRecursively(unsignedApk)
                val pageAlignment = 16 * 1024
                val request = RepackRequest(
                    input = unpacked.sourceApk,
                    output = unsignedApk,
                    replacements = injection.replacements,
                    additions = mapOf(plan.payloadDexName to injection.payloadDex),
                    removals = injection.removals,
                    stripSignatures = true,
                    pageAlignment = pageAlignment,
                )
                val stats = try {
                    builder.build(request)
                } catch (error: EngineException) {
                    if (!error.isRepackRecoverable()) throw error
                    logger.warn(
                        "BUILT",
                        "فشل التغليف المباشر (${error.code.code})؛ إعادة المحاولة باستراتيجية إعادة الترميز الكامل"
                    )
                    IoUtils.deleteRecursively(unsignedApk)
                    builder.build(request.copy(normalize = true))
                }
                logger.info("BUILT", "أُعيد بناء الحزمة: ${stats.entryCount} مدخل، ${stats.bytes} بايت")
                stats
            }

            stage(Stage.ALIGNED, listener) {
                val blocking = verifier.inspectStructure(unsignedApk, report.targetSdk).filter { it.fatal }
                if (blocking.isNotEmpty() && repair.canRepair(blocking)) {
                    val repairedFile = File(workspace, "repaired.apk")
                    val repairReport = repair.repair(unsignedApk, repairedFile, report.targetSdk)
                    if (repairReport.success) {
                        repairedFile.copyTo(unsignedApk, overwrite = true)
                        repairReport.repaired.forEach { logger.warn("ALIGNED", "إصلاح بنيوي: $it") }
                    } else {
                        logger.warn(
                            "ALIGNED",
                            "تعذّر إصلاح ${repairReport.remaining.size} عائقاً: " +
                                repairReport.remaining.joinToString("؛ ") { it.message },
                        )
                    }
                }
                val misaligned = ApkBuilder.misalignedEntries(unsignedApk)
                if (misaligned.isNotEmpty()) {
                    logger.warn("ALIGNED", "${misaligned.size} مدخل غير محاذ، إعادة بناء")
                    builder.build(
                        RepackRequest(
                            input = unsignedApk,
                            output = File(workspace, "aligned.apk"),
                            stripSignatures = false,
                            pageAlignment = 16 * 1024,
                        )
                    )
                    File(workspace, "aligned.apk").copyTo(unsignedApk, overwrite = true)
                    val again = ApkBuilder.misalignedEntries(unsignedApk)
                    if (again.isNotEmpty()) {
                        throw EngineException(ErrorCode.ALIGN_FAILED, "${again.size} مدخل")
                    }
                }
                logger.info("ALIGNED", "جميع المدخلات محاذاة على 4KB/16KB")
                stats
            }
            analysis = report
            repack = stats
            planned = (plan.targets + listOfNotNull(plan.applicationTarget) +
                plan.attachTargets + plan.menuTargets + plan.resumeTargets).distinct()
            injectedTargets = plan.targets
            hookClass = plan.hookClass
            payloadPackage = plan.payloadPackage
            if (fingerprint != null) {
                cache.save(
                    ResumeRecord(
                        fingerprint = fingerprint,
                        analysis = analysis,
                        repack = RepackSnapshot.of(repack),
                        payloadPackage = payloadPackage,
                        hookClass = hookClass,
                        targets = planned,
                        injectedTargets = injectedTargets,
                    ),
                    unsignedApk,
                )
            }
        }


        val signResult = stage(Stage.SIGNED, listener) {
            IoUtils.deleteRecursively(signedApk)
            val result = signer.sign(
                unsignedApk,
                signedApk,
                request.signingKey,
                request.signOptions.copy(minSdk = maxOf(analysis.minSdk, 21)),
            )
            logger.info("SIGNED", "وُقّعت الحزمة: ${result.schemes.joinToString(", ")}")
            result
        }

        // Quick test delivers a trial copy first: everything from here on reads the file that
        // will actually be installed, not a private working copy.
        val trial = if (request.quickTest) {
            val file = File(
                request.outputFile.parentFile,
                request.outputFile.nameWithoutExtension + "-trial.apk",
            )
            file.parentFile?.mkdirs()
            signedApk.copyTo(file, overwrite = true)
            logger.success(
                "SIGNED",
                "نسخة الاختبار: ${file.absolutePath} — ثبّتها وتأكد من ظهور الدايلوك أو الزر قبل التسليم",
            )
            file
        } else {
            null
        }
        val verifiedFile = trial ?: signedApk

        val verification = stage(Stage.VERIFIED, listener) {
            val report = verifier.verify(
                verifiedFile,
                maxOf(analysis.minSdk, 21),
                checkCrc = true,
                targetSdk = analysis.targetSdk,
            )
            if (!report.valid) {
                logger.error("VERIFIED", report.summaryAr())
                throw EngineException(ErrorCode.VERIFY_FAILED, report.errors.firstOrNull())
            }
            logger.success("VERIFIED", report.summaryAr())

            val audit = auditor.audit(
                apk = verifiedFile,
                targets = planned,
                hookClass = hookClass,
                expectedPackage = payloadPackage,
                // Encrypted settings cannot be decoded here; the protection audit covers them.
                configRequired = request.protection == ProtectionLevel.NONE,
            )
            if (!audit.ok) {
                logger.error("VERIFIED", audit.summaryAr())
                throw EngineException(
                    ErrorCode.VERIFY_FAILED,
                    audit.summaryAr() + " — أعد البناء بعد تعطيل الحقن في هذا الهدف أو اختر هدفاً آخر",
                )
            }
            logger.success("VERIFIED", audit.summaryAr())
            report to audit
        }

        request.outputFile.parentFile?.mkdirs()
        verifiedFile.copyTo(request.outputFile, overwrite = true)
        logger.success("VERIFIED", "الحزمة النهائية: ${request.outputFile.absolutePath}")

        if (!request.keepWorkspace) {
            IoUtils.deleteRecursively(dexWork)
            IoUtils.deleteRecursively(unsignedApk)
            cache.clear()
        }

        val protectionNotes = protectionCore.audit(
            level = request.protection,
            payloadPackage = payloadPackage,
            meta = readMetaData(request.outputFile),
            signerSha256 = signerDigest,
        )
        protectionNotes.forEach { logger.warn("VERIFIED", it) }
        return PipelineResult(
            output = request.outputFile,
            analysis = analysis,
            verification = verification.first,
            audit = verification.second,
            repack = repack,
            signSchemes = signResult.schemes,
            payloadPackage = payloadPackage,
            injectedTargets = injectedTargets,
            durationMs = System.currentTimeMillis() - startedAt,
            protection = request.protection,
            protectionNotes = protectionNotes,
            resumedFrom = if (resumed != null) Stage.SIGNED else null,
            trial = trial,
        )
    }

    private fun readMetaData(apk: File): Map<String, String> = runCatching {
        com.haqinpro.engine.zip.ZipArchive.open(apk).use { archive ->
            val entry = archive.entry("AndroidManifest.xml") ?: return@use emptyMap()
            com.haqinpro.engine.axml.AndroidManifest.parse(archive.read(entry)).metaData()
        }
    }.getOrElse { emptyMap() }

    private fun sha256(bytes: ByteArray): String =
        com.haqinpro.core.util.Hashing.sha256Hex(bytes)

    data class Plan(
        val token: String,
        val payloadPackage: String,
        val payloadDexName: String,
        val hookClass: String,
        val targets: List<String>,
        val applicationTarget: String?,
        val resumeTargets: Set<String>,
        /** Payload Application class registered when the host declares none. */
        val syntheticApp: String?,
        val attachTargets: Set<String>,
        val menuTargets: Set<String>,
        val removals: Set<String>,
        val strippedDex: Map<String, ByteArray>,
        val pageActivity: String?,
        val removePrevious: Boolean,
        val previousInjections: List<InjectionScanner.Found>,
        val config: PayloadConfig,
        val metaKey: String,
    )

    data class InjectionOutput(
        val replacements: Map<String, ByteArray>,
        val payloadDex: ByteArray,
        val removals: Set<String> = emptySet(),
    )

    private fun buildPlan(spec: InjectionSpec, analysis: AnalysisReport, projectId: String): Plan {
        val token = PayloadBuilder.tokenFor(analysis.packageName, analysis.versionCode, projectId)
        val payloadPackage = payloadBuilder.payloadPackage(token)
        val hookClass = payloadBuilder.hookClass(token)

        val targets: List<String> = when (spec.target.mode) {
            TargetMode.LAUNCHER -> listOfNotNull(analysis.launcherActivity?.name)
                .ifEmpty {
                    throw EngineException(
                        ErrorCode.ACTIVITY_NOT_FOUND,
                        "لا توجد شاشة رئيسية معلنة؛ اختر «كل الشاشات» أو شاشة محددة."
                    )
                }
            TargetMode.SPECIFIC -> spec.target.activities.ifEmpty {
                throw EngineException(ErrorCode.CONFIG_INVALID, "لم يتم اختيار أي شاشة")
            }
            TargetMode.ALL -> analysis.activities.map { it.name }
            TargetMode.APPLICATION -> emptyList()
        }
        if (spec.fab.enabled && spec.fab.placement == FabPlacement.MENU &&
            spec.target.mode == TargetMode.APPLICATION
        ) {
            throw EngineException(
                ErrorCode.CONFIG_INVALID,
                "عنصر القائمة يُضاف إلى شاشة، لا إلى Application. اختر «الشاشة الرئيسية» أو شاشة محددة."
            )
        }
        val trigger = spec.dialog?.whenTrigger
        val appLevelTrigger = trigger == TriggerWhen.APP_OPEN || trigger == TriggerWhen.BACKGROUND
        val applicationTarget = when {
            spec.target.mode == TargetMode.APPLICATION -> analysis.applicationClass
            appLevelTrigger -> analysis.applicationClass
            else -> null
        }
        // No Application class in the host: the payload ships its own, registered through the
        // manifest, so app-level triggers still fire instead of failing the build.
        val syntheticApp = if (applicationTarget == null &&
            (spec.target.mode == TargetMode.APPLICATION || appLevelTrigger)
        ) {
            "$payloadPackage.${PayloadConfig.PAYLOAD_APPLICATION}"
        } else {
            null
        }
        if (spec.isEmpty()) {
            throw EngineException(ErrorCode.CONFIG_INVALID, "لا يوجد دايلوك ولا زر ولا قفل ولا صفحة للحقن")
        }
        val dialog = spec.dialog
        if (dialog != null && dialog.title.isBlank() && dialog.message.isBlank()) {
            throw EngineException(ErrorCode.CONFIG_INVALID, "الدايلوك بلا عنوان أو نص")
        }
        if (spec.lock.enabled && !spec.lock.hasPassword) {
            throw EngineException(ErrorCode.CONFIG_INVALID, "القفل مفعّل بلا كلمة مرور")
        }
        if (spec.page.enabled && spec.page.title.isBlank() && spec.page.message.isBlank()) {
            throw EngineException(ErrorCode.CONFIG_INVALID, "الصفحة بلا عنوان أو نص")
        }

        val config = PayloadConfig.build(spec, payloadPackage, targets)
        val nextDex = analysis.dexFiles.size + 1
        val resumeTargets = if (trigger == TriggerWhen.RESUME) targets.toSet() else emptySet()
        val attachTargets = if (spec.lock.enabled) targets.toSet() else emptySet()
        val menuTargets = if (spec.fab.enabled && spec.fab.placement == FabPlacement.MENU) {
            targets.toSet()
        } else {
            emptySet()
        }
        val pageActivity = if (spec.page.enabled) "$payloadPackage.${PayloadConfig.PAGE_ACTIVITY}" else null
        return Plan(
            token = token,
            payloadPackage = payloadPackage,
            payloadDexName = "classes$nextDex.dex",
            hookClass = hookClass,
            targets = targets,
            applicationTarget = applicationTarget,
            resumeTargets = resumeTargets,
            syntheticApp = syntheticApp,
            attachTargets = attachTargets,
            menuTargets = menuTargets,
            removals = emptySet(),
            strippedDex = emptyMap(),
            pageActivity = pageActivity,
            removePrevious = spec.target.removePrevious,
            previousInjections = emptyList(),
            config = config,
            metaKey = payloadPackage + PayloadConfig.META_SUFFIX,
        )
    }

    private fun inject(
        unpacked: UnpackedApk,
        plan: Plan,
        dexWork: File,
        protection: ProtectionLevel,
        signerDigest: String,
    ): InjectionOutput {
        val manifest = unpacked.manifest
        val previous = InjectionScanner.scan(manifest.metaDataNames(), unpacked.dexFiles)
        val removals = mutableSetOf<String>()
        val stripped = mutableMapOf<String, ByteArray>()
        if (previous.isNotEmpty()) {
            logger.warn(
                "INJECTED",
                "حقن سابق: " + previous.joinToString(" ، ") { it.summaryAr }
            )
        }
        if (previous.isNotEmpty() && plan.removePrevious) {
            val packages = previous.map { it.packageName }.toSet()
            stripped.putAll(InjectionScanner.strip(unpacked.dexFiles, packages))
            previous.forEach { found ->
                removals.addAll(found.payloadDexFiles)
                manifest.removeMetaDataWhere { key -> found.metaKeys.contains(key) }
                if (found.packageName == plan.payloadPackage) {
                    manifest.removeActivity(found.packageName + "." + PayloadConfig.PAGE_ACTIVITY)
                }
            }
            logger.info(
                "INJECTED",
                "أُزيل الحقن السابق: ${removals.size} dex · ${stripped.size} ملف معدّل"
            )
        }

        val protectionCore = ProtectionCore()
        val configJson = plan.config.toJson()
        val storedConfig = protectionCore.encodeConfig(configJson, protection, plan.payloadPackage)
        manifest.addMetaData(plan.metaKey, storedConfig)
        protectionCore.signatureDigest(protection, signerDigest)?.let { digest ->
            manifest.addMetaData(protectionCore.signatureKey(plan.payloadPackage), digest)
            logger.info("INJECTED", "بصمة توقيع مدمجة للتحقق من العبث: ${digest.take(16)}…")
        }
        if (protection.level >= ProtectionLevel.STANDARD.level) {
            logger.info(
                "INJECTED",
                "إعدادات الحمولة مشفّرة (${protection.titleAr}) — ${storedConfig.length} حرفاً",
            )
        }
        if (plan.syntheticApp != null) {
            manifest.setApplicationName(plan.syntheticApp)
            logger.info("INJECTED", "سُجّلت Application من الحمولة: ${plan.syntheticApp}")
        }
        if (plan.pageActivity != null) {
            manifest.addActivity(plan.pageActivity, exported = false)
            logger.info("INJECTED", "سُجّلت الصفحة المحقونة: ${plan.pageActivity}")
        }
        if (plan.config.lock?.bio == true) {
            manifest.addPermission("android.permission.USE_BIOMETRIC")
        }
        val manifestBytes = manifest.toBytes()

        val replacements = mutableMapOf<String, ByteArray>()
        replacements.putAll(stripped)
        replacements["AndroidManifest.xml"] = manifestBytes

        val remaining = plan.targets.toMutableSet()
        for ((name, file) in unpacked.dexFiles) {
            // Stripped dex (previous payload removed) must be the base for new injection.
            val bytes = replacements[name] ?: file.readBytes()
            val inDex = plan.targets.map { DexAnalyzer.descriptorOf(it) }.filter { descriptor ->
                try {
                    DexAnalyzer.containsClass(file, descriptor)
                } catch (error: Throwable) {
                    logger.warn("INJECTED", "تعذر فحص $name: ${error.javaClass.simpleName} ${error.message}")
                    false
                }
            }.toSet()
            val appInDex = plan.applicationTarget
                ?.let { DexAnalyzer.descriptorOf(it) }
                ?.takeIf { descriptor ->
                    runCatching { DexAnalyzer.containsClass(file, descriptor) }.getOrDefault(false)
                }
            if (inDex.isEmpty() && appInDex == null) continue
            if (!DexInjector.hasMethodRoom(bytes)) {
                throw EngineException(ErrorCode.METHOD_LIMIT, name)
            }
            val result = DexInjector.inject(
                dexBytes = bytes,
                hookClass = plan.hookClass,
                targets = inDex,
                applicationTargets = setOfNotNull(appInDex),
                attachTargets = inDex.filter { plan.attachTargets.contains(DexAnalyzer.classNameOf(it)) }
                    .toSet(),
                menuTargets = inDex.filter { plan.menuTargets.contains(DexAnalyzer.classNameOf(it)) }
                    .toSet(),
                resumeTargets = inDex.filter { plan.resumeTargets.contains(DexAnalyzer.classNameOf(it)) }
                    .toSet(),
            )
            if (result.injectedClasses.isNotEmpty()) {
                replacements[name] = result.dex
                remaining.removeAll(result.injectedClasses.map { DexAnalyzer.classNameOf(it) })
                logger.info(
                    "INJECTED",
                    "$name: ${result.injectedClasses.size} نقطة حقن" +
                        if (result.createdMethods.isNotEmpty()) " (أُنشئت onCreate في ${result.createdMethods.size})" else ""
                )
            }
        }
        if (remaining.isNotEmpty()) {
            throw EngineException(
                ErrorCode.ACTIVITY_NOT_FOUND,
                remaining.take(3).joinToString() + " | " +
                    logger.snapshot().takeLast(5).joinToString(" ; ") { it.message }
            )
        }
        if (plan.applicationTarget != null && replacements.size == 1) {
            throw EngineException(ErrorCode.ACTIVITY_NOT_FOUND, plan.applicationTarget)
        }
        if (plan.syntheticApp != null && replacements["AndroidManifest.xml"] == null) {
            throw EngineException(ErrorCode.ACTIVITY_NOT_FOUND, plan.syntheticApp)
        }

        val payloadDex = payloadBuilder.buildDex(plan.token)
        dexWork.mkdirs()
        File(dexWork, plan.payloadDexName).writeBytes(payloadDex)
        logger.info("INJECTED", "الحمولة: ${plan.payloadDexName} (${payloadDex.size} بايت) باسم ${plan.payloadPackage}")
        return InjectionOutput(replacements, payloadDex, removals)
    }

    private fun estimateNeeded(input: File): Long {
        val size = if (input.exists()) input.length() else 0L
        return size * 3 + 96L * 1024 * 1024
    }

    /** Entry-level packaging faults can be cured by re-encoding; everything else is not retried. */
    private fun EngineException.isRepackRecoverable(): Boolean = code == ErrorCode.BUILD_FAILED ||
        code == ErrorCode.ZIP_CORRUPT ||
        code == ErrorCode.ZIP_DUPLICATE_ENTRY ||
        code == ErrorCode.ZIP_ENCRYPTED

    private companion object {
        /** Stages a resume can skip: everything up to and including the aligned package. */
        val RESUME_STAGES = listOf(
            Stage.SELECTED,
            Stage.UNPACKED,
            Stage.ANALYZED,
            Stage.CONFIGURED,
            Stage.INJECTED,
            Stage.BUILT,
            Stage.ALIGNED,
        )
    }

    private fun <T> stage(stage: Stage, listener: StageListener, block: () -> T): T {
        listener.onStage(stage, StageStatus.STARTED, stage.labelAr)
        val start = System.currentTimeMillis()
        try {
            val result = block()
            val elapsed = System.currentTimeMillis() - start
            logger.success(stage.name, "${stage.labelAr} (${elapsed}ms)")
            listener.onStage(stage, StageStatus.SUCCEEDED, stage.labelAr, "${elapsed}ms")
            return result
        } catch (error: Throwable) {
            val engineError = error as? EngineException
                ?: EngineException.wrap(ErrorCode.UNKNOWN, error, error.message)
            logger.error(stage.name, "${engineError.code.code} ${engineError.info.titleAr}: ${engineError.detail ?: ""}")
            listener.onStage(stage, StageStatus.FAILED, engineError.info.titleAr, engineError.detail)
            throw engineError
        }
    }
}
