package com.iqadam.english

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager

/** يبقي القراءة تعمل والشاشة مطفية: إشعار وأزرار سماعة. القارئ نفسه يبقى في الشاشة الرئيسية ([Host]). */
class ListenService : Service() {
    interface Host {
        val title: String
        val line: String
        val playing: Boolean
        /** الموضع والمدة الكلية بالميلي ثانية. */
        val at: Long
        val total: Long
        fun toggle()
        fun move(step: Int)
        fun quit()
    }
    companion object {
        var host: Host? = null
        private var live: ListenService? = null
        val on get() = live != null
        private const val CHANNEL = "listen"; private const val ID = 7
        fun start(c: Context) = runCatching { c.startForegroundService(Intent(c, ListenService::class.java)) }.isSuccess
        fun stop(c: Context) { c.stopService(Intent(c, ListenService::class.java)) }
        fun update() { live?.show() }
    }
    private val main = Handler(Looper.getMainLooper())
    private var session: MediaSession? = null
    private var lock: PowerManager.WakeLock? = null
    /** توقف طويل: نُنهي الخدمة حتى لا يبقى إشعار بلا فائدة. */
    private val idle = Runnable { host?.quit(); stopSelf() }
    private val unplugged = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { if (host?.playing == true) host?.toggle() } }

    override fun onBind(i: Intent?) = null

    override fun onCreate() {
        super.onCreate(); live = this
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL, "الاستماع والشاشة مطفية", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        session = MediaSession(this, "talaqa").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() { if (host?.playing == false) host?.toggle() }
                override fun onPause() { if (host?.playing == true) host?.toggle() }
                override fun onSkipToNext() { host?.move(1) }
                override fun onSkipToPrevious() { host?.move(-1) }
                override fun onStop() { idle.run() }
            }, main)
            isActive = true
        }
        lock = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "talaqa:listen").apply { setReferenceCounted(false) }
        registerReceiver(unplugged, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        val n = build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) else startForeground(ID, n)
    }

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        if (host == null) { stopSelf(); return START_NOT_STICKY }
        when (i?.action) { "toggle" -> host?.toggle(); "next" -> host?.move(1); "prev" -> host?.move(-1); "quit" -> { idle.run(); return START_NOT_STICKY } }
        show()
        return START_NOT_STICKY
    }

    private fun show() {
        val h = host ?: return stopSelf()
        main.removeCallbacks(idle)
        // المعالج ينام والشاشة مطفية بين جملة وأخرى لولا القفل؛ والمدة سقف أمان
        if (h.playing) lock?.acquire(30 * 60_000L) else { if (lock?.isHeld == true) lock?.release(); main.postDelayed(idle, 10 * 60_000L) }
        session?.setPlaybackState(PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_STOP)
            .setState(if (h.playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, h.at, if (h.playing) 1f else 0f).build())
        session?.setMetadata(MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, h.title).putString(MediaMetadata.METADATA_KEY_ARTIST, h.line).putLong(MediaMetadata.METADATA_KEY_DURATION, h.total).build())
        getSystemService(NotificationManager::class.java).notify(ID, build())
    }

    private fun build(): Notification {
        val h = host
        fun act(name: String, code: Int) = PendingIntent.getService(this, code, Intent(this, ListenService::class.java).setAction(name), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        fun button(res: Int, label: String, name: String, code: Int) = Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this, res), label, act(name, code)).build()
        val open = PendingIntent.getActivity(this, 3, Intent(this, MainActivity::class.java).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_app).setContentTitle(h?.title ?: "طلاقة").setContentText(h?.line.orEmpty())
            .setContentIntent(open).setDeleteIntent(act("quit", 14)).setVisibility(Notification.VISIBILITY_PUBLIC).setOngoing(h?.playing == true).setOnlyAlertOnce(true)
            .addAction(button(R.drawable.ic_prev, "السابقة", "prev", 11))
            .addAction(if (h?.playing == true) button(R.drawable.ic_pause, "إيقاف", "toggle", 12) else button(R.drawable.ic_play, "تشغيل", "toggle", 12))
            .addAction(button(R.drawable.ic_next, "التالية", "next", 13))
            .setStyle(Notification.MediaStyle().setMediaSession(session?.sessionToken).setShowActionsInCompactView(0, 1, 2)).build()
    }

    /** أُزيل التطبيق من قائمة التطبيقات: يتوقف كل شيء. */
    override fun onTaskRemoved(i: Intent?) { idle.run(); super.onTaskRemoved(i) }

    override fun onDestroy() {
        live = null; main.removeCallbacks(idle); runCatching { unregisterReceiver(unplugged) }
        session?.isActive = false; session?.release(); if (lock?.isHeld == true) lock?.release()
        super.onDestroy()
    }
}
