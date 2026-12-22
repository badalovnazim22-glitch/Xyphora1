package com.xyphora.player
import android.app.*
import android.content.*
import android.media.*
import android.media.audiofx.*
import android.os.*
import kotlin.math.*
class PlaybackService : Service() {
    companion object {
        const val UPDATE = "com.xyphora.player.UPDATE"
        var instance: PlaybackService? = null
    }
    var queue = arrayListOf<Track>()
    var index = -1
    var player: MediaPlayer? = null
    var playing = false
    var shuffle = false
    var repeat = false
    var bass = 0
    val levels = IntArray(5)
    private var eq: Equalizer? = null
    private var effect: BassBoost? = null
    inner class Local : Binder() { fun get() = this@PlaybackService }
    private val binder = Local()
    override fun onBind(i: Intent?): IBinder = binder
    fun saveSettings() {
        val e = getSharedPreferences("playback", 0).edit().putBoolean("shuffle", shuffle).putBoolean("repeat", repeat).putInt("bass", bass)
        for (i in 0..4) e.putInt("band$i", levels[i])
        e.apply()
    }
    override fun onCreate() {
        super.onCreate()
        instance = this
        val prefs = getSharedPreferences("playback", 0)
        shuffle = prefs.getBoolean("shuffle", false)
        repeat = prefs.getBoolean("repeat", false)
        bass = prefs.getInt("bass", 0)
        for (i in 0..4) levels[i] = prefs.getInt("band$i", 0)
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("playback", "Music playback", NotificationManager.IMPORTANCE_LOW))
    }
    fun current(): Track? = queue.getOrNull(index)
    fun start(q: ArrayList<Track>, i: Int) {
        if (i !in q.indices) return
        queue = ArrayList(q); index = i; load()
    }
    fun setBand(band: Int, value: Int) {
        if (band !in levels.indices) return
        levels[band] = value; saveSettings()
        try { eq?.let { if (band < it.numberOfBands) { val r = it.bandLevelRange; it.setBandLevel(band.toShort(), value.coerceIn(r[0].toInt(), r[1].toInt()).toShort()) } } } catch (_: Exception) {}
    }
    private var listeningSince = 0L
    private fun beginListening() { listeningSince = android.os.SystemClock.elapsedRealtime() }
    private fun endListening() {
        if (listeningSince == 0L) return
        val now = android.os.SystemClock.elapsedRealtime()
        val delta = now - listeningSince
        listeningSince = 0L
        val p = getSharedPreferences("listening_time", 0)
        val month = java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.US).format(java.util.Date())
        p.edit().putLong("total", p.getLong("total", 0L) + delta)
            .putLong(month, p.getLong(month, 0L) + delta).apply()
    }
    fun listeningTime(month: Boolean): Long {
        val p = getSharedPreferences("listening_time", 0)
        val key = if (month) java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.US).format(java.util.Date()) else "total"
        return p.getLong(key, 0L) + if (listeningSince != 0L) android.os.SystemClock.elapsedRealtime() - listeningSince else 0L
    }
    private fun release() {
        endListening()
        eq?.release(); eq = null
        effect?.release(); effect = null
        player?.release(); player = null
    }
    private fun load() {
        release(); playing = false
        val t = current() ?: return
        try {
            val p = MediaPlayer()
            player = p
            p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            p.setDataSource(this, t.uri)
            p.setOnPreparedListener {
                if (it === player) {
                    try { effect = BassBoost(0, it.audioSessionId).also { e -> e.setStrength(bass.toShort()); e.enabled = bass > 0 } } catch (_: Exception) {}
                    try { eq = Equalizer(0, it.audioSessionId).also { e -> e.enabled = true }; for (b in 0 until min(5, eq!!.numberOfBands.toInt())) setBand(b, levels[b]) } catch (_: Exception) {}
                    it.start(); playing = true; beginListening()
                    val history = getSharedPreferences("history", 0)
                    val key = t.id.toString()
                    history.edit().putInt(key, history.getInt(key, 0) + 1).apply()
                    notifyUI()
                }
            }
            p.setOnCompletionListener {
                if (it === player) {
                    if (repeat) { endListening(); it.seekTo(0); it.start(); beginListening() }
                    else if (index + 1 < queue.size || shuffle) next()
                    else { endListening(); playing = false; notifyUI() }
                }
            }
            p.setOnErrorListener { _, _, _ -> playing = false; notifyUI(); true }
            p.prepareAsync(); notifyUI()
        } catch (_: Exception) { playing = false; notifyUI() }
    }
    fun toggle() {
        val p = player
        if (p == null) { if (current() != null) load(); return }
        try { if (playing) { p.pause(); endListening(); playing = false } else { p.start(); beginListening(); playing = true }; notifyUI() } catch (_: Exception) {}
    }
    fun next() {
        if (queue.isEmpty()) return
        index = if (shuffle && queue.size > 1) (index + 1 + (Math.random() * (queue.size - 1)).toInt()) % queue.size else (index + 1) % queue.size
        load()
    }
    fun prev() { if (queue.isNotEmpty()) { index = (index - 1 + queue.size) % queue.size; load() } }
    fun position() = try { player?.currentPosition ?: 0 } catch (_: Exception) { 0 }
    fun duration() = try { player?.duration ?: 0 } catch (_: Exception) { 0 }
    fun seek(ms: Int) { try { player?.seekTo(ms) } catch (_: Exception) {} }
    fun applyBass(v: Int) { bass = v; saveSettings(); try { effect?.let { it.setStrength(v.toShort()); it.enabled = v > 0 } } catch (_: Exception) {} }
    fun notifyUI() {
        sendBroadcast(Intent(UPDATE).setPackage(packageName))
        val t = current() ?: return
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val b = Notification.Builder(this, "playback").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(t.title).setContentText(t.artist).setContentIntent(open).setOngoing(playing)
        for (a in arrayOf("prev", "toggle", "next")) {
            val pi = PendingIntent.getService(this, a.hashCode(), Intent(this, PlaybackService::class.java).setAction(a), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            b.addAction(0, if (a == "toggle") { if (playing) "Pause" else "Play" } else a, pi)
        }
        startForeground(1, b.build())
    }
    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        when (i?.action) { "next" -> next(); "prev" -> prev(); "toggle" -> toggle() }
        return START_NOT_STICKY
    }
    override fun onDestroy() { release(); instance = null; super.onDestroy() }
}
