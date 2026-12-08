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
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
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
    /** Pause and play on from the notification (set by the play screen). */
    @Volatile var pauser: (() -> Unit)? = null
    @Volatile var resumer: (() -> Unit)? = null
    /** Paused from the notification: the practice is stopped, the notification stays, with "play on". */
    @Volatile var paused = false
        internal set
    /** What plays now, kept up to date by the play screen; the notification shows it. */
    @Volatile var now: NowPlaying = NowPlaying()

    fun start(context: Context, bpm: Int) {
        active = true
        paused = false
        val i = Intent(context, PlaybackService::class.java).putExtra(EXTRA_BPM, bpm)
        try {
            ContextCompat.startForegroundService(context, i)
        } catch (e: Exception) { // not allowed now: plays on without the notification's Stop
            android.util.Log.w("Rhythme", "Background playback notification failed", e)
        }
    }

    /**
     * Back in the app: the notification goes. Sent to the service as a command (not stopService),
     * so a start still on its way is first completed and then ended: a foreground service stopped
     * before it showed its notification makes Android close the app.
     */
    fun stop(context: Context) {
        active = false
        paused = false
        try {
            context.startService(Intent(context, PlaybackService::class.java).setAction(ACTION_DISMISS))
        } catch (e: Exception) { // not allowed now: stop it the plain way
            context.stopService(Intent(context, PlaybackService::class.java))
        }
    }

    internal const val EXTRA_BPM = "bpm"
    internal const val ACTION_DISMISS = "com.example.rhythme.DISMISS"
}

/** The notification's view of the practice: the scale and its root, the rhythm, the note sounding now. */
data class NowPlaying(
    val bpm: Int = 0,
    val meter: String = "",
    val noteValue: String = "",
    /** e.g. "C4 major"; empty with no scale. */
    val scale: String = "",
    /** The note sounding now, e.g. "E". */
    val current: String? = null,
    val demo: Boolean = false
)

