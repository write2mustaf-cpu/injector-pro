package com.haqinpro.app.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haqinpro.app.R
import com.haqinpro.app.data.AppCatalog
import com.haqinpro.app.data.AppSettings
import com.haqinpro.app.ui.locale.AppLocales
import com.haqinpro.app.data.ProjectEntity
import com.haqinpro.app.data.ProjectRepository
import com.haqinpro.app.data.SettingsRepository
import com.haqinpro.app.data.SettingsRestore
import com.haqinpro.app.data.TemplateRepository
import com.haqinpro.app.data.ThemeMode
import com.haqinpro.app.engine.BuildState
import com.haqinpro.app.engine.EngineFacade
import com.haqinpro.app.engine.Workspace
import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCatalog
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.error.ErrorInfo
import com.haqinpro.core.model.AnalysisReport
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.core.model.TargetMode
import com.haqinpro.app.data.planOrphanCleanup
import com.haqinpro.core.util.IoUtils
import com.haqinpro.core.util.JsonCodec
import com.haqinpro.engine.pipeline.PipelineRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import com.haqinpro.app.engine.BatchState

@HiltViewModel
class HomeViewModel @Inject constructor(
    projects: ProjectRepository,
    settings: SettingsRepository,
) : ViewModel() {
    val projects: StateFlow<List<ProjectEntity>> = projects.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settingsState: StateFlow<AppSettings?> = settings.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@HiltViewModel
class PickerViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val catalog: AppCatalog,
    private val projects: ProjectRepository,
    private val facade: EngineFacade,
    private val workspace: Workspace,
) : ViewModel() {

    data class UiState(
        val loading: Boolean = true,
        val apps: List<AppCatalog.InstalledApp> = emptyList(),
        val error: ErrorInfo? = null,
        val busy: Boolean = false,
        val status: String? = null,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            val apps = withContext(Dispatchers.IO) { runCatching { catalog.load() } }
            _state.value = apps.fold(
                onSuccess = { _state.value.copy(loading = false, apps = it) },
                onFailure = {
                    _state.value.copy(
                        loading = false,
                        error = ErrorCatalog.of(ErrorCode.INPUT_UNREADABLE, it.message),
                    )
                },
            )
        }
    }

    fun createFromInstalled(app: AppCatalog.InstalledApp, onReady: (String) -> Unit) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, status = context.getString(R.string.vm2_unpacking))
            val id = UUID.randomUUID().toString()
            val dir = File(workspace.root, id)
            try {
                dir.mkdirs()
                val apk = withContext(Dispatchers.IO) {
                    catalog.extractApk(app.packageName, File(dir, "input.apk"))
                }
                val report = facade.analyze(id, apk)
                projects.create(
                    id = id,
                    name = app.label,
                    packageName = report.packageName,
                    versionName = report.versionName,
                    versionCode = report.versionCode,
                    inputPath = apk.absolutePath,
                    spec = InjectionSpec(name = app.label),
                )
                _state.value = _state.value.copy(busy = false, status = null)
                onReady(id)
            } catch (error: Throwable) {
                discardWorkspace(dir)
                _state.value = _state.value.copy(
                    busy = false,
                    status = null,
                    error = (error as? EngineException)?.info
                        ?: ErrorCatalog.of(ErrorCode.INPUT_UNREADABLE, error.message),
                )
            }
        }
    }

    fun createFromUri(uri: Uri, onReady: (String) -> Unit) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, status = context.getString(R.string.vm_copying_file))
            val id = UUID.randomUUID().toString()
            val dir = File(workspace.root, id)
            try {
                dir.mkdirs()
                val target = File(dir, "input.apk")
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        target.outputStream().use { output -> input.copyTo(output, 256 * 1024) }
                    } ?: throw IllegalStateException(context.getString(R.string.vm2_read_failed))
                }
                _state.value = _state.value.copy(status = context.getString(R.string.vm2_analyzing))
                val report = facade.analyze(id, target)
                val displayName = uri.lastPathSegment?.substringAfterLast('/')?.removeSuffix(".apk")
                    ?: report.packageName
                projects.create(
                    id = id,
                    name = displayName.ifBlank { report.packageName },
                    packageName = report.packageName,
                    versionName = report.versionName,
                    versionCode = report.versionCode,
                    inputPath = target.absolutePath,
                    spec = InjectionSpec(name = displayName),
                )
                _state.value = _state.value.copy(busy = false, status = null)
                onReady(id)
            } catch (error: Throwable) {
                discardWorkspace(dir)
                _state.value = _state.value.copy(
                    busy = false,
                    status = null,
                    error = (error as? EngineException)?.info
                        ?: ErrorCatalog.of(ErrorCode.INPUT_NOT_APK, error.message),
                )
            }
        }
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }

    /** A failed import must not leave an orphaned copy of the APK inside app storage. */
    private fun discardWorkspace(dir: File) {
        runCatching { IoUtils.deleteRecursively(dir) }
    }
}

