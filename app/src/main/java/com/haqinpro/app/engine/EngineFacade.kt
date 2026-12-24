package com.haqinpro.app.engine

import android.content.Context
import com.haqinpro.app.R
import dagger.hilt.android.qualifiers.ApplicationContext
import com.haqinpro.app.data.ProjectRepository
import com.haqinpro.app.data.SettingsRepository
import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCatalog
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.error.ErrorInfo
import com.haqinpro.core.model.AnalysisReport
import com.haqinpro.core.model.Stage
import com.haqinpro.core.model.StageStatus
import com.haqinpro.engine.install.ApkInstaller
import com.haqinpro.engine.log.EngineLogger
import com.haqinpro.engine.pipeline.Pipeline
import com.haqinpro.engine.pipeline.PipelineRequest
import com.haqinpro.engine.pipeline.PipelineResult
import com.haqinpro.engine.pipeline.StageListener
import com.haqinpro.engine.sign.KeyStoreManager
import com.haqinpro.engine.sign.SignOptions
import com.haqinpro.engine.sign.SigningKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import com.haqinpro.core.util.IoUtils
import com.haqinpro.core.util.JsonCodec
import com.haqinpro.engine.analysis.ApkAnalyzer
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import com.haqinpro.app.ui.errors.ErrorText

class Workspace(val root: File, val outputs: File) {
    fun projectDir(projectId: String): File = File(root, projectId).apply { mkdirs() }

    /** Keeps one untouched copy of the input package so the user can always roll back. */
    fun keepOriginal(projectId: String, input: File): File? {
        if (!input.exists()) return null
        val target = File(projectDir(projectId), ORIGINAL_NAME)
        if (target.exists() && target.length() == input.length()) return target
        input.inputStream().use { source ->
            target.outputStream().use { sink -> source.copyTo(sink, DEFAULT_BUFFER_SIZE) }
        }
        return target
    }

    fun originalApk(projectId: String): File? =
        File(projectDir(projectId), ORIGINAL_NAME).takeIf { it.exists() && it.length() > 0 }

    fun outputFile(name: String): File {
        outputs.mkdirs()
        val safe = name.replace(Regex("[^\\p{L}\\p{N}._-]"), "_").take(64).ifBlank { "haqin" }
        return File(outputs, "$safe-signed.apk")
    }

}

data class BuildState(
    val projectId: String? = null,
    val running: Boolean = false,
    val stage: Stage = Stage.SELECTED,
    val status: StageStatus? = null,
    val message: String = "",
    val detail: String? = null,
    val result: PipelineResult? = null,
    val error: ErrorInfo? = null,
    val errorDetail: String? = null,
    val finished: Boolean = false,
) {
    val progress: Float
        get() {
            val base = if (status == StageStatus.SUCCEEDED) stage.order + 1 else stage.order
            return (base.toFloat() / 9f).coerceIn(0f, 1f)
        }
}

/**
 * Glue between the UI and the engine: resolves the signing key, drives the pipeline,
 * persists every transition and exposes one observable build state.
 */
