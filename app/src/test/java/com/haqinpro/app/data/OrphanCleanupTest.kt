package com.haqinpro.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class OrphanCleanupTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun dir(name: String): File = tmp.newFolder(name)

    @Test
    fun `only folders without a project row are considered leftovers`() {
        val known = "11111111-1111-1111-1111-111111111111"
        val active = dir(known)
        val leftover = dir("deadbeef-0000-0000-0000-000000000000")
        val plan = planOrphanCleanup(listOf(active, leftover), setOf(known))
        assertEquals(listOf(leftover.name), plan.map { it.name })
    }

    @Test
    fun `reserved engine folders are never deleted`() {
        val plan = planOrphanCleanup(
            listOf(dir("tmp"), dir("cache"), dir("logs"), dir("abc")),
            emptySet(),
        )
        assertEquals(listOf("abc"), plan.map { it.name })
    }

    @Test
    fun `plain files in the workspace root are ignored`() {
        val file = File(tmp.root, "notes.txt").apply { writeText("x") }
        assertTrue(planOrphanCleanup(listOf(file), emptySet()).isEmpty())
    }

    @Test
    fun `a clean workspace yields an empty plan`() {
        val known = setOf("a", "b")
        val plan = planOrphanCleanup(listOf(dir("a"), dir("b")), known)
        assertTrue(plan.isEmpty())
    }

    @Test
    fun `deleting the plan leaves project folders untouched`() {
        val known = "keep-me"
        val active = File(tmp.newFolder(known), "input.apk").apply { writeBytes(ByteArray(10)) }
        val leftover = File(tmp.newFolder("throw-me"), "input.apk").apply { writeBytes(ByteArray(10)) }

        planOrphanCleanup(listOf(active.parentFile, leftover.parentFile), setOf(known))
            .forEach { com.haqinpro.core.util.IoUtils.deleteRecursively(it) }

        assertTrue(active.exists())
        assertTrue(!leftover.exists())
    }
}