class PlaybackService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    private val handler = Handler(Looper.getMainLooper())
    private var frame = 0
    private var startedAt = System.currentTimeMillis()
    // Every beat or so the notification is redrawn: the man dances a new step, the note sounding
    // now and any change are shown. (Not faster: the phone drops notifications updated too often.)
    private val ticker = object : Runnable {
        override fun run() {
            if (!BackgroundPlayback.active) return
            frame++
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification())
            val beat = if (BackgroundPlayback.now.bpm > 0) 60000L / BackgroundPlayback.now.bpm else 1000L
            handler.postDelayed(this, beat.coerceIn(MIN_TICK_MS, 1500L))
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            BackgroundPlayback.ACTION_DISMISS -> {
                // Back in the app: the notification goes, the music plays on in the app
                handler.removeCallbacks(ticker)
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                // The notification's Stop: the practice stops, and so does this
                handler.removeCallbacks(ticker)
                handler.post { BackgroundPlayback.stopper?.invoke() }
                BackgroundPlayback.active = false
                BackgroundPlayback.paused = false
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                BackgroundPlayback.paused = true
                handler.post { BackgroundPlayback.pauser?.invoke(); refresh() }
                return START_NOT_STICKY
            }
            ACTION_RESUME -> {
                BackgroundPlayback.paused = false
                startedAt = System.currentTimeMillis()
                handler.post { BackgroundPlayback.resumer?.invoke(); refresh() }
                return START_NOT_STICKY
            }
        }
        val bpm = intent?.getIntExtra(BackgroundPlayback.EXTRA_BPM, 0) ?: 0
        if (BackgroundPlayback.now.bpm == 0 && bpm > 0) BackgroundPlayback.now = BackgroundPlayback.now.copy(bpm = bpm)
        startedAt = System.currentTimeMillis()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(), type)
        handler.removeCallbacks(ticker)
        handler.postDelayed(ticker, MIN_TICK_MS)
        return START_NOT_STICKY
    }

    private fun refresh() {
        if (BackgroundPlayback.active) getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification())
    }

    private fun notification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, getString(R.string.bg_channel), NotificationManager.IMPORTANCE_LOW).apply {
                    setShowBadge(false)
                }
            )
        }
        val np = BackgroundPlayback.now
        val paused = BackgroundPlayback.paused
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
            flags
        )
        fun action(a: String, code: Int) = PendingIntent.getService(this, code, Intent(this, PlaybackService::class.java).setAction(a), flags)
        // One line when folded: the scale and the tempo; unfolded: the scale, the rhythm and the note now
        val rhythm = listOf(
            if (np.bpm > 0) getString(R.string.bg_bpm, np.bpm) else "",
            np.meter,
            np.noteValue
        ).filter { it.isNotEmpty() }.joinToString(" · ")
        val short = listOf(np.scale, if (np.bpm > 0) getString(R.string.bg_bpm, np.bpm) else "").filter { it.isNotEmpty() }.joinToString(" · ")
        val lines = buildList {
            if (np.scale.isNotEmpty()) add(getString(R.string.bg_scale_line, np.scale))
            if (rhythm.isNotEmpty()) add(getString(R.string.bg_rhythm_line, rhythm))
            if (!paused && np.current != null) add(getString(R.string.bg_now_line, np.current))
            add(getString(if (paused) R.string.bg_paused_hint else R.string.bg_tap_hint))
        }
        val b = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setLargeIcon(dancer(paused))
            .setContentTitle(getString(if (paused) R.string.bg_paused else R.string.bg_playing) + if (np.demo) getString(R.string.bg_demo_suffix) else "")
            .setContentText(short.ifEmpty { lines.last() })
            .setStyle(NotificationCompat.BigTextStyle().bigText(lines.joinToString("\n")))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setUsesChronometer(!paused) // the time running, like a timer (still while paused)
            .setWhen(startedAt)
            .setShowWhen(!paused)
            .setContentIntent(open)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        if (paused) b.addAction(android.R.drawable.ic_media_play, getString(R.string.bg_resume), action(ACTION_RESUME, 3))
        else b.addAction(android.R.drawable.ic_media_pause, getString(R.string.bg_pause), action(ACTION_PAUSE, 2))
        b.addAction(android.R.drawable.ic_menu_close_clear_cancel, getString(R.string.bg_stop), action(ACTION_STOP, 1))
        return b.build()
    }

    /** The little man of the graph, dancing a new step at every redraw; paused, he stands and waits. */
    private fun dancer(paused: Boolean): Bitmap {
        val px = 128
        val img = ImageBitmap(px, px)
        val steps = arrayOf(ManShape.DANCE, ManShape.CHEER, ManShape.DANCE, ManShape.AIR, ManShape.DANCE, ManShape.WAVE)
        val shape = if (paused) ManShape.HIPS else steps[frame % steps.size]
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(img), Size(px.toFloat(), px.toFloat())) {
            drawCircle(DancerBack, radius = px / 2f, center = Offset(px / 2f, px / 2f))
            val h = px * 0.62f
            val lift = if (!paused && shape == ManShape.AIR) px * 0.08f else 0f
            val (arms, legs) = manLimbs(shape, frame * 0.25f)
            val tilt = if (paused) 0f else if (frame % 2 == 0) 8f else -8f
            drawFigure(Offset(px / 2f, px * 0.84f - lift), h, if (paused) DancerIdle else com.example.rhythme.ui.theme.Hit, tilt, arms, legs)
        }
        return img.asAndroidBitmap()
    }

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        BackgroundPlayback.active = false
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "playback"
        private const val NOTIFICATION_ID = 7
        private const val ACTION_STOP = "com.example.rhythme.STOP"
        private const val ACTION_PAUSE = "com.example.rhythme.PAUSE"
        private const val ACTION_RESUME = "com.example.rhythme.RESUME"
        private const val MIN_TICK_MS = 700L
        private val DancerBack = androidx.compose.ui.graphics.Color(0xFF1B2230)
        private val DancerIdle = androidx.compose.ui.graphics.Color(0xFF9AA4B5)
    }
}
