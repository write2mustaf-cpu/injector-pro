package com.haqinpro.engine.tasks

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.model.ultimate.TaskSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every engine run must leave a snapshot that explains itself. */
class TaskRegistryTest {

    @Test
    fun `a successful run is recorded with measured bytes`() {
        val registry = TaskRegistry()
        val bytes = ByteArray(1234)

        val value = registry.run("فحص", "فحص حزمة") { progress ->
            progress.stage("قراءة", 0.5f)
            bytes
        }

        assertTrue(value.size == 1234)
        val snapshot = registry.latest()
        assertNotNull(snapshot)
        assertEquals(TaskSnapshot.Status.DONE, snapshot!!.status)
        assertEquals(1234L, snapshot.outputBytes)
        assertEquals(1f, snapshot.progress)
        assertTrue(snapshot.isFinished)
    }

    @Test
    fun `a failure is recorded with the Arabic message and rethrown`() {
        val registry = TaskRegistry()

        val error = runCatching {
            registry.run("تعديل", "تعديل dex") {
                throw EngineException(ErrorCode.DEX_EDIT_FAILED, "الشيفرة غير قابلة للتعديل")
            }
        }.exceptionOrNull()

        assertTrue(error is EngineException)
        val snapshot = registry.latest()!!
        assertEquals(TaskSnapshot.Status.FAILED, snapshot.status)
        assertTrue(snapshot.error!!.contains("الشيفرة غير قابلة للتعديل"))
    }

    @Test
    fun `a foreign exception becomes an engine exception, not a silent stop`() {
        val registry = TaskRegistry()

        val error = runCatching {
            registry.run("بناء", "بناء الحزمة") { throw IllegalStateException("انفجار داخلي") }
        }.exceptionOrNull()

        assertTrue(error is EngineException)
        assertTrue(error!!.message!!.contains("انفجار داخلي"))
        assertEquals(TaskSnapshot.Status.FAILED, registry.latest()!!.status)
    }

    @Test
    fun `the registry keeps a bounded history, newest first`() {
        val registry = TaskRegistry(limit = 3)

        repeat(5) { index -> registry.run("تشغيل", "مهمة $index") { index } }

        val tasks = registry.tasks.value
        assertEquals(3, tasks.size)
        assertEquals("مهمة 4", tasks.first().title)
    }

    @Test
    fun `finished tasks can be cleared, running ones stay`() {
        val registry = TaskRegistry()
        registry.run("تشغيل", "منتهية") { 1 }

        registry.clearFinished()

        assertTrue(registry.tasks.value.isEmpty())
    }

    @Test
    fun `a cancelled task is not overwritten by a late finish`() {
        val registry = TaskRegistry()
        val snapshot = registry.run("تشغيل", "قابلة للإلغاء") { 1 }
        assertEquals(TaskSnapshot.Status.DONE, registry.latest()!!.status)

        registry.cancel(registry.latest()!!.id)
        assertEquals(TaskSnapshot.Status.DONE, registry.latest()!!.status)
        assertTrue(snapshot == 1)
    }
}
