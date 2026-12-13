package io.github.omkarspace.koi.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.omkarspace.koi.KoiApplication

/**
 * Handles the "Cancel" action directly from an active download progress notification.
 */
class DownloadCancelReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_CANCEL_DOWNLOAD) return
        val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
        val app = context.applicationContext as? KoiApplication ?: return
        app.container.downloadQueueManager.cancel(taskId)
    }

    companion object {
        const val ACTION_CANCEL_DOWNLOAD = "io.github.omkarspace.koi.ACTION_CANCEL_DOWNLOAD"
        const val EXTRA_TASK_ID = "extra_task_id"
    }
}
