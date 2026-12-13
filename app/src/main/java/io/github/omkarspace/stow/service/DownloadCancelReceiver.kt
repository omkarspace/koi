package io.github.omkarspace.stow.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.omkarspace.stow.StowApplication

/**
 * Handles the "Cancel" action directly from an active download progress notification.
 */
class DownloadCancelReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_CANCEL_DOWNLOAD) return
        val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
        val app = context.applicationContext as? StowApplication ?: return
        app.container.downloadQueueManager.cancel(taskId)
    }

    companion object {
        const val ACTION_CANCEL_DOWNLOAD = "io.github.omkarspace.stow.ACTION_CANCEL_DOWNLOAD"
        const val EXTRA_TASK_ID = "extra_task_id"
    }
}
