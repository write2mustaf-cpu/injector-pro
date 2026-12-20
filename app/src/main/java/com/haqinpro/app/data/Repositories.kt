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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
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
    ): ProjectEntity {
        val now = System.currentTimeMillis()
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

    suspend fun delete(project: ProjectEntity, workspacesRoot: File) {
        dao.clearEvents(project.id)
        dao.delete(project.id)
        File(workspacesRoot, project.id).deleteRecursively()
        project.outputPath?.let { runCatching { File(it).delete() } }
    }
}

@Serializable
data class TemplatePayload(val name: String, val spec: InjectionSpec)

class TemplateRepository(private val dao: TemplateDao) {

    data class Template(val id: String, val name: String, val spec: InjectionSpec, val builtIn: Boolean)

    val templates: Flow<List<Template>> = dao.observeTemplates().map { list ->
        list.mapNotNull { entity ->
            val spec = runCatching { JsonCodec.json.decodeFromString<InjectionSpec>(entity.specJson) }
                .getOrNull() ?: return@mapNotNull null
            Template(entity.id, entity.name, spec, entity.builtIn)
        }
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
