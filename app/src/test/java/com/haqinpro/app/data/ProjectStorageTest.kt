package com.haqinpro.app.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.haqinpro.app.engine.Workspace
import com.haqinpro.core.model.InjectionSpec
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Storage accounting and deletion must touch the real filesystem, not just the database. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, sdk = [33])
class ProjectStorageTest {

    @get:Rule
    val hilt = HiltAndroidRule(this)

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps {
        fun projects(): ProjectRepository
        fun workspace(): Workspace
    }

    private lateinit var projects: ProjectRepository
    private lateinit var workspace: Workspace

    @Before
    fun setUp() {
        hilt.inject()
        val deps = dagger.hilt.android.EntryPointAccessors.fromApplication(
            ApplicationProvider.getApplicationContext<Application>(),
            Deps::class.java,
        )
        projects = deps.projects()
        workspace = deps.workspace()
    }

    private fun create(): ProjectEntity = runBlocking {
        projects.create(
            name = "مشروع مساحة",
            packageName = "com.example.space",
            versionName = "1.0",
            versionCode = 1,
            inputPath = File(workspace.root, "input.apk").absolutePath,
            spec = InjectionSpec(),
        )
    }

    @Test
    fun `storage counts the workspace files of a project`() {
        val project = create()
        val unpacked = File(workspace.projectDir(project.id), "unpacked").apply { mkdirs() }
        File(unpacked, "classes.dex").writeBytes(ByteArray(20_000))
        File(unpacked, "resources.arsc").writeBytes(ByteArray(5_000))

        val bytes = runBlocking { projects.storageBytes(project, workspace.root) }
        assertTrue("expected at least the 25 KB written, got $bytes", bytes >= 25_000)
    }

    @Test
    fun `deleting a project removes its rows and its workspace`() {
        val project = create()
        val dir = workspace.projectDir(project.id)
        File(dir, "unpacked").mkdirs()
        File(dir, "unpacked/host.apk").writeBytes(ByteArray(1_024))
        assertTrue(dir.exists())

        runBlocking {
            projects.delete(project, workspace.root)
            assertNull(projects.byId(project.id))
        }
        assertFalse("workspace must be gone", dir.exists())
    }

    @Test
    fun `a deleted project no longer reports storage`() {
        val project = create()
        File(workspace.projectDir(project.id), "x.bin").apply {
            parentFile?.mkdirs()
            writeBytes(ByteArray(4_096))
        }
        val before = runBlocking { projects.storageBytes(project, workspace.root) }
        assertEquals(4_096, before)

        runBlocking { projects.delete(project, workspace.root) }
        val after = runBlocking { projects.storageBytes(project, workspace.root) }
        assertEquals(0, after)
    }
}
