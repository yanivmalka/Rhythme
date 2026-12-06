package com.example.rhythme

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

/**
 * Playing on in the background (when the player chose so): while the app is out of sight the
 * practice goes on, and a notification stays up, like the phone's timer, with a Stop button. Back
 * in the app the notification goes away and everything is as it was.
 */
object BackgroundPlayback {
    /** The app is out of sight and the practice plays on. */
    @Volatile var active = false
        internal set
    /** Stops the practice (set by the play screen while it is shown). */
    @Volatile var stopper: (() -> Unit)? = null

    fun start(context: Context, bpm: Int) {
        active = true
        val i = Intent(context, PlaybackService::class.java).putExtra(EXTRA_BPM, bpm)
        try {
            ContextCompat.startForegroundService(context, i)
        } catch (e: Exception) { // not allowed now: plays on without the notification's Stop
            android.util.Log.w("Rhythme", "Background playback notification failed", e)
        }
    }

    fun stop(context: Context) {
        active = false
        context.stopService(Intent(context, PlaybackService::class.java))
    }

    internal const val EXTRA_BPM = "bpm"
}

class PlaybackService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            // The notification's Stop: the practice stops, and so does this
            Handler(Looper.getMainLooper()).post { BackgroundPlayback.stopper?.invoke() }
            BackgroundPlayback.active = false
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        val bpm = intent?.getIntExtra(BackgroundPlayback.EXTRA_BPM, 0) ?: 0
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(bpm), type)
        return START_NOT_STICKY
    }

    private fun notification(bpm: Int): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, getString(R.string.bg_channel), NotificationManager.IMPORTANCE_LOW).apply {
                    setShowBadge(false)
                }
            )
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
            flags
        )
        val stop = PendingIntent.getService(this, 1, Intent(this, PlaybackService::class.java).setAction(ACTION_STOP), flags)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(getString(R.string.bg_playing))
            .setContentText(if (bpm > 0) getString(R.string.bg_tempo, bpm) else null)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setUsesChronometer(true) // the time running, like a timer
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setContentIntent(open)
            .addAction(android.R.drawable.ic_media_pause, getString(R.string.bg_stop), stop)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
    }

    override fun onDestroy() {
        BackgroundPlayback.active = false
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "playback"
        private const val NOTIFICATION_ID = 7
        private const val ACTION_STOP = "com.example.rhythme.STOP"
    }
}
