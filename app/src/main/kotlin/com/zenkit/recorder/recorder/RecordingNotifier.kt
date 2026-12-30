package com.zenkit.recorder.recorder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.zenkit.recorder.MainActivity
import com.zenkit.recorder.R
import com.zenkit.recorder.domain.recording.RecorderStatus
import com.zenkit.recorder.domain.recording.RecordingFormatter

/** Ongoing foreground-service notification showing the recording state and quick actions. */
object RecordingNotifier {
    const val CHANNEL_ID = "recording_status"
    const val NOTIFICATION_ID = 1001

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.recording_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.recording_channel_description)
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
    }

    fun build(
        context: Context,
        status: RecorderStatus,
        elapsedMs: Long,
        pausedByFocusLoss: Boolean = false,
    ): Notification {
        ensureChannel(context)
        val recording = status == RecorderStatus.RECORDING

        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_OPEN_RECORDER, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val toggleIntent = PendingIntent.getService(
            context,
            1,
            Intent(context, RecordingService::class.java).setAction(RecordingService.ACTION_TOGGLE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = PendingIntent.getService(
            context,
            2,
            Intent(context, RecordingService::class.java).setAction(RecordingService.ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = context.getString(
            if (recording) R.string.notification_recording else R.string.notification_paused,
        )
        val text = if (!recording && pausedByFocusLoss) {
            context.getString(R.string.notification_text_focus_paused)
        } else {
            context.getString(R.string.notification_text, RecordingFormatter.formatDuration(elapsedMs))
        }
        val toggleLabel = context.getString(
            if (recording) R.string.notification_action_pause else R.string.notification_action_resume,
        )

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, toggleLabel, toggleIntent)
            .addAction(0, context.getString(R.string.notification_action_stop), stopIntent)
            .build()
    }

    fun update(
        context: Context,
        status: RecorderStatus,
        elapsedMs: Long,
        pausedByFocusLoss: Boolean = false,
    ) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        runCatching { manager.notify(NOTIFICATION_ID, build(context, status, elapsedMs, pausedByFocusLoss)) }
    }
}
