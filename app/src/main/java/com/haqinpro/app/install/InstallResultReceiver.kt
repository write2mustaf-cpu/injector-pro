package com.haqinpro.app.install

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import com.haqinpro.engine.install.ApkInstaller
import com.haqinpro.engine.install.InstallResultBus

/**
 * Receives the outcome of a PackageInstaller session and forwards it to the UI.
 * The system sends the "user action required" case when it needs a confirmation tap.
 */
class InstallResultReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            val confirmation = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
            confirmation?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (confirmation != null) {
                runCatching { context.startActivity(confirmation) }
            }
            return
        }
        InstallResultBus.publish(ApkInstaller(context).mapFailure(status, message))
    }
}
