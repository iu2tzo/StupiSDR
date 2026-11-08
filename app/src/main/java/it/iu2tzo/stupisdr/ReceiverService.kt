package it.iu2tzo.stupisdr

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.wifi.WifiManager
import android.os.IBinder
import android.os.PowerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Servizio in primo piano di tipo mediaPlayback: tiene vivo il processo (audio, socket, Wi-Fi)
 * a schermo spento e mostra i controlli nella notifica e nella lock screen.
 */
class ReceiverService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var session: MediaSession? = null
    private var wake: PowerManager.WakeLock? = null
    private var wifi: WifiManager.WifiLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    /** App rimossa dai recenti senza ricezione attiva: il servizio non deve restare. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        if (SdrEngine.state.value.link == Link.Idle) stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Ricezione in corso", NotificationManager.IMPORTANCE_LOW))
        session = MediaSession(this, "StupiSDR").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onStop() { SdrEngine.disconnect() }
                override fun onPause() { SdrEngine.disconnect() }
            })
            isActive = true
        }
        wake = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "StupiSDR:rx").apply { acquire(12 * 60 * 60 * 1000L) }
        wifi = getSystemService(WifiManager::class.java)
            .createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "StupiSDR:wifi").apply { acquire() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { SdrEngine.disconnect(); stopSelf(); return START_NOT_STICKY }
        if (android.os.Build.VERSION.SDK_INT >= 29)
            startForeground(NOTIF_ID, buildNotification(SdrEngine.state.value),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        else startForeground(NOTIF_ID, buildNotification(SdrEngine.state.value))
        scope.launch {
            SdrEngine.state
                .map { s -> Triple(s.serverName, formatFreq(s.freq), "${s.mode.uppercase()}|${s.link}") }
                .distinctUntilChanged()
                .collect {
                    val s = SdrEngine.state.value
                    getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification(s))
                    updateSession(s)
                }
        }
        return START_NOT_STICKY
    }

    private fun updateSession(s: RxState) {
        val sess = session ?: return
        sess.setMetadata(MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, "${formatFreq(s.freq)} ${s.mode.uppercase()}")
            .putString(MediaMetadata.METADATA_KEY_ARTIST, s.serverName.ifBlank { s.serverUrl }).build())
        sess.setPlaybackState(PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_STOP or PlaybackState.ACTION_PAUSE)
            .setState(if (s.link == Link.Connected) PlaybackState.STATE_PLAYING else PlaybackState.STATE_BUFFERING,
                PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f).build())
    }

    private fun buildNotification(s: RxState): Notification {
        val open = PendingIntent.getActivity(this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1,
            Intent(this, ReceiverService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
        val title = if (s.link == Link.Connected) "${formatFreq(s.freq)} · ${s.mode.uppercase()}" else "Connessione in corso…"
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title)
            .setContentText(s.serverName.ifBlank { s.serverUrl })
            .setContentIntent(open)
            .setOngoing(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(Notification.Action.Builder(null, "Disconnetti", stop).build())
            .setStyle(Notification.MediaStyle().setMediaSession(session?.sessionToken))
            .build()
    }

    override fun onDestroy() {
        scope.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        getSystemService(NotificationManager::class.java).cancel(NOTIF_ID)
        session?.release(); session = null
        wake?.let { if (it.isHeld) it.release() }
        wifi?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "rx"
        private const val NOTIF_ID = 1
        private const val ACTION_STOP = "it.iu2tzo.stupisdr.STOP"

        fun start(ctx: Context) {
            ctx.startForegroundService(Intent(ctx, ReceiverService::class.java))
        }

        fun stop(ctx: Context) { ctx.stopService(Intent(ctx, ReceiverService::class.java)) }

        fun formatFreq(hz: Double): String {
            val mhz = hz / 1e6
            return if (mhz >= 1) String.format(Locale.US, "%.4f MHz", mhz)
            else String.format(Locale.US, "%.2f kHz", hz / 1e3)
        }
    }
}