class EngineFacade(
    @ApplicationContext private val context: Context,
    private val pipeline: Pipeline,
    val logger: EngineLogger,
    private val keyStoreManager: KeyStoreManager,
    private val projects: ProjectRepository,
    private val settings: SettingsRepository,
    val workspace: Workspace,
    val installer: ApkInstaller,
) {

    private val _state = MutableStateFlow(BuildState())
    val state: StateFlow<BuildState> = _state.asStateFlow()

    private val cancelFlag = AtomicBoolean(false)
    @Volatile
    private var pending: PipelineRequest? = null

    fun prepare(request: PipelineRequest) {
        pending = request
        cancelFlag.set(false)
        _state.value = BuildState(projectId = request.projectId, running = false)
    }

    fun cancel() {
        cancelFlag.set(true)
    }

    /** True when a failed run can be restarted from the inputs it still holds. */
    val canRetry: Boolean get() = pending != null

    /** Re-arms the last request so [executePending] runs it again without the user rebuilding. */
    fun retry() {
        cancelFlag.set(false)
        val request = pending
        if (request != null) {
            _state.value = BuildState(
                projectId = request.projectId,
                message = context.getString(R.string.eng_retry),
            )
        }
    }

    fun signingKey(preferredPath: String?, alias: String?): SigningKey {
        if (preferredPath != null) {
            val file = File(preferredPath)
            if (file.exists()) {
                val password = KeyStoreManager.DEFAULT_PASSWORD.toCharArray()
                runCatching { keyStoreManager.readKey(file, password, alias) }
                    .onSuccess { return it }
            }
        }
        return keyStoreManager.defaultKey()
    }

    suspend fun executePending(): BuildState {
        val base = pending ?: return _state.value
        val settingsValue = runCatching { settings.settings.first() }.getOrNull()
        val request = base.copy(
            protection = com.haqinpro.core.model.ultimate.ProtectionLevel.of(settingsValue?.protectionLevel ?: 0),
        )
        _state.value = BuildState(
            projectId = request.projectId,
            running = true,
            message = context.getString(R.string.eng_starting),
        )

        val listener = object : StageListener {
            override fun onStage(stage: Stage, status: StageStatus, message: String, detail: String?) {
                if (cancelFlag.get()) throw CancellationException(context.getString(R.string.eng_cancelled))
                _state.value = _state.value.copy(
                    stage = stage,
                    status = status,
                    message = message,
                    detail = detail,
                    running = true,
                )
            }
        }

        runCatching { workspace.keepOriginal(request.projectId, request.inputApk) }
            .onFailure { logger.info("BACKUP", "تعذّر حفظ نسخة أصلية: ${it.message ?: "خطأ غير معروف"}") }

        return try {
            logger.info("BUILD", "مستوى الحماية: ${request.protection.titleAr}")
            val result = pipeline.execute(request, listener)
            _state.value = _state.value.copy(
                running = false,
                finished = true,
                result = result,
                stage = Stage.VERIFIED,
                status = StageStatus.SUCCEEDED,
                message = context.getString(R.string.eng_build_success),
            )
            projects.recordStage(
                id = request.projectId,
                stage = Stage.VERIFIED,
                status = StageStatus.SUCCEEDED,
                message = context.getString(R.string.eng_package_ready),
                detail = result.output.absolutePath,
                outputPath = result.output.absolutePath,
            )
            projects.recordSignature(request.projectId, result.verification.signerSha256)
            if (settingsValue?.keepWorkspace == true) {
                logger.info("BUILD", "أُبقي مجلد العمل حسب الإعدادات")
            }
            _state.value
        } catch (cancelled: CancellationException) {
            val info = ErrorCatalog.of(ErrorCode.CANCELLED)
            projects.recordStage(
                id = request.projectId,
                stage = Stage.FAILED,
                status = StageStatus.FAILED,
                message = ErrorText.title(context, info),
                detail = null,
                errorCode = ErrorCode.CANCELLED.code,
            )
            // Keep the stage the run actually reached: replacing it with Stage.FAILED (order -1)
            // made the build screen unable to tell which steps had run.
            _state.value = _state.value.copy(
                running = false,
                finished = true,
                error = info,
                status = StageStatus.FAILED,
            )
            _state.value
        } catch (error: Throwable) {
            val engineError = error as? EngineException
                ?: EngineException.wrap(ErrorCode.UNKNOWN, error, error.message)
            projects.recordStage(
                id = request.projectId,
                stage = _state.value.stage,
                status = StageStatus.FAILED,
                message = ErrorText.title(context, engineError.info),
                detail = engineError.detail,
                errorCode = engineError.code.code,
            )
            _state.value = _state.value.copy(
                running = false,
                finished = true,
                error = engineError.info,
                errorDetail = engineError.detail,
                status = StageStatus.FAILED,
            )
            _state.value
        }
    }

    private val batchRunner = BatchRunner()
    val batch: StateFlow<BatchState> = batchRunner.state

    /**
     * Runs the same job over several projects, one after another. Each item is prepared and
     * executed through the normal pipeline, so its stages land in the project record as usual.
     */
    /** Everything that can be judged before the queue starts, so nothing fails halfway. */
    fun preflightBatch(requests: List<PipelineRequest>): List<PreflightIssue> {
        val items = requests.map { request ->
            PreflightItem(
                projectId = request.projectId,
                label = request.spec.name.ifBlank { request.projectId },
                input = request.inputApk,
                output = request.outputFile,
                hasInjection = !request.spec.isEmpty(),
            )
        }
        return BatchPreflight.check(items, usableBytes())
    }

    /**
     * Allocatable space includes cache the system can reclaim, which `usableSpace` ignores — the
     * difference is exactly what decides whether a large batch fits.
     */
    private fun usableBytes(): Long = runCatching {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val storage = context.getSystemService(android.os.storage.StorageManager::class.java)
            storage.getAllocatableBytes(storage.getUuidForPath(workspace.root))
        } else {
            workspace.root.usableSpace
        }
    }.getOrDefault(Long.MAX_VALUE)

    suspend fun executeBatch(requests: List<PipelineRequest>): BatchState {
        if (requests.isEmpty()) return batch.value
        val blocking = preflightBatch(requests).filter { it.blocking }
        if (blocking.isNotEmpty()) {
            blocking.forEach { logger.error("BATCH", "${it.projectId}: ${it.message}") }
            return BatchState(
                running = false,
                finished = true,
                items = requests.map { request ->
                    val problem = blocking.firstOrNull { it.projectId == request.projectId }
                    BatchItem(
                        projectId = request.projectId,
                        name = request.spec.name.ifBlank { request.projectId },
                        status = if (problem != null) BatchStatus.FAILED else BatchStatus.QUEUED,
                        error = problem?.let {
                            com.haqinpro.core.error.ErrorCatalog.of(ErrorCode.INPUT_UNREADABLE, it.message)
                        },
                    )
                },
            )
        }
        cancelFlag.set(false)
        logger.info("BATCH", "بدء دفعة من ${requests.size} مشروعاً")
        val state = batchRunner.run(requests.map { it.projectId to it.spec.name.ifBlank { it.projectId } }) { index ->
            val request = requests[index]
            prepare(request)
            val result = executePending()
            val error = result.error
            if (error == null) BatchStep.Done(result.result?.output) else BatchStep.Failed(error)
        }
        logger.info("BATCH", "انتهت الدفعة: ${state.succeeded}/${state.items.size} ناجح")
        return state
    }

    fun cancelBatch() {
        batchRunner.cancel()
        cancelFlag.set(true)
    }

    fun resetBatch() {
        batchRunner.reset()
    }

    /** Unpacks and analyses once, caching the report next to the project workspace. */
    suspend fun analyze(projectId: String, input: File, force: Boolean = false): AnalysisReport =
        withContext(Dispatchers.IO) {
            val dir = workspace.projectDir(projectId)
            val cache = File(dir, "analysis.json")
            if (!force && cache.exists()) {
                runCatching {
                    JsonCodec.json.decodeFromString<AnalysisReport>(cache.readText())
                }.getOrNull()?.let { return@withContext it }
            }
            val analyzer = ApkAnalyzer()
            val unpacked = analyzer.unpack(input, dir) { logger.info("ANALYZE", it) }
            val report = analyzer.analyze(unpacked) { logger.info("ANALYZE", it) }
            runCatching { cache.writeText(JsonCodec.json.encodeToString(report)) }
            report
        }

    /**
     * Analysed a package the user only wants to inspect: everything happens in a scratch folder
     * that is removed before returning, so repeated diagnosis cannot fill the cache.
     */
    suspend fun diagnose(input: File): AnalysisReport = withContext(Dispatchers.IO) {
        val report = ApkAnalyzer().diagnose(input, File(workspace.root, "tmp")) {
            logger.info("DIAGNOSE", it)
        }
        logger.info(
            "DIAGNOSE",
            "${report.packageName} · ${report.dexFiles.size} dex · ${report.findings.size} ملاحظة",
        )
        report
    }

    fun originalApk(projectId: String): File? = workspace.originalApk(projectId)

    /** Copies the untouched input back into the outputs folder, so a rollback is one tap. */
    fun restoreOriginal(projectId: String): File? {
        val original = workspace.originalApk(projectId) ?: return null
        val target = workspace.outputFile("restored-$projectId")
        original.inputStream().use { source ->
            target.outputStream().use { sink -> source.copyTo(sink) }
        }
        logger.info("BACKUP", "استُعيدت النسخة الأصلية إلى ${target.name}")
        return target
    }

    /**
     * Drops the unpacked workspace for a project while keeping the original backup, so a rebuild
     * always starts from a clean directory.
     */
    fun clearTemp(projectId: String): Long {
        val dir = workspace.projectDir(projectId)
        val keep = setOf("original.apk", "analysis.json")
        var freed = 0L
        dir.listFiles()?.forEach { file ->
            if (file.name in keep) return@forEach
            freed += IoUtils.dirSize(file)
            if (!file.deleteRecursively()) {
                logger.info("CLEAN", "تعذّر حذف ${file.name}")
            }
        }
        logger.info("CLEAN", "حُرِّر ${freed / (1024 * 1024)} م.ب من مجلد العمل")
        return freed
    }

    fun cachedAnalysis(projectId: String): AnalysisReport? {
        val cache = File(workspace.projectDir(projectId), "analysis.json")
        if (!cache.exists()) return null
        return runCatching { JsonCodec.json.decodeFromString<AnalysisReport>(cache.readText()) }.getOrNull()
    }

    fun reset() {
        pending = null
        _state.value = BuildState()
    }

    fun signOptions(minSdk: Int, quickTest: Boolean): SignOptions = SignOptions(
        v1 = true,
        v2 = true,
        v3 = true,
        minSdk = minSdk.coerceAtLeast(21),
    )

    fun outputFor(projectId: String, label: String): File =
        workspace.outputFile("$label-${projectId.take(8)}")
}

private const val ORIGINAL_NAME = "original.apk"
