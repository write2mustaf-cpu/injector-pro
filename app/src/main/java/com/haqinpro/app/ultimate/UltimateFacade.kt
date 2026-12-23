package com.haqinpro.app.ultimate

import android.content.Context
import com.haqinpro.app.R
import dagger.hilt.android.qualifiers.ApplicationContext
import com.haqinpro.app.data.SettingsRepository
import com.haqinpro.app.engine.Workspace
import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.model.ultimate.CloneSpec
import com.haqinpro.core.model.ultimate.InspectorReport
import com.haqinpro.core.model.ultimate.ManifestChange
import com.haqinpro.core.model.ultimate.ManifestEdit
import com.haqinpro.core.model.ultimate.ProtectionLevel
import com.haqinpro.core.model.ultimate.SignatureInspection
import com.haqinpro.engine.arsc.ArscReader
import com.haqinpro.engine.axml.AndroidManifest
import com.haqinpro.engine.clone.Cloner
import com.haqinpro.engine.dex.DexEditor
import com.haqinpro.engine.inspect.Inspector
import com.haqinpro.engine.manifest.ManifestEditor
import com.haqinpro.engine.pipeline.ApkBuilder
import com.haqinpro.engine.pipeline.RepackRequest
import com.haqinpro.engine.protection.ProtectionCore
import com.haqinpro.engine.sign.ApkSignerWrapper
import com.haqinpro.engine.sign.KeyStoreManager
import com.haqinpro.engine.sign.SignOptions
import com.haqinpro.engine.sign.SignatureInspector
import com.haqinpro.engine.sign.SigningKey
import com.haqinpro.engine.tasks.TaskRegistry
import com.haqinpro.engine.verify.ApkVerifierWrapper
import com.haqinpro.engine.verify.VerifyReport
import com.haqinpro.engine.zip.ZipArchive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Entry point for the Ultimate tools. Each call runs on the IO dispatcher, is wrapped in a
 * [TaskRegistry] snapshot, and returns either a result or a typed [EngineException] that the UI
 * renders as an Arabic panel with a fix.
 */