@HiltViewModel
class AnalysisViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val projects: ProjectRepository,
    private val facade: EngineFacade,
) : ViewModel() {

    data class UiState(
        val loading: Boolean = true,
        val project: ProjectEntity? = null,
        val report: AnalysisReport? = null,
        val error: ErrorInfo? = null,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var loadedId: String? = null

    fun load(projectId: String, force: Boolean = false) {
        if (loadedId == projectId && !force) return
        loadedId = projectId
        viewModelScope.launch {
            _state.value = UiState(loading = true)
            val project = projects.byId(projectId)
            if (project == null) {
                _state.value = UiState(
                    loading = false,
                    error = ErrorCatalog.of(ErrorCode.INPUT_UNREADABLE, context.getString(R.string.vm2_project_missing)),
                )
                return@launch
            }
            try {
                val report = facade.analyze(projectId, File(project.inputPath), force)
                _state.value = UiState(loading = false, project = project, report = report)
            } catch (error: Throwable) {
                _state.value = UiState(
                    loading = false,
                    project = project,
                    error = (error as? EngineException)?.info
                        ?: ErrorCatalog.of(ErrorCode.ANALYSIS_FAILED, error.message),
                )
            }
        }
    }
}

@HiltViewModel
class StudioViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val projects: ProjectRepository,
    private val templates: TemplateRepository,
    private val facade: EngineFacade,
    private val settings: SettingsRepository,
    private val workspace: Workspace,
) : ViewModel() {

    private val _spec = MutableStateFlow(com.haqinpro.app.data.DefaultSpec.create(context))
    val spec: StateFlow<InjectionSpec> = _spec.asStateFlow()

    private val _report = MutableStateFlow<AnalysisReport?>(null)
    val report: StateFlow<AnalysisReport?> = _report.asStateFlow()

    private val _project = MutableStateFlow<ProjectEntity?>(null)
    val project: StateFlow<ProjectEntity?> = _project.asStateFlow()

    val templatesList = templates.templates.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun load(projectId: String) {
        viewModelScope.launch {
            val project = projects.byId(projectId) ?: return@launch
            _project.value = project
            _spec.value = runCatching {
                JsonCodec.json.decodeFromString<InjectionSpec>(project.specJson)
            }.getOrDefault(InjectionSpec(name = project.name))
            _report.value = facade.cachedAnalysis(projectId)
                ?: runCatching { facade.analyze(projectId, File(project.inputPath)) }.getOrNull()
        }
    }

    fun update(transform: (InjectionSpec) -> InjectionSpec) {
        _spec.value = transform(_spec.value)
    }

    fun applyTemplate(template: TemplateRepository.Template) {
        val current = _spec.value
        _spec.value = template.spec.copy(
            name = current.name,
            target = current.target,
        )
        _message.value = context.getString(R.string.vm2_template_applied, template.name)
    }

    fun pushMessage(text: String) {
        _message.value = text
    }

    fun saveAsTemplate(name: String) {
        if (name.isBlank()) {
            _message.value = context.getString(R.string.vm2_template_name_required)
            return
        }
        viewModelScope.launch {
            templates.save(name, _spec.value)
            _message.value = context.getString(R.string.vm2_template_saved, name)
        }
    }

    fun consumeMessage() {
        _message.value = null
    }

    fun saveSpec() {
        val project = _project.value ?: return
        viewModelScope.launch {
            projects.saveSpec(project.id, _spec.value.name, _spec.value)
        }
    }

    val appSettings = settings.settings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        com.haqinpro.app.data.AppSettings(),
    )

    fun restoreOriginal(projectId: String) {
        viewModelScope.launch {
            // Copying a multi-hundred-megabyte APK must never run on the UI thread.
            val result = withContext(Dispatchers.IO) { runCatching { facade.restoreOriginal(projectId) } }
            result.onSuccess { restored ->
                _message.value = if (restored == null) {
                    context.getString(R.string.vm2_no_original)
                } else {
                    context.getString(R.string.vm2_restored, restored.name)
                }
            }.onFailure { error ->
                val info = (error as? EngineException)?.info
                    ?: ErrorCatalog.of(ErrorCode.RESTORE_FAILED, error.message)
                _message.value = context.getString(R.string.vm2_restore_failed, info.messageAr, info.solutionAr)
            }
        }
    }

    fun clearTemp(projectId: String) {
        viewModelScope.launch {
            // Deleting an unpacked APK tree takes seconds; never do it on the UI thread.
            val freed = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                facade.clearTemp(projectId)
            }
            _message.value = context.getString(R.string.vm2_freed_mb, freed / (1024 * 1024))
        }
    }

    fun deleteTemplate(id: String) {
        viewModelScope.launch {
            templates.delete(id)
            _message.value = context.getString(R.string.vm2_template_deleted)
        }
    }

    fun exportTemplates(): String = templates.exportJson(templatesList.value)

    fun importTemplates(raw: String) {
        viewModelScope.launch {
            val payload = runCatching { templates.importJson(raw) }.getOrElse { error ->
                _message.value = context.getString(
                    R.string.vm2_templates_invalid,
                    error.message ?: context.getString(R.string.vm2_json_unexpected),
                )
                return@launch
            }
            if (payload.isEmpty()) {
                _message.value = context.getString(R.string.vm2_templates_empty_file)
                return@launch
            }
            val plan = templates.planImport(templatesList.value.map { it.name }, payload)
            plan.accepted.forEach { templates.save(it.name, it.spec) }
            _message.value = when {
                plan.accepted.isEmpty() -> context.getString(R.string.vm2_import_none)
                plan.skipped > 0 -> context.getString(R.string.vm2_import_partial, plan.accepted.size, plan.skipped)
                else -> context.resources.getQuantityString(
                    R.plurals.vm2_import_done,
                    plan.accepted.size,
                    plan.accepted.size,
                )
            }
        }
    }

    /** Re-adds the built-in presets after the user deleted them. */
    fun restoreBuiltInTemplates() {
        viewModelScope.launch {
            val restored = templates.restoreBuiltIns()
            _message.value = if (restored == 0) {
                context.getString(R.string.vm2_builtin_all_present)
            } else {
                context.resources.getQuantityString(R.plurals.vm2_builtin_restored, restored, restored)
            }
        }
    }

    fun startBuild(projectId: String, onStarted: () -> Unit, onError: (ErrorInfo) -> Unit) {
        val project = _project.value ?: return
        val spec = _spec.value
        viewModelScope.launch {
            try {
                projects.saveSpec(projectId, spec.name, spec)
                val settingsValue = settings.settings.first()
                val key = facade.signingKey(settingsValue.defaultKeyPath, settingsValue.defaultKeyAlias)
                val output = facade.outputFor(projectId, spec.name)
                val request = PipelineRequest(
                    projectId = projectId,
                    inputApk = File(project.inputPath),
                    spec = spec,
                    workRoot = workspace.root,
                    outputFile = output,
                    signingKey = key,
                    signOptions = com.haqinpro.engine.sign.SignOptions(
                        v1 = settingsValue.signV1,
                        v2 = settingsValue.signV2,
                        v3 = settingsValue.signV3,
                        minSdk = (_report.value?.minSdk ?: 24).coerceAtLeast(21),
                    ),
                    quickTest = settingsValue.quickTest,
                    keepWorkspace = settingsValue.keepWorkspace,
                )
                facade.prepare(request)
                onStarted()
            } catch (error: Throwable) {
                onError(
                    (error as? EngineException)?.info
                        ?: ErrorCatalog.of(ErrorCode.SIGN_FAILED, error.message)
                )
            }
        }
    }
}

