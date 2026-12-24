package com.haqinpro.app.build

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.haqinpro.app.MainActivity
import com.haqinpro.app.R
import com.haqinpro.app.engine.EngineFacade
import com.haqinpro.core.model.StageStatus
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.haqinpro.app.ui.errors.ErrorText
import com.haqinpro.security.ScanReason
import com.haqinpro.security.SecuritySuite
import com.haqinpro.app.ui.locale.stageLabel

/**
 * Foreground service that owns the long build. Keeping the work here (instead of a
 * plain coroutine) means Android does not kill the pipeline while the user switches
 * away, and the notification reports real stage progress.
 */
@AndroidEntryPoint
class BuildService : Service() {

    @Inject
    lateinit var facade: EngineFacade

    @Inject
    lateinit var security: SecuritySuite

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val manager by lazy { getSystemService(NotificationManager::class.java) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val title = intent?.getStringExtra(EXTRA_TITLE) ?: getString(R.string.app_name)
        startForegroundCompat(notification(title, getString(R.string.svc_preparing), 0f, indeterminate = true))
        scope.launch(Dispatchers.IO) {
            // Last line of defence before anything is written: a build must not start on a
            // process the policy has just declared compromised.
            val allowed = runCatching { security.engine.scan(ScanReason.BEFORE_SENSITIVE) }
                .getOrNull()?.sensitiveWorkAllowed ?: true
            if (allowed) {
                facade.executePending()
            } else {
                facade.cancel()
            }
        }
        scope.launch {
            facade.state.collect { state ->
                val progress = state.progress
                val text = when {
                    state.error != null ->
                        state.error?.let { ErrorText.title(this@BuildService, it) } ?: getString(R.string.svc_build_failed)
                    state.finished -> getString(R.string.svc_build_ok)
                    else -> "${stageLabel(this@BuildService, state.stage)} — ${state.message}"
                }
                manager.notify(
                    NOTIFICATION_ID,
                    notification(
                        title = title,
                        text = text,
                        progress = progress,
                        indeterminate = state.running && state.status == StageStatus.STARTED,
                    )
                )
                if (state.finished) {
                    stopForegroundCompat()
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundCompat() {
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun notification(
        title: String,
        text: String,
        progress: Float,
        indeterminate: Boolean,
    ): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_IMMUTABLE else 0,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(pending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, (progress * 100).toInt().coerceIn(0, 100), indeterminate)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "haqin_build"
        const val NOTIFICATION_ID = 4201
        const val EXTRA_TITLE = "title"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(NotificationManager::class.java)
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.svc_channel_name),
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = context.getString(R.string.svc_channel_desc)
                    setShowBadge(false)
                }
                manager.createNotificationChannel(channel)
            }
        }

        fun start(context: Context, title: String) {
            ensureChannel(context)
            val intent = Intent(context, BuildService::class.java).putExtra(EXTRA_TITLE, title)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