@Singleton
class UltimateFacade @Inject constructor(
    @ApplicationContext private val context: Context,
    private val workspace: Workspace,
    private val settings: SettingsRepository,
    private val keyStore: KeyStoreManager,
    val tasks: TaskRegistry,
) {

    /** Explains a silent key fallback; the UI shows it next to the result. */
    @Volatile
    var keyNote: String? = null
        private set

    private val inspector = Inspector()
    private val manifestEditor = ManifestEditor()
    private val dexEditor = DexEditor()
    private val cloner = Cloner()
    private val signatures = SignatureInspector()
    private val builder = ApkBuilder()
    private val signer = ApkSignerWrapper()
    private val verifier = ApkVerifierWrapper()
    private val protection = ProtectionCore()

    data class DexResult(
        val output: File,
        val patched: Int,
        val sites: List<String>,
        val validation: List<String>,
        val verify: VerifyReport,
    )

    data class ManifestResult(
        val output: File,
        val changes: List<ManifestChange>,
        val warnings: List<String>,
        val verify: VerifyReport,
    )

    data class ProtectionAudit(
        val level: ProtectionLevel,
        val problems: List<String>,
        val payloadPackages: List<String>,
    )

    suspend fun inspect(file: File): InspectorReport = io {
        tasks.run(
            context.getString(R.string.ult_task_inspect),
            context.getString(R.string.ult_desc_inspect, file.name),
            inputBytes = { file.length() },
        ) { progress ->
            progress.stage(context.getString(R.string.ult_stage_read_structure), 0.2f)
            val report = inspector.inspect(file) {
                progress.stage(context.getString(R.string.ult_stage_analyze_dex), 0.6f)
            }
            progress.stage(context.getString(R.string.ult_stage_done), 1f)
            report
        }
    }

    suspend fun exportReport(report: InspectorReport): File = io {
        val target = File(workspace.outputs, "inspect-${report.packageName}-${report.versionCode}.txt")
        target.writeText(inspector.exportText(report))
        target
    }

    fun search(report: InspectorReport, query: String): List<String> = inspector.search(report, query)

    suspend fun inspectSignature(file: File): SignatureInspection = io {
        tasks.run(
            context.getString(R.string.ult_task_signature),
            context.getString(R.string.ult_desc_signature, file.name),
        ) { signatures.inspect(file) }
    }

    suspend fun compareSignatures(installed: File, candidate: File): String = io {
        signatures.compare(signatures.inspect(installed), signatures.inspect(candidate)).summaryAr
    }

    suspend fun previewManifest(file: File, edit: ManifestEdit): List<String> = io {
        val bytes = manifestBytes(file)
        val issues = manifestEditor.validate(bytes, edit)
        val outcome = manifestEditor.preview(bytes, edit)
        issues + outcome.warnings + outcome.changes.map { "${it.what}: ${it.before} ← ${it.after}" }
    }

    suspend fun applyManifest(file: File, edit: ManifestEdit): ManifestResult = io {
        val key = signingKey()
        tasks.run(
            "manifest",
            context.getString(R.string.ult_desc_manifest, file.name),
            inputBytes = { file.length() },
        ) { progress ->
            progress.stage(context.getString(R.string.ult_stage_read_manifest), 0.15f)
            val outcome = manifestEditor.apply(manifestBytes(file), edit)
            if (outcome.changes.isEmpty()) {
                throw EngineException(
                    ErrorCode.CONFIG_INVALID,
                    outcome.warnings.joinToString("; ")
                        .ifBlank { context.getString(R.string.ult_manifest_no_change) },
                )
            }
            progress.stage(context.getString(R.string.ult_stage_rebuild), 0.45f)
            val output = outputFile(file, "manifest")
            val verify = repackAndSign(file, output, mapOf("AndroidManifest.xml" to outcome.bytes), key)
            progress.stage(context.getString(R.string.ult_stage_done), 1f)
            ManifestResult(output, outcome.changes, outcome.warnings, verify)
        }
    }

    suspend fun clone(file: File, spec: CloneSpec): Cloner.Result = io {
        val key = signingKey()
        tasks.run(
            "clone",
            context.getString(R.string.ult_desc_clone, file.name),
            inputBytes = { file.length() },
        ) { progress ->
            progress.stage(context.getString(R.string.ult_stage_identity), 0.3f)
            val result = cloner.clone(
                input = file,
                output = outputFile(file, spec.packageName.substringAfterLast('.')),
                spec = spec,
                key = key,
            ) { progress.stage(context.getString(R.string.ult_task_signature), 0.8f) }
            progress.stage(context.getString(R.string.ult_stage_done), 1f)
            result
        }
    }

    suspend fun dexClasses(file: File, filter: String?): List<com.haqinpro.core.model.ultimate.DexClassRow> =
        io {
            val (name, bytes) = primaryDex(file)
            dexEditor.classes(name, bytes, filter)
        }

    suspend fun dexStrings(file: File, query: String): List<com.haqinpro.core.model.ultimate.StringHit> = io {
        val (name, bytes) = primaryDex(file)
        dexEditor.searchStrings(name, bytes, query)
    }

    suspend fun dexCalls(file: File, callee: String): List<com.haqinpro.core.model.ultimate.DexCallSite> = io {
        val (name, bytes) = primaryDex(file)
        dexEditor.findCalls(name, bytes, callee)
    }

    suspend fun dexSmali(file: File, className: String): String = io {
        val (_, bytes) = primaryDex(file)
        dexEditor.smali(bytes, className)
    }

    suspend fun removeCalls(file: File, callee: String): DexResult = io {
        editDex(file, context.getString(R.string.ult_edit_remove_calls)) { name, bytes ->
            dexEditor.removeCalls(name, bytes, callee)
        }
    }

    suspend fun injectLogging(file: File, targetClass: String, method: String, level: String): DexResult =
        io {
            editDex(file, context.getString(R.string.ult_edit_log)) { name, bytes ->
                dexEditor.injectLogging(name, bytes, listOf(targetClass to method), level)
            }
        }

    suspend fun stripLogging(file: File): DexResult = io {
        editDex(file, context.getString(R.string.ult_edit_strip_log)) { name, bytes ->
            dexEditor.stripLogging(name, bytes)
        }
    }

    suspend fun manifestText(file: File): String = io {
        AndroidManifest.parse(manifestBytes(file)).toXmlString()
    }

    suspend fun resourceNames(file: File, type: String): List<String> = io {
        ZipArchive.open(file).use { archive ->
            val entry = archive.entry("resources.arsc") ?: return@use emptyList()
            ArscReader.parse(archive.read(entry)).namesOf(type)
        }
    }

    /** Reads what protection level a built package actually carries. */
    suspend fun auditProtection(file: File): ProtectionAudit = io {
        val meta = ZipArchive.open(file).use { archive ->
            val entry = archive.entry("AndroidManifest.xml") ?: return@use emptyMap()
            AndroidManifest.parse(archive.read(entry)).metaData()
        }
        val payloadKeys = meta.keys.filter { it.endsWith(".CONFIG") }
        if (payloadKeys.isEmpty()) {
            return@io ProtectionAudit(ProtectionLevel.NONE, emptyList(), emptyList())
        }
        val payloadPackage = payloadKeys.first().removeSuffix(".CONFIG")
        val level = when {
            meta.containsKey("$payloadPackage.SIG") -> ProtectionLevel.HARDENED
            meta[payloadKeys.first()]?.startsWith("~") == true -> ProtectionLevel.STANDARD
            else -> ProtectionLevel.LIGHT
        }
        val problems = protection.audit(level, payloadPackage, meta, signatures.signerDigest(file))
        ProtectionAudit(level, problems, listOf(payloadPackage))
    }

    private suspend fun editDex(
        file: File,
        title: String,
        edit: (String, ByteArray) -> DexEditor.PatchResult,
    ): DexResult = io {
        val key = signingKey()
        tasks.run("dex", "$title — ${file.name}", inputBytes = { file.length() }) { progress ->
            progress.stage(context.getString(R.string.ult_stage_read_dex), 0.2f)
            val (name, bytes) = primaryDex(file)
            val result = edit(name, bytes)
            if (!result.changed) {
                throw EngineException(
                    ErrorCode.DEX_EDIT_FAILED,
                    result.validation.joinToString("; ")
                        .ifBlank { context.getString(R.string.ult_no_change) },
                )
            }
            progress.stage(context.getString(R.string.ult_stage_rebuild_sign), 0.6f)
            val output = outputFile(file, "dex")
            val verify = repackAndSign(file, output, mapOf(name to result.bytes), key)
            progress.stage(context.getString(R.string.ult_stage_done), 1f)
            DexResult(output, result.patched, result.sites, result.validation, verify)
        }
    }

    private fun repackAndSign(
        input: File,
        output: File,
        replacements: Map<String, ByteArray>,
        key: SigningKey,
    ): VerifyReport {
        val unsigned = File(output.parentFile, output.name + ".unsigned")
        if (unsigned.exists()) unsigned.delete()
        if (output.exists()) output.delete()
        try {
            builder.build(
                RepackRequest(
                    input = input,
                    output = unsigned,
                    replacements = replacements,
                    stripSignatures = true,
                ),
            )
            signer.sign(
                input = unsigned,
                output = output,
                key = key,
                options = SignOptions(v1 = true, v2 = true, v3 = true, minSdk = 24),
            )
        } finally {
            // A failed build or sign must not leave a half-written package behind.
            unsigned.delete()
        }
        val report = verifier.verify(output)
        if (!report.valid) {
            throw EngineException(ErrorCode.VERIFY_FAILED, report.errors.joinToString("; "))
        }
        return report
    }

    private fun primaryDex(file: File): Pair<String, ByteArray> = ZipArchive.open(file).use { archive ->
        val entry = archive.entries.firstOrNull {
            it.name == "classes.dex" ||
                (it.name.startsWith("classes") && it.name.endsWith(".dex") && !it.name.contains('/'))
        } ?: throw EngineException(
            ErrorCode.NO_DEX,
            context.getString(R.string.ult_no_dex, file.name),
        )
        entry.name to archive.read(entry)
    }

    private fun manifestBytes(file: File): ByteArray = ZipArchive.open(file).use { archive ->
        val entry = archive.entry("AndroidManifest.xml")
            ?: throw EngineException(
                ErrorCode.MANIFEST_MISSING,
                context.getString(R.string.ult_no_manifest, file.name),
            )
        archive.read(entry)
    }

    private fun outputFile(input: File, suffix: String): File {
        val base = input.nameWithoutExtension.take(40)
        return File(workspace.outputs, "$base-$suffix-signed.apk")
    }

    private suspend fun signingKey(): SigningKey {
        val value = runCatching { settings.settings.first() }.getOrNull()
        val path = value?.defaultKeyPath
        if (path != null) {
            val file = File(path)
            if (!file.exists()) {
                keyNote = context.getString(R.string.ult_key_missing, file.name)
                return keyStore.defaultKey()
            }
            val loaded = runCatching {
                keyStore.readKey(
                    file,
                    KeyStoreManager.DEFAULT_PASSWORD.toCharArray(),
                    value.defaultKeyAlias,
                )
            }
            loaded.onSuccess { return it }
            keyNote = context.getString(
                    R.string.ult_key_unreadable,
                    loaded.exceptionOrNull()?.message.orEmpty(),
                )
        }
        keyNote = null
        return keyStore.defaultKey()
    }

    private suspend fun <T> io(block: suspend () -> T): T = withContext(Dispatchers.IO) { block() }
}