@HiltViewModel
class BuildViewModel @Inject constructor(
    val facade: EngineFacade,
) : ViewModel() {
    val state: StateFlow<BuildState> = facade.state

    fun cancel() = facade.cancel()

    fun reset() = facade.reset()

    /** Restarts the last request; the service picks it up because the flag is cleared. */
    fun retry() {
        facade.retry()
        rerun?.invoke()
    }

    /** Injected by the screen's host service so a retry can restart the foreground work. */
    var rerun: (() -> Unit)? = null

    fun logDump(): String = facade.logger.toText()

    fun problemReport(): String = com.haqinpro.app.report.ReportFactory.build(
        logger = facade.logger,
        stages = listOf(state.value.stage.name),
        code = state.value.error?.code?.let(com.haqinpro.core.error.ErrorCatalog::byCode),
        detail = state.value.errorDetail,
    )
}

@HiltViewModel
class ResultViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val projects: ProjectRepository,
    private val settings: SettingsRepository,
    private val silentInstaller: com.haqinpro.engine.install.SilentInstaller,
    val facade: EngineFacade,
) : ViewModel() {

    /** True when the user enabled silent install and a shell channel is actually usable. */
    suspend fun silentInstallReady(): Boolean =
        settings.settings.first().silentInstall && silentInstaller.availableModes().isNotEmpty()

    suspend fun installSilently(apk: File, packageName: String): com.haqinpro.engine.install.InstallResult =
        silentInstaller.installBestEffort(apk, packageName)

    data class UiState(
        val project: ProjectEntity? = null,
        val output: File? = null,
        val installMessage: String? = null,
        /** Null when the output predates this session; the build log still holds the details. */
        val audit: com.haqinpro.engine.dex.InjectionAudit? = null,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    fun load(projectId: String) {
        viewModelScope.launch {
            val project = projects.byId(projectId)
            val built = facade.state.value.result?.takeIf { it.output == project?.outputPath?.let(::File) }
            _state.value = UiState(
                project = project,
                output = project?.outputPath?.let { File(it) }?.takeIf { it.exists() },
                audit = built?.audit,
            )
        }
    }

    fun markInstalled(projectId: String) {
        viewModelScope.launch {
            projects.recordStage(
                id = projectId,
                stage = com.haqinpro.core.model.Stage.INSTALLED,
                status = com.haqinpro.core.model.StageStatus.SUCCEEDED,
                message = context.getString(R.string.vm2_installed),
            )
            load(projectId)
        }
    }
}

@HiltViewModel
class ProjectsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val projects: ProjectRepository,
    private val workspace: Workspace,
) : ViewModel() {

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun consumeMessage() {
        _message.value = null
    }

    val list: StateFlow<List<ProjectEntity>> = projects.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun delete(project: ProjectEntity) {
        viewModelScope.launch {
            projects.delete(project, workspace.root)
            _message.value = context.getString(R.string.vm2_project_deleted)
            refreshStorage()
        }
    }

    private val _storageBytes = MutableStateFlow<Long?>(null)
    val storageBytes: StateFlow<Long?> = _storageBytes.asStateFlow()

    data class OrphanReport(val count: Int = 0, val bytes: Long = 0)

    private val _orphans = MutableStateFlow(OrphanReport())
    val orphans: StateFlow<OrphanReport> = _orphans.asStateFlow()

    /** Workspace folders that no project row owns any more, and how much they occupy. */
    private suspend fun scanOrphans(): OrphanReport =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val known = projects.projects.first().map { it.id }.toSet()
            val leftovers = planOrphanCleanup(workspace.root.listFiles()?.toList() ?: emptyList(), known)
            OrphanReport(leftovers.size, leftovers.sumOf { IoUtils.dirSize(it) })
        }

    /** Deletes the leftovers of runs that failed before a project was saved. */
    fun cleanOrphans() {
        viewModelScope.launch {
            val report = scanOrphans()
            if (report.count == 0) {
                _message.value = context.getString(R.string.vm2_no_leftovers)
                _orphans.value = OrphanReport()
                return@launch
            }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                planOrphanCleanup(workspace.root.listFiles()?.toList() ?: emptyList(), emptySet())
                    .forEach { IoUtils.deleteRecursively(it) }
            }
            _message.value = context.resources.getQuantityString(
                R.plurals.vm2_leftovers_freed,
                report.count,
                com.haqinpro.core.util.Formatters.bytes(report.bytes),
                report.count,
            )
            _orphans.value = scanOrphans()
            refreshStorage()
        }
    }

    /** Total bytes of every project's workspace plus its produced APK. Computed off the UI thread. */
    suspend fun totalStorage(): Long = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        projects.projects.first().sumOf { projects.storageBytes(it, workspace.root) }
    }

    fun refreshStorage() {
        viewModelScope.launch {
            _storageBytes.value = totalStorage()
            _orphans.value = scanOrphans()
        }
    }

    private val _selected = MutableStateFlow<Set<String>>(emptySet())
    val selected: StateFlow<Set<String>> = _selected.asStateFlow()

    fun toggleSelection(id: String) {
        _selected.value = if (id in _selected.value) _selected.value - id else _selected.value + id
    }

    fun clearSelection() {
        _selected.value = emptySet()
    }
}

