package com.haqinpro.app.engine

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WorkspaceTest {

    @get:Rule
    val temp = TemporaryFolder()

    private fun workspace() = Workspace(temp.newFolder("projects"), temp.newFolder("outputs"))

    @Test
    fun keeps_one_copy_of_the_original_package() {
        val input = temp.newFile("input.apk").apply { writeText("original-bytes") }
        val workspace = workspace()

        val copy = workspace.keepOriginal("p1", input)

        assertNotNull(copy)
        assertEquals("original-bytes", copy!!.readText())
        assertEquals(copy.absolutePath, workspace.originalApk("p1")?.absolutePath)
    }

    @Test
    fun does_not_copy_again_when_the_size_already_matches() {
        val input = temp.newFile("input.apk").apply { writeText("same-size") }
        val workspace = workspace()
        val first = workspace.keepOriginal("p1", input)!!

        input.writeText("new-bytes")
        val second = workspace.keepOriginal("p1", input)!!

        assertEquals(first.absolutePath, second.absolutePath)
        assertEquals("same-size", second.readText())
    }

    @Test
    fun reports_no_original_when_the_input_is_missing() {
        val workspace = workspace()

        assertNull(workspace.keepOriginal("p1", File(temp.root, "absent.apk")))
        assertNull(workspace.originalApk("p1"))
    }

    @Test
    fun output_names_are_sanitised_and_keep_the_apk_suffix() {
        val workspace = workspace()

        val file = workspace.outputFile("مساعدي/1.3.0 نسخة")

        assertEquals("apk", file.extension)
        assertEquals("outputs", file.parentFile.name)
        assertEquals(false, file.name.contains("/"))
    }
}
