package com.haqinpro.app.install

import android.app.Application
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.test.core.app.ApplicationProvider
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.engine.install.InstallResult
import com.haqinpro.engine.install.InstallResultBus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The receiver runs in the background, where an uncaught exception kills the process. It must survive
 * a malformed broadcast, launch the system confirmation when asked, and publish every failure so the
 * result screen can explain it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [33])
class InstallResultReceiverTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val receiver = InstallResultReceiver()

    private fun broadcast(
        status: Int,
        message: String? = null,
        confirmation: Intent? = null,
    ): Intent = Intent().apply {
        putExtra(PackageInstaller.EXTRA_STATUS, status)
        if (message != null) putExtra(PackageInstaller.EXTRA_STATUS_MESSAGE, message)
        if (confirmation != null) putExtra(Intent.EXTRA_INTENT, confirmation)
    }

    /** Subscribes before the broadcast, because the bus does not replay to late collectors. */
    private fun CoroutineScope.expectResult(): Deferred<InstallResult> =
        async(start = CoroutineStart.UNDISPATCHED) {
            withTimeout(5_000) { InstallResultBus.stream.first() }
        }

    @Test
    fun `user action required launches the system dialog and reports no failure`() = runBlocking {
        val pending = expectResult()
        val confirmation = Intent(Intent.ACTION_VIEW).setPackage("com.android.packageinstaller")

        receiver.onReceive(
            application,
            broadcast(PackageInstaller.STATUS_PENDING_USER_ACTION, confirmation = confirmation),
        )

        val started = shadowOf(application).nextStartedActivity
        assertNotNull("the confirmation activity must be started", started)
        assertEquals("com.android.packageinstaller", started!!.`package`)
        assertNull(
            "no failure may be published while the user is deciding",
            withTimeoutOrNull(200) { pending.await() },
        )
    }

    @Test
    fun `a user action broadcast without an intent neither crashes nor publishes`() = runBlocking {
        val pending = expectResult()
        receiver.onReceive(application, broadcast(PackageInstaller.STATUS_PENDING_USER_ACTION))
        assertNull(shadowOf(application).nextStartedActivity)
        assertNull(withTimeoutOrNull(200) { pending.await() })
    }

    @Test
    fun `a failure is published with the mapped code`() = runBlocking {
        val pending = expectResult()
        receiver.onReceive(
            application,
            broadcast(PackageInstaller.STATUS_FAILURE, "INSTALL_FAILED_VERSION_DOWNGRADE: newer installed"),
        )
        val result = pending.await()
        assertFalse(result.success)
        assertEquals(ErrorCode.INSTALL_VERSION_DOWNGRADE, result.code)
    }

    @Test
    fun `a broadcast with no status at all is treated as an unknown failure`() = runBlocking {
        val pending = expectResult()
        receiver.onReceive(application, Intent())
        val result = pending.await()
        assertFalse(result.success)
        assertEquals(ErrorCode.INSTALL_UNKNOWN, result.code)
    }
}
