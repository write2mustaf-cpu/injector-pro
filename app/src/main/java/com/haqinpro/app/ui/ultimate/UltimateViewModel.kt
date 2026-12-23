package com.haqinpro.app.ui.ultimate

import com.haqinpro.app.R

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haqinpro.app.ultimate.UltimateFacade
import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCatalog
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.error.ErrorInfo
import com.haqinpro.core.model.ultimate.CloneSpec
import com.haqinpro.core.model.ultimate.DexCallSite
import com.haqinpro.core.model.ultimate.DexClassRow
import com.haqinpro.core.model.ultimate.InspectorReport
import com.haqinpro.core.model.ultimate.ManifestEdit
import com.haqinpro.core.model.ultimate.ProtectionLevel
import com.haqinpro.core.model.ultimate.SignatureInspection
import com.haqinpro.core.model.ultimate.StringHit
import com.haqinpro.core.model.ultimate.TaskSnapshot
import com.haqinpro.engine.clone.Cloner
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject

/**
 * One state holder for every Ultimate tool. All engine calls go through [UltimateFacade], and every
 * failure is turned into an [ErrorInfo] with an Arabic message plus a suggested fix.
 */
@HiltViewModel
class UltimateViewModel @Inject constructor(
    val facade: UltimateFacade,
    private val settings: com.haqinpro.app.data.SettingsRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    data class UiState(
        val busy: Boolean = false,
        val status: String = "",
        val file: File? = null,
        val report: InspectorReport? = null,
        val signature: SignatureInspection? = null,
        val classes: List<DexClassRow> = emptyList(),
        val strings: List<StringHit> = emptyList(),
        val calls: List<DexCallSite> = emptyList(),
        val smali: String? = null,
        val smaliClass: String? = null,
        val manifestChanges: List<String> = emptyList(),
        val cloneResult: Cloner.Result? = null,
        val audit: UltimateFacade.ProtectionAudit? = null,
        val output: File? = null,
        val notes: List<String> = emptyList(),
        val message: String? = null,
        val error: ErrorInfo? = null,
        val errorDetail: String? = null,
        val tasks: List<TaskSnapshot> = emptyList(),
        val protectionLevel: Int = 0,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            settings.settings.collect { value ->
                _state.value = _state.value.copy(protectionLevel = value.protectionLevel)
            }
        }
        viewModelScope.launch {
            facade.tasks.tasks.collect { snapshots ->
                _state.value = _state.value.copy(tasks = snapshots)
            }
        }
    }

    fun load(uri: Uri) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, status = context.getString(R.string.vm_copying_file), error = null)
            val target = try {
                withContext(Dispatchers.IO) {
                    val dir = File(context.cacheDir, "ultimate").apply { mkdirs() }
                    // Each pick used to leave its copy behind; drop the previous ones first.
                    dir.listFiles()?.forEach { stale -> if (stale.isFile) stale.delete() }
                    val file = File(dir, "input-${UUID.randomUUID()}.apk")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        file.outputStream().use { output -> input.copyTo(output, 256 * 1024) }
                    } ?: throw IllegalStateException(context.getString(R.string.vm_open_failed))
                    file
                }
            } catch (error: Throwable) {
                fail(ErrorCode.INPUT_UNREADABLE, error)
                return@launch
            }
            _state.value = _state.value.copy(
                busy = false,
                status = "",
                file = target,
                report = null,
                signature = null,
                classes = emptyList(),
                strings = emptyList(),
                calls = emptyList(),
                smali = null,
                smaliClass = null,
                manifestChanges = emptyList(),
                cloneResult = null,
                audit = null,
                output = null,
                notes = emptyList(),
                message = context.getString(R.string.vm_loaded, target.name),
            )
        }
    }

    fun loadFile(file: File) {
        _state.value = _state.value.copy(
            file = file,
            report = null,
            signature = null,
            classes = emptyList(),
            strings = emptyList(),
            calls = emptyList(),
            smali = null,
            smaliClass = null,
            manifestChanges = emptyList(),
            cloneResult = null,
            audit = null,
            output = null,
            notes = emptyList(),
            message = context.getString(R.string.vm_chosen, file.name),
        )
    }

    fun inspect() = run(context.getString(R.string.vm_inspecting)) { file ->
        val report = facade.inspect(file)
        _state.value = _state.value.copy(report = report)
    }

    fun exportReport() = run(context.getString(R.string.vm_exporting)) { _ ->
        val report = _state.value.report ?: throw EngineException(
            ErrorCode.INPUT_UNREADABLE,
            context.getString(R.string.vm_inspect_first),
        )
        val output = facade.exportReport(report)
        _state.value = _state.value.copy(output = output, message = context.getString(R.string.vm_report, output.name))
    }

    fun search(query: String) {
        val report = _state.value.report ?: return
        val hits = facade.search(report, query)
        _state.value = _state.value.copy(notes = hits)
    }

    fun readSignature() = run(context.getString(R.string.vm_reading_signature)) { file ->
        _state.value = _state.value.copy(signature = facade.inspectSignature(file))
    }

    fun compareWith(installed: File, candidate: File) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, status = context.getString(R.string.vm_comparing), error = null)
            try {
                val summary = facade.compareSignatures(installed, candidate)
                _state.value = _state.value.copy(
                    busy = false,
                    status = "",
                    notes = listOf(summary),
                    message = candidate.name,
                )
            } catch (error: Throwable) {
                fail(error)
            }
        }
    }

    fun auditProtection() = run(context.getString(R.string.vm_auditing)) { file ->
        val audit = facade.auditProtection(file)
        _state.value = _state.value.copy(audit = audit)
    }

    fun previewManifest(edit: ManifestEdit) = run(context.getString(R.string.vm_previewing_changes)) { file ->
        val lines = facade.previewManifest(file, edit)
        _state.value = _state.value.copy(manifestChanges = lines)
    }

    fun applyManifest(edit: ManifestEdit) = run(context.getString(R.string.vm_editing_manifest)) { file ->
        val result = facade.applyManifest(file, edit)
        _state.value = _state.value.copy(
            manifestChanges = result.changes.map { "${it.what}: ${it.before} ← ${it.after}" } +
                result.warnings,
            output = result.output,
            message = context.getString(
                    R.string.vm_saved,
                    result.output.name,
                    result.verify.schemes.joinToString(" + "),
                ),
        )
    }

    fun loadClasses(query: String?) = run(context.getString(R.string.vm_reading_classes)) { file ->
        _state.value = _state.value.copy(classes = facade.dexClasses(file, query))
    }

    fun searchStrings(query: String) = run(context.getString(R.string.vm_searching_strings)) { file ->
        _state.value = _state.value.copy(strings = facade.dexStrings(file, query))
    }

    fun findCalls(callee: String) = run(context.getString(R.string.vm_searching_calls)) { file ->
        _state.value = _state.value.copy(calls = facade.dexCalls(file, callee))
    }

    fun openSmali(className: String) = run(context.getString(R.string.vm_disassembling)) { file ->
        val text = facade.dexSmali(file, className)
        _state.value = _state.value.copy(smali = text, smaliClass = className)
    }

    fun closeSmali() {
        _state.value = _state.value.copy(smali = null, smaliClass = null)
    }

    fun removeCalls(callee: String) = run(context.getString(R.string.vm_removing_calls)) { file ->
        val result = facade.removeCalls(file, callee)
        _state.value = _state.value.copy(
            output = result.output,
            notes = listOf(
                context.resources.getQuantityString(R.plurals.vm_removed_calls, result.patched, result.patched),
                result.verify.summaryAr(),
            ) + result.validation,
            message = context.getString(R.string.vm_patched_output, result.output.name),
        )
    }

    fun injectLogging(className: String, method: String, level: String) =
        run(context.getString(R.string.vm_adding_log)) { file ->
            val result = facade.injectLogging(file, className, method, level)
            _state.value = _state.value.copy(
                output = result.output,
                notes = listOf(context.resources.getQuantityString(R.plurals.vm_patched_methods, result.patched, result.patched)) + result.validation,
                message = context.getString(R.string.vm_patched_output, result.output.name),
            )
        }

    fun stripLogging() = run(context.getString(R.string.vm_removing_log)) { file ->
        val result = facade.stripLogging(file)
        _state.value = _state.value.copy(
            output = result.output,
            notes = listOf(context.resources.getQuantityString(R.plurals.vm_removed_log, result.patched, result.patched)),
            message = context.getString(R.string.vm_patched_output, result.output.name),
        )
    }

    fun clone(spec: CloneSpec) = run(context.getString(R.string.vm_cloning)) { file ->
        val result = facade.clone(file, spec)
        _state.value = _state.value.copy(
            cloneResult = result,
            output = result.output,
            notes = result.changes.map { "${it.what}: ${it.before} ← ${it.after}" } + result.warnings,
            message = context.getString(
                    R.string.vm_clone_result,
                    result.packageName,
                    result.verify.schemes.joinToString(" + "),
                ),
        )
    }

    fun manifestText() = run(context.getString(R.string.vm_reading_manifest)) { file ->
        val text = facade.manifestText(file)
        _state.value = _state.value.copy(notes = text.lines().take(400))
    }

    fun setProtectionLevel(level: Int) {
        viewModelScope.launch {
            settings.setProtectionLevel(level)
            _state.value = _state.value.copy(
                message = context.getString(
                    R.string.vm_protection_level,
                    context.getString(ProtectionLevel.of(level).labelRes()),
                ),
            )
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null, errorDetail = null)
    }

    private fun run(status: String, block: suspend (File) -> Unit) {
        val file = _state.value.file
        if (file == null) {
            _state.value = _state.value.copy(
                error = ErrorCatalog.of(ErrorCode.INPUT_UNREADABLE, context.getString(R.string.vm_choose_apk_first)),
            )
            return
        }
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, status = status, error = null)
            try {
                block(file)
                _state.value = _state.value.copy(
                    busy = false,
                    status = "",
                    // A key fallback is never silent: it is reported next to the result.
                    message = facade.keyNote ?: _state.value.message,
                )
            } catch (error: Throwable) {
                fail(error)
            }
        }
    }

    private fun fail(error: Throwable) {
        val code = (error as? EngineException)?.code ?: ErrorCode.ANALYSIS_FAILED
        _state.value = _state.value.copy(
            busy = false,
            status = "",
            error = ErrorCatalog.of(code, error.message),
            errorDetail = error.stackTraceToString().lines().take(12).joinToString("\n"),
        )
    }

    private fun fail(code: ErrorCode, error: Throwable) = fail(
        EngineException(code, error.message ?: context.getString(R.string.vm_operation_failed), error),
    )
}
