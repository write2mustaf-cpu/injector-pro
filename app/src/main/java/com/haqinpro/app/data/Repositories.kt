package com.haqinpro.app.data

import com.haqinpro.core.model.ButtonAction
import com.haqinpro.core.model.ButtonStyle
import com.haqinpro.core.model.DialogButtonSpec
import com.haqinpro.core.model.DialogSpec
import com.haqinpro.core.model.FabShape
import com.haqinpro.core.model.FabSpec
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.core.model.Stage
import com.haqinpro.core.model.StageStatus
import com.haqinpro.core.model.TargetSpec
import com.haqinpro.core.util.JsonCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import com.haqinpro.core.util.IoUtils
import java.io.File
import java.util.UUID

class ProjectRepository(private val dao: ProjectDao) {

    val projects: Flow<List<ProjectEntity>> = dao.observeProjects()

    fun project(id: String): Flow<ProjectEntity?> = dao.observeProject(id)

    suspend fun byId(id: String): ProjectEntity? = dao.project(id)

    fun events(id: String): Flow<List<StageEventEntity>> = dao.observeEvents(id)

    suspend fun create(
        id: String = UUID.randomUUID().toString(),
        name: String,
        packageName: String,
        versionName: String,
        versionCode: Long,
        inputPath: String,
        spec: InjectionSpec,
        now: Long = System.currentTimeMillis(),
    ): ProjectEntity {
        val entity = ProjectEntity(
            id = id,
            name = name,
            packageName = packageName,
            versionName = versionName,
            versionCode = versionCode,
            inputPath = inputPath,
            outputPath = null,
            stage = Stage.SELECTED.name,
            specJson = JsonCodec.json.encodeToString(spec),
            createdAt = now,
            updatedAt = now,
        )
        dao.insert(entity)
        dao.insertEvent(
            StageEventEntity(
                projectId = entity.id,
                stage = Stage.SELECTED.name,
                status = StageStatus.SUCCEEDED.name,
                message = "أُنشئ المشروع",
                detail = packageName,
                timestamp = now,
            )
        )
        return entity
    }

    suspend fun saveSpec(id: String, name: String, spec: InjectionSpec) {
        dao.updateSpec(id, name, JsonCodec.json.encodeToString(spec), System.currentTimeMillis())
    }

    suspend fun recordStage(
        id: String,
        stage: Stage,
        status: StageStatus,
        message: String?,
        detail: String? = null,
        outputPath: String? = null,
        errorCode: String? = null,
    ) {
        val now = System.currentTimeMillis()
        dao.insertEvent(
            StageEventEntity(
                projectId = id,
                stage = stage.name,
                status = status.name,
                message = message,
                detail = detail,
                timestamp = now,
            )
        )
        if (status == StageStatus.SUCCEEDED || status == StageStatus.FAILED) {
            dao.updateStage(
                id = id,
                stage = if (status == StageStatus.FAILED) Stage.FAILED.name else stage.name,
                updatedAt = now,
                outputPath = outputPath,
                errorCode = errorCode,
                errorDetail = if (status == StageStatus.FAILED) detail else null,
            )
        }
    }

    suspend fun recordSignature(id: String, sha: String?) = dao.updateSignature(id, sha)

    /**
     * Removes the project, its stage history, its workspace and its built APK. The file deletes go
     * to the IO dispatcher: a 500 MB workspace removed on the main thread freezes the UI.
     */
    suspend fun delete(project: ProjectEntity, workspacesRoot: File) = withContext(Dispatchers.IO) {
        dao.clearEvents(project.id)
        dao.delete(project.id)
        File(workspacesRoot, project.id).deleteRecursively()
        project.outputPath?.let { runCatching { File(it).delete() } }
        Unit
    }

    /** Bytes occupied by a project: workspace plus the APK it produced. */
    suspend fun storageBytes(project: ProjectEntity, workspacesRoot: File): Long =
        withContext(Dispatchers.IO) {
            IoUtils.dirSize(File(workspacesRoot, project.id)) +
                (project.outputPath?.let { File(it).length() } ?: 0L)
        }
}

@Serializable
data class TemplatePayload(val name: String, val spec: InjectionSpec)

