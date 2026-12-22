package com.haqinpro.app.ui.components

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.haqinpro.app.R
import java.io.File

/**
 * Sharing used to be a bare `startActivity` whose failure was discarded: when the file fell outside
 * the provider's roots it threw straight out of the click handler, and when no app could handle the
 * type the user saw nothing at all. Both cases now come back as a result the screen can report.
 */
object Sharing {

    sealed interface Outcome {
        data object Shared : Outcome

        /** Nothing on the device can receive this share. */
        data object NoReceiver : Outcome

        /** The file is not inside a path declared in file_paths.xml. */
        data class NotShareable(val reason: String) : Outcome

        data class Failed(val reason: String) : Outcome
    }

    fun shareFile(context: Context, file: File, mime: String, title: String): Outcome {
        if (!file.exists()) {
            return Outcome.Failed(context.getString(R.string.share_file_missing, file.name))
        }
        val uri = try {
            FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        } catch (error: IllegalArgumentException) {
            return Outcome.NotShareable(error.message ?: context.getString(R.string.share_outside_dirs))
        } catch (error: Throwable) {
            return Outcome.Failed(error.message ?: context.getString(R.string.share_prepare_failed))
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return launch(context, intent, title)
    }

    fun shareText(context: Context, subject: String, body: String, title: String): Outcome {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        return launch(context, intent, title)
    }

    private fun launch(context: Context, intent: Intent, title: String): Outcome {
        val chooser = Intent.createChooser(intent, title)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(chooser)
            Outcome.Shared
        } catch (error: android.content.ActivityNotFoundException) {
            Outcome.NoReceiver
        } catch (error: Throwable) {
            Outcome.Failed(error.message ?: context.getString(R.string.share_chooser_failed))
        }
    }

    /**
     * Sentence the screens show when a share does not start. The context decides the language, so
     * callers must pass the one they render with (the language-wrapped context).
     */
    fun message(context: Context, outcome: Outcome): String? = when (outcome) {
        Outcome.Shared -> null
        Outcome.NoReceiver -> context.getString(R.string.share_no_receiver)
        is Outcome.NotShareable -> context.getString(R.string.share_not_shareable)
        is Outcome.Failed -> context.getString(R.string.share_failed, outcome.reason)
    }
}