/**
 * Replays one project's configuration onto a list of projects and builds them in order.
 * The first selected project is the template; every other project gets its spec copied.
 */
@HiltViewModel
class BatchViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val projects: ProjectRepository,
    private val settings: SettingsRepository,
    val facade: EngineFacade,
    private val workspace: Workspace,
) : ViewModel() {

    data class UiState(
        val loading: Boolean = true,
        val template: ProjectEntity? = null,
        val projects: List<ProjectEntity> = emptyList(),
        val error: ErrorInfo? = null,
        val preflight: List<com.haqinpro.app.engine.PreflightIssue> = emptyList(),
    )

    val batch: StateFlow<BatchState> = facade.batch

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var started = false

    fun start(ids: List<String>) {
        if (started) return
        started = true
        viewModelScope.launch {
            val entities = ids.mapNotNull { projects.byId(it) }
            val template = entities.firstOrNull()
            if (template == null) {
                _state.value = UiState(
                    loading = false,
                    error = ErrorCatalog.of(ErrorCode.INPUT_UNREADABLE, context.getString(R.string.vm2_projects_not_found)),
                )
                return@launch
            }
            _state.value = UiState(loading = false, template = template, projects = entities)
            try {
                val templateSpec = runCatching {
                    JsonCodec.json.decodeFromString<InjectionSpec>(template.specJson)
                }.getOrDefault(InjectionSpec(name = template.name))
                val settingsValue = settings.settings.first()
                val key = facade.signingKey(settingsValue.defaultKeyPath, settingsValue.defaultKeyAlias)

                val requests = entities.map { project ->
                    val spec = templateSpec.copy(name = project.name)
                    projects.saveSpec(project.id, spec.name, spec)
                    val report = facade.cachedAnalysis(project.id)
                        ?: runCatching { facade.analyze(project.id, File(project.inputPath)) }.getOrNull()
                    PipelineRequest(
                        projectId = project.id,
                        inputApk = File(project.inputPath),
                        spec = spec,
                        workRoot = workspace.root,
                        outputFile = facade.outputFor(project.id, spec.name),
                        signingKey = key,
                        signOptions = facade.signOptions(
                            report?.minSdk ?: 24,
                            settingsValue.quickTest,
                        ),
                        quickTest = settingsValue.quickTest,
                        keepWorkspace = settingsValue.keepWorkspace,
                    )
                }
                val issues = facade.preflightBatch(requests)
                _state.value = _state.value.copy(preflight = issues)
                val blocking = issues.firstOrNull { it.blocking }
                if (blocking != null) {
                    _state.value = _state.value.copy(
                        error = ErrorCatalog.of(ErrorCode.INPUT_UNREADABLE, blocking.message),
                    )
                    return@launch
                }
                facade.executeBatch(requests)
            } catch (error: Throwable) {
                _state.value = _state.value.copy(
                    error = (error as? EngineException)?.info
                        ?: ErrorCatalog.of(ErrorCode.SIGN_FAILED, error.message),
                )
            }
        }
    }

    fun cancel() = facade.cancelBatch()

    fun reset() {
        started = false
        facade.resetBatch()
    }
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val keyStoreManager: com.haqinpro.engine.sign.KeyStoreManager,
    val silentInstaller: com.haqinpro.engine.install.SilentInstaller,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val _silentStatus = MutableStateFlow("")
    val silentStatus: StateFlow<String> = _silentStatus.asStateFlow()

    fun refreshSilentStatus() {
        // Status codes, not sentences: the screen owns the wording in every language.
        _silentStatus.value = when {
            silentInstaller.shizukuReady() -> "shizuku_ready"
            silentInstaller.shizukuInstalled() -> "shizuku_permission"
            silentInstaller.rootReady() -> "root_ready"
            else -> "unavailable"
        }
    }

    fun requestShizukuPermission() {
        if (!silentInstaller.requestShizukuPermission(
                com.haqinpro.engine.install.SilentInstaller.SHIZUKU_REQUEST_CODE,
            )
        ) {
            _silentStatus.value = "shizuku_missing"
        }
    }

    fun setSilentInstall(value: Boolean) = viewModelScope.launch {
        settings.setSilentInstall(value)
        refreshSilentStatus()
    }

    val state: StateFlow<AppSettings?> = settings.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun acceptConsent() {
        viewModelScope.launch {
            settings.acceptConsent()
            ensureDefaultKey()
        }
    }

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { settings.setTheme(mode) }

    fun setLanguage(language: String) {
        // Mirror first: the preference is what the next process start reads synchronously.
        AppLocales.persist(context, language)
        viewModelScope.launch { settings.setLanguage(language) }
    }

    fun setSignSchemes(v1: Boolean, v2: Boolean, v3: Boolean) {
        if (!v1 && !v2 && !v3) {
            _message.value = "need_scheme"
            viewModelScope.launch { settings.setSignSchemes(false, true, false) }
            return
        }
        viewModelScope.launch { settings.setSignSchemes(v1, v2, v3) }
    }

    fun setQuickTest(value: Boolean) = viewModelScope.launch { settings.setQuickTest(value) }

    fun setKeepWorkspace(value: Boolean) = viewModelScope.launch { settings.setKeepWorkspace(value) }

    fun setAlign16k(value: Boolean) = viewModelScope.launch { settings.setPageAlignment16k(value) }

    fun setVerifyCrc(value: Boolean) = viewModelScope.launch { settings.setVerifyCrc(value) }

    /** Exports the current choices as JSON for the SAF "create document" flow. */
    fun exportBackup(onReady: (String) -> Unit) = viewModelScope.launch {
        runCatching { settings.exportBackup() }
            .onSuccess(onReady)
            .onFailure { _message.value = context.getString(
                R.string.vm2_settings_export_failed,
                it.message ?: context.getString(R.string.ultimate_unknown_error),
            ) }
    }

    fun importBackup(raw: String) = viewModelScope.launch {
        when (val result = settings.importBackup(raw)) {
            is SettingsRestore.Applied ->
                _message.value = context.resources.getQuantityString(
                    R.plurals.vm2_settings_imported,
                    result.fieldCount,
                    result.fieldCount,
                )
            is SettingsRestore.Invalid ->
                _message.value = context.getString(R.string.vm2_settings_import_none, result.reasonAr)
        }
        refreshSilentStatus()
    }

    fun ensureDefaultKey() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { keyStoreManager.ensureDefaultKeyStore() }
            }
            result.onSuccess { _message.value = context.getString(R.string.vm2_default_key_ready, it.name) }
                .onFailure { _message.value = keyFailure(context.getString(R.string.vm2_key_create_failed), it) }
        }
    }

    fun createKey(alias: String, password: String) {
        viewModelScope.launch {
            if (alias.isBlank() || password.length < 6) {
                _message.value = context.getString(R.string.vm2_key_fields_required)
                return@launch
            }
            // RSA key generation takes seconds on low-end devices: never on the main thread.
            val result = withContext(Dispatchers.IO) {
                runCatching { keyStoreManager.createKey(alias.trim(), password.toCharArray()) }
            }
            result.onSuccess { file ->
                settings.setDefaultKey(file.absolutePath, alias.trim())
                _message.value = context.getString(R.string.vm2_key_created, alias.trim(), file.name)
            }.onFailure { _message.value = keyFailure(context.getString(R.string.vm2_key_create_failed), it) }
        }
    }

    /**
     * Copies the picked key file and imports it with the password the user typed. The old code
     * passed the literal "haqinpro", so any real key failed with a misleading "wrong password".
     */
    fun importKey(uri: Uri, password: String, alias: String?) {
        viewModelScope.launch {
            // The picked keystore holds a private key: the temporary copy is always deleted.
            val temp = File(context.cacheDir, "import-${java.util.UUID.randomUUID()}.p12")
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        temp.outputStream().use { output -> input.copyTo(output) }
                    } ?: throw EngineException(
                        ErrorCode.INPUT_UNREADABLE,
                        context.getString(R.string.vm2_no_read_path),
                    )
                    val imported = keyStoreManager.importKey(temp, password.toCharArray())
                    val key = keyStoreManager.readKey(imported, password.toCharArray(), alias)
                    settings.setDefaultKey(imported.absolutePath, key.alias)
                    imported
                }
            }
            IoUtils.deleteRecursively(temp)
            result.onSuccess {
                _message.value = context.resources.getQuantityString(
                    R.plurals.vm2_key_imported,
                    keyStoreManager.keyFiles().size,
                    it.name,
                    keyStoreManager.keyFiles().size,
                )
            }.onFailure { _message.value = keyFailure(context.getString(R.string.vm2_import_failed), it) }
        }
    }

    /** Turns a keystore failure into the Arabic cause plus the fix the user should try. */
    private fun keyFailure(prefix: String, error: Throwable): String {
        val info = (error as? EngineException)?.info
            ?: ErrorCatalog.of(ErrorCode.KEYSTORE_INVALID, error.message)
        return "$prefix: ${info.messageAr} — ${info.solutionAr}"
    }

    fun consumeMessage() {
        _message.value = null
    }
}