/** Result of [TemplateRepository.planImport]: what to write, and how much was refused. */
data class TemplatePlan(val accepted: List<TemplatePayload>, val skipped: Int)

const val MAX_TEMPLATE_NAME = 40

/** Workspace folders the engine owns besides per-project ones. */
private val RESERVED_WORKSPACE_DIRS = setOf("tmp", "cache", "logs")

/**
 * Workspace folders with no project row to own them: they come from a run that failed before the
 * project was saved, and nothing else will ever delete them.
 */
fun planOrphanCleanup(workspaceEntries: List<File>, knownIds: Set<String>): List<File> =
    workspaceEntries
        .filter { it.isDirectory && it.name !in knownIds && it.name !in RESERVED_WORKSPACE_DIRS }
        .sortedBy { it.name }

/**
 * Decides what an import actually writes: blank names and duplicates (against the library or
 * earlier in the same file) are skipped instead of silently cloning presets on every import.
 */
fun planTemplateImport(existingNames: List<String>, payloads: List<TemplatePayload>): TemplatePlan {
    val taken = existingNames.map { it.trim() }.toMutableSet()
    val accepted = mutableListOf<TemplatePayload>()
    var skipped = 0
    payloads.forEach { payload ->
        val name = payload.name.trim().take(MAX_TEMPLATE_NAME)
        when {
            name.isEmpty() -> skipped++
            name in taken -> skipped++
            payload.spec.isEmpty() && payload.spec.extraDialogs.isEmpty() -> skipped++
            else -> {
                taken += name
                accepted += payload.copy(name = name)
            }
        }
    }
    return TemplatePlan(accepted, skipped)
}

class TemplateRepository(private val dao: TemplateDao) {

    data class Template(val id: String, val name: String, val spec: InjectionSpec, val builtIn: Boolean)

    val templates: Flow<List<Template>> = dao.observeTemplates().map { list ->
        list.mapNotNull { entity ->
            val spec = runCatching { JsonCodec.json.decodeFromString<InjectionSpec>(entity.specJson) }
                .getOrNull() ?: return@mapNotNull null
            Template(entity.id, entity.name, spec, entity.builtIn)
        }
    }

    /** Re-adds built-in presets the user deleted, leaving personal templates untouched. */
    suspend fun restoreBuiltIns(): Int {
        val existing = dao.observeTemplates().first().map { it.name }.toSet()
        val missing = builtIns().filterNot { it.first in existing }
        missing.forEach { (name, spec) ->
            dao.insert(
                TemplateEntity(
                    id = UUID.randomUUID().toString(),
                    name = name,
                    specJson = JsonCodec.json.encodeToString(spec),
                    builtIn = true,
                    createdAt = System.currentTimeMillis(),
                )
            )
        }
        return missing.size
    }

    suspend fun seedBuiltIns() {
        if (dao.count() > 0) return
        builtIns().forEach { (name, spec) ->
            dao.insert(
                TemplateEntity(
                    id = UUID.randomUUID().toString(),
                    name = name,
                    specJson = JsonCodec.json.encodeToString(spec),
                    builtIn = true,
                    createdAt = System.currentTimeMillis(),
                )
            )
        }
    }

    suspend fun save(name: String, spec: InjectionSpec) {
        dao.insert(
            TemplateEntity(
                id = UUID.randomUUID().toString(),
                name = name,
                specJson = JsonCodec.json.encodeToString(spec),
                builtIn = false,
                createdAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun delete(id: String) = dao.delete(id)

    fun exportJson(list: List<Template>): String =
        JsonCodec.json.encodeToString(list.map { TemplatePayload(it.name, it.spec) })

    fun importJson(raw: String): List<TemplatePayload> =
        JsonCodec.json.decodeFromString<List<TemplatePayload>>(raw)

    fun planImport(existingNames: List<String>, payloads: List<TemplatePayload>): TemplatePlan =
        planTemplateImport(existingNames, payloads)

    private fun builtIns(): List<Pair<String, InjectionSpec>> = listOf(
        "ترحيب" to InjectionSpec(
            name = "ترحيب",
            dialog = DialogSpec(
                title = "أهلاً بك 👋",
                message = "سعداء بوجودك. استمتع بالتجربة، ولا تتردد في التواصل معنا لأي ملاحظة.",
                iconEmoji = "👋",
                buttons = listOf(
                    DialogButtonSpec("ابدأ الآن", ButtonAction.DISMISS, "", ButtonStyle.PRIMARY),
                    DialogButtonSpec("قناتنا", ButtonAction.TELEGRAM, "https://t.me/", ButtonStyle.SECONDARY),
                ),
            ),
        ),
        "إعلان تحديث" to InjectionSpec(
            name = "إعلان تحديث",
            dialog = DialogSpec(
                title = "تحديث جديد متاح",
                message = "أضفنا تحسينات مهمة على الأداء والاستقرار. حدّث الآن للحصول على أفضل تجربة.",
                iconEmoji = "🚀",
                buttons = listOf(
                    DialogButtonSpec("تحديث الآن", ButtonAction.URL, "https://play.google.com/store/apps", ButtonStyle.PRIMARY),
                    DialogButtonSpec("لاحقاً", ButtonAction.DISMISS, "", ButtonStyle.SECONDARY),
                ),
            ),
        ),
        "شكر" to InjectionSpec(
            name = "شكر",
            dialog = DialogSpec(
                title = "شكراً لك ❤️",
                message = "دعمك هو ما يجعلنا نستمر. إن أعجبك التطبيق فلا تنسَ تقييمه.",
                iconEmoji = "❤️",
                buttons = listOf(
                    DialogButtonSpec("قيّم التطبيق", ButtonAction.RATE, "", ButtonStyle.PRIMARY),
                    DialogButtonSpec("إغلاق", ButtonAction.DISMISS, "", ButtonStyle.SECONDARY),
                ),
            ),
        ),
        "تنبيه" to InjectionSpec(
            name = "تنبيه",
            dialog = DialogSpec(
                title = "تنبيه مهم",
                message = "يرجى قراءة الشروط قبل المتابعة. يمكنك الرجوع لاحقاً في أي وقت.",
                iconEmoji = "⚠️",
                buttons = listOf(
                    DialogButtonSpec("حسناً", ButtonAction.DISMISS, "", ButtonStyle.PRIMARY),
                ),
            ),
        ),
        "دعم وقناة" to InjectionSpec(
            name = "دعم وقناة",
            dialog = DialogSpec(
                title = "نحن هنا لمساعدتك",
                message = "لأي استفسار تواصل معنا عبر تيليجرام أو واتساب.",
                iconEmoji = "💬",
                buttons = listOf(
                    DialogButtonSpec("تيليجرام", ButtonAction.TELEGRAM, "https://t.me/", ButtonStyle.PRIMARY),
                    DialogButtonSpec("واتساب", ButtonAction.WHATSAPP, "966500000000", ButtonStyle.SECONDARY),
                    DialogButtonSpec("مشاركة", ButtonAction.SHARE, "جرّب هذا التطبيق", ButtonStyle.SECONDARY),
                ),
            ),
            fab = FabSpec(enabled = true, shape = FabShape.CIRCLE, iconEmoji = "💬", action = ButtonAction.DISMISS),
        ),
    )
}

/**
 * The spec a new project starts from. The dialog content is what the user's app will show, so its
 * default buttons follow the language the user picked in the app rather than the core Arabic text.
 */
object DefaultSpec {
    fun create(context: android.content.Context): com.haqinpro.core.model.InjectionSpec {
        val buttons = listOf(
            com.haqinpro.core.model.DialogButtonSpec(
                context.getString(com.haqinpro.app.R.string.default_dialog_ok),
                com.haqinpro.core.model.ButtonAction.DISMISS,
                "",
                com.haqinpro.core.model.ButtonStyle.PRIMARY,
            ),
            com.haqinpro.core.model.DialogButtonSpec(
                context.getString(com.haqinpro.app.R.string.default_dialog_later),
                com.haqinpro.core.model.ButtonAction.DISMISS,
                "",
                com.haqinpro.core.model.ButtonStyle.SECONDARY,
            ),
        )
        return com.haqinpro.core.model.InjectionSpec(
            dialog = com.haqinpro.core.model.DialogSpec(buttons = buttons),
        )
    }
}
