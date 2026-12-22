package com.xyphora.player
import android.app.*
import android.content.*
import android.os.*
import android.graphics.Typeface
import android.graphics.drawable.*
import android.view.*
import android.widget.*
import android.text.*
import java.util.*

class MainActivity : Activity() {
    val bg = 0xff101111.toInt()
    val panel = 0xff191a1a.toInt()
    val accent = 0xffb6c4be.toInt()
    val white = 0xfff5f5f5.toInt()
    val muted = 0xff929494.toInt()
    var tracks = arrayListOf<Track>()
    var page = "Library"
    var playlist: String? = null
    var previousPage = "Library"
    var filter = ""
    var libTab = "Tracks"
    var group: String? = null
    lateinit var root: LinearLayout
    lateinit var body: LinearLayout
    var mini: LinearLayout? = null
    var rows: LinearLayout? = null
    var svc: PlaybackService? = null
    var seek: SeekBar? = null
    var clock: TextView? = null
    val h = Handler(Looper.getMainLooper())
    val conn = object : ServiceConnection {
        override fun onServiceConnected(n: ComponentName, b: IBinder) { svc = (b as PlaybackService.Local).get(); render() }
        override fun onServiceDisconnected(n: ComponentName) { svc = null }
    }
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            if (page == "Now playing") render() else { updateMini(); if (!(page == "Playlists" && playlist == null)) rows?.let { populate(it, filtered()) } }
        }
    }
    val tick = object : Runnable { override fun run() { if (page == "Now playing") updatePlayer(); h.postDelayed(this, 500) } }
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        root = column(); root.setBackgroundColor(bg); setContentView(root)
        bindService(Intent(this, PlaybackService::class.java), conn, BIND_AUTO_CREATE)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, IntentFilter(PlaybackService.UPDATE), RECEIVER_NOT_EXPORTED)
        else registerReceiver(receiver, IntentFilter(PlaybackService.UPDATE))
        val perm = if (Build.VERSION.SDK_INT >= 33) android.Manifest.permission.READ_MEDIA_AUDIO else android.Manifest.permission.READ_EXTERNAL_STORAGE
        if (checkSelfPermission(perm) != android.content.pm.PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(perm), 1)
        else { refresh(); askNotifications() }
        h.post(tick)
    }
    override fun onRequestPermissionsResult(r: Int, p: Array<String>, g: IntArray) {
        super.onRequestPermissionsResult(r, p, g)
        if (r == 1) { refresh(); askNotifications() }
    }
    fun askNotifications() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 2)
    }
    fun refresh() { tracks = Library.scan(this); render() }
    override fun onDestroy() { h.removeCallbacks(tick); unregisterReceiver(receiver); unbindService(conn); super.onDestroy() }
    override fun onBackPressed() {
        if (page == "Library" && group != null) { group = null; render() }
        else if (page == "Now playing") { page = previousPage; render() }
        else if (playlist != null) { playlist = null; render() } else super.onBackPressed()
    }
    fun dp(n: Int) = (resources.displayMetrics.density * n + .5f).toInt()
    fun shape(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat(); setStroke(dp(1), 0x30ffffff) }
    fun label(s: String, size: Int, color: Int) = TextView(this).apply { text = s; textSize = size.toFloat(); setTextColor(color); gravity = 19 }
    fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    fun row() = LinearLayout(this).apply { gravity = 16 }
    fun pad(v: View, p: Int) { v.setPadding(dp(p), dp(p), dp(p), dp(p)) }
    fun add(l: LinearLayout, v: View, w: Int, ht: Int) { l.addView(v, if (w < 0) w else dp(w), if (ht < 0) ht else dp(ht)) }
    fun weight(l: LinearLayout, v: View) { l.addView(v, LinearLayout.LayoutParams(0, -2, 1f)) }
    fun button(l: LinearLayout, s: String, action: () -> Unit) {
        val t = label(s, 20, white); t.gravity = 17; t.background = shape(panel, 18); t.contentDescription = s
        add(l, t, 48, 46); t.setOnClickListener { action() }
    }
    fun roundButton(l: LinearLayout, s: String, desc: String, size: Int, color: Int, action: () -> Unit) {
        val t = label(s, 24, if (color == accent) bg else white); t.gravity = 17; t.background = shape(color, size/2); t.contentDescription = desc
        add(l, t, size, size); t.setOnClickListener { action() }
    }
    fun navItem(nav: LinearLayout, name: String, symbol: String) {
        val tab = column(); tab.gravity = 17
        val active = page == name
        if (active) tab.background = shape(panel, 18)
        val icon = label(symbol, 21, if (active) accent else muted); icon.gravity = 17; tab.addView(icon)
        val title = label(name, 12, if (active) accent else muted); title.gravity = 17; tab.addView(title); weight(nav, tab)
        tab.setOnClickListener { page = name; playlist = null; group = null; filter = ""; render() }
    }
    fun render() {
        root.removeAllViews(); root.setBackgroundColor(bg); mini = null; seek = null; rows = null
        val header = row(); pad(header, 12); if (page != "Now playing") add(root, header, -1, 64)
        val brand = label(if (page == "Library") "☰    Библиотека" else "Xyphora · $page", 24, white); brand.typeface = Typeface.DEFAULT_BOLD; weight(header, brand)
        if (page == "Library") {
            val search = label("⌕", 28, white); search.gravity = 17; add(header, search, 44, 44)
            search.setOnClickListener {
                val e = EditText(this); e.hint = "Поиск треков"; e.setText(filter)
                AlertDialog.Builder(this).setTitle("Поиск").setView(e).setPositiveButton("Найти") { _, _ ->
                    filter = e.text.toString(); libTab = "Tracks"; group = null; render()
                }.setNegativeButton("Отмена", null).show()
            }
        }
        val settings = label("⋮", 26, white); add(header, settings, 42, 48); settings.setOnClickListener { settings() }
        if (page == "Library") {
            val tabs = row(); add(root, tabs, -1, 48)
            for ((key, title) in listOf("Listen" to "ПРОСЛУШАТЬ", "Tracks" to "ТРЕКИ", "Artists" to "ИСПОЛНИТЕЛИ", "Folders" to "ПАПКИ")) {
                val cell = column(); cell.gravity = 17; weight(tabs, cell)
                val t = label(title, 11, if (libTab == key) white else muted); t.gravity = 17; cell.addView(t)
                val line = View(this); line.setBackgroundColor(if (libTab == key) white else bg); add(cell, line, -1, 2)
                cell.setOnClickListener { libTab = key; group = null; filter = ""; render() }
            }
        }
        body = column(); root.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))
        if (page == "Now playing") { playerView(); return }
        val scroll = ScrollView(this); body.addView(scroll)
        val content = column(); pad(content, 16); scroll.addView(content)
        if (page == "Library" && libTab == "Listen") {
            val stats = column(); stats.background = shape(panel, 2); pad(stats, 16); add(content, stats, -1, -2)
            fun stat(a: String, b: String, c: String, d: String) {
                val line = row(); add(stats, line, -1, 82)
                for ((num, name) in listOf(a to b, c to d)) {
                    val cell = column(); weight(line, cell)
                    val n = label(num, 30, white); n.typeface = Typeface.DEFAULT_BOLD; cell.addView(n)
                    cell.addView(label(name, 12, muted))
                }
            }
            stat(tracks.size.toString(), "ТРЕКИ", tracks.map { it.artist }.distinct().size.toString(), "ИСПОЛНИТЕЛИ")
            stat(tracks.map { it.album }.distinct().size.toString(), "АЛЬБОМЫ", tracks.count { getSharedPreferences("history", 0).getInt(it.id.toString(), 0) == 0 }.toString(), "НЕ ПРОСЛУШАННЫЕ")
            val count = tracks.sumOf { getSharedPreferences("history", 0).getInt(it.id.toString(), 0) }
            add(stats, label("$count  •  ПРОСЛУШАНО ЗА ВСЁ ВРЕМЯ", 16, muted), -1, 48)
            val play = label("▶   ВОСПРОИЗВЕСТИ", 16, white); add(content, play, -1, 56); play.setOnClickListener { if (tracks.isNotEmpty()) play(tracks, 0) }
        } else if (page == "Library" && (libTab == "Artists" || libTab == "Folders") && group == null) {
            val groups = tracks.map { if (libTab == "Artists") it.artist else it.uri.toString().substringBeforeLast("/") }.distinct().sorted()
            for (g in groups) { val v = label(g, 18, white); add(content, v, -1, 58); v.setOnClickListener { group = g; render() } }
        } else if (page == "Playlists" && playlist == null) {
            add(content, label("Playlists", 28, white), -1, 52)
            val create = label("+ Create playlist", 18, accent); add(content, create, -1, 52); create.setOnClickListener { createPlaylist() }
            for (name in names()) {
                val t = label(name, 18, white); add(content, t, -1, 56)
                t.setOnClickListener { playlist = name; render() }; t.setOnLongClickListener { managePlaylist(name); true }
            }
        } else {
            add(content, label(playlist ?: page, 28, white), -1, 52)
            if (page == "Library") {
                val search = EditText(this); search.setSingleLine(true); search.hint = "Search music"; search.setTextColor(white); search.setHintTextColor(muted); search.background = shape(panel, 20); pad(search, 12); search.setText(filter); add(content, search, -1, 48)
                search.addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                    override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) { filter = s.toString(); rows?.let { populate(it, filtered()) } }
                    override fun afterTextChanged(e: Editable?) {}
                })
            }
            val actions = row(); add(content, actions, -1, 52)
            val play = label("▶  Play all", 17, accent); weight(actions, play); play.setOnClickListener { val q = filtered(); if (q.isNotEmpty()) play(q, 0) }
            val shuffle = label("Shuffle", 16, white); add(actions, shuffle, 85, 44)
            shuffle.setOnClickListener { val q = filtered(); val s = svc; if (s != null && q.isNotEmpty()) { s.shuffle = true; s.saveSettings(); play(q, q.indices.random()) } }
            val r = column(); rows = r; add(content, r, -1, -2); populate(r, filtered())
        }
        val m = row(); mini = m; m.background = shape(panel, 18); pad(m, 8); add(root, m, -1, 62); updateMini()
        val nav = row(); pad(nav, 6); add(root, nav, -1, 62)
        navItem(nav, "Library", "♫"); navItem(nav, "Favorites", "♥"); navItem(nav, "Playlists", "☰")
    }
    fun filtered(): ArrayList<Track> = ArrayList(tracks.filter { t ->
        (page != "Favorites" || Library.favorite(this, t.id)) &&
        (playlist == null || members(playlist!!).contains(t.id.toString())) &&
        (page != "Library" || ((group == null || (if (libTab == "Artists") t.artist else t.uri.toString().substringBeforeLast("/")) == group) && (t.title + " " + t.artist).contains(filter, true)))
    })
    fun populate(l: LinearLayout, list: ArrayList<Track>) {
        l.removeAllViews()
        if (list.isEmpty()) {
            val empty = column(); empty.gravity = 17; empty.background = shape(panel, 20); pad(empty, 20); add(l, empty, -1, 150)
            val icon = label("♫", 32, accent); icon.gravity = 17; empty.addView(icon)
            val msg = label(if (filter.isNotEmpty() && page == "Library") "No matching tracks" else if (page == "Favorites") "No favorites yet" else if (playlist != null) "Playlist is empty" else "No music found", 16, white); msg.gravity = 17; empty.addView(msg)
            val hint = label(if (filter.isNotEmpty() && page == "Library") "Try another search" else if (page == "Favorites") "Tap the heart on a track" else "Add music to your device", 13, muted); hint.gravity = 17; empty.addView(hint)
            return
        }
        for ((idx, t) in list.withIndex()) {
            val item = row(); pad(item, 8); item.background = shape(panel, 16)
            l.addView(item, LinearLayout.LayoutParams(-1, dp(64)).apply { bottomMargin = dp(6) })
            add(item, artwork(t, 24, 12), 48, 48)
            val info = column(); info.setPadding(dp(10), 0, 0, 0); weight(item, info)
            val active = svc?.current()?.id == t.id
            val name = label(t.title, 16, if (active) accent else white); name.setSingleLine(true); if (active) name.typeface = Typeface.DEFAULT_BOLD; info.addView(name)
            val artist = label(t.artist, 13, muted); artist.setSingleLine(true); info.addView(artist)
            val fav = label(if (Library.favorite(this, t.id)) "♥" else "♡", 23, accent); fav.gravity = 17; add(item, fav, 40, 46)
            fav.setOnClickListener { Library.toggle(this, t.id); populate(l, filtered()) }
            val more = label("⋮", 22, white); more.gravity = 17; add(item, more, 30, 46); more.setOnClickListener { trackMenu(it, t) }
            item.setOnClickListener { play(list, idx) }
        }
    }
    fun play(q: ArrayList<Track>, i: Int) {
        val s = svc ?: return
        startService(Intent(this, PlaybackService::class.java)); s.start(q, i); previousPage = page; page = "Now playing"; render()
    }
    fun updateMini() {
        val m = mini ?: return; m.removeAllViews()
        val t = svc?.current()
        if (t != null) add(m, artwork(t, 20, 10), 42, 42)
        val info = column(); info.setPadding(dp(8), 0, 0, 0)
        val name = label(t?.title ?: "Nothing playing", 16, white); name.setSingleLine(true); info.addView(name)
        if (t != null) { val artist = label(t.artist, 12, muted); artist.setSingleLine(true); info.addView(artist) }
        weight(m, info); m.setOnClickListener { if (t != null) { previousPage = page; page = "Now playing"; render() } }
        button(m, if (svc?.playing == true) "Ⅱ" else "▶") { svc?.toggle() }; button(m, "▶|") { svc?.next() }
    }
    fun listen(bar: SeekBar, change: (Int) -> Unit) {
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(b: SeekBar, n: Int, user: Boolean) { if (user) change(n) }
            override fun onStartTrackingTouch(b: SeekBar) {}
            override fun onStopTrackingTouch(b: SeekBar) {}
        })
    }
    fun playerView() {
        val scroll = ScrollView(this); scroll.isFillViewport = true; body.addView(scroll)
        val p = column(); pad(p, 20); scroll.addView(p)
        val back = label("‹  Back", 18, accent); add(p, back, -1, 48); back.setOnClickListener { page = previousPage; render() }
        val t = svc?.current()
        p.addView(artwork(t, 92, 32), LinearLayout.LayoutParams(-1, dp(240)).apply { setMargins(0, dp(8), 0, dp(16)) })
        val title = label(t?.title ?: "Nothing playing", 24, white); title.typeface = Typeface.DEFAULT_BOLD; title.gravity = 17; add(p, title, -1, 48)
        val artist = label(t?.artist ?: "", 16, muted); artist.gravity = 17; add(p, artist, -1, 30)
        val bar = SeekBar(this); seek = bar; add(p, bar, -1, 42); listen(bar) { svc?.seek(it) }
        clock = label("", 13, muted); clock!!.gravity = 17; add(p, clock!!, -1, 24)
        val controls = row(); controls.gravity = 17; add(p, controls, -1, 64)
        button(controls, "⤨") { svc?.let { it.shuffle = !it.shuffle; it.saveSettings() }; render() }
        button(controls, "|◀") { svc?.prev(); render() }
        roundButton(controls, if (svc?.playing == true) "Ⅱ" else "▶", "Play / pause", 60, accent) { svc?.toggle(); render() }
        button(controls, "▶|") { svc?.next(); render() }
        button(controls, "↻") { svc?.let { it.repeat = !it.repeat; it.saveSettings() }; render() }
        val fav = label(if (t != null && Library.favorite(this, t.id)) "♥  Favorites" else "♡  Favorites", 17, accent); fav.gravity = 17; add(p, fav, -1, 44)
        fav.setOnClickListener { if (t != null) { Library.toggle(this, t.id); render() } }
        add(p, label("Bass boost", 16, white), -1, 32)
        val bass = SeekBar(this); bass.max = 1000; bass.progress = svc?.bass ?: 0; add(p, bass, -1, 40); listen(bass) { svc?.applyBass(it) }
        add(p, label("Equalizer", 16, white), -1, 32)
        val bands = row(); add(p, bands, -1, 88)
        for (i in 0..4) {
            val cell = column(); weight(bands, cell)
            val hz = label(arrayOf("60", "230", "910", "3.6k", "14k")[i], 12, muted); hz.gravity = 17; cell.addView(hz)
            val slider = SeekBar(this); slider.max = 3000; slider.progress = 1500 + (svc?.levels?.get(i) ?: 0); cell.addView(slider); listen(slider) { svc?.setBand(i, it - 1500) }
        }
        updatePlayer()
    }
    fun fmt(ms: Int): String { val s = (ms/1000).coerceAtLeast(0); return String.format(Locale.US, "%d:%02d", s/60, s%60) }
    fun updatePlayer() { val s = svc ?: return; val bar = seek ?: return; val d = s.duration().coerceAtLeast(0); val pos = s.position(); bar.max = d.coerceAtLeast(1); bar.progress = pos; clock?.text = fmt(pos) + " / " + fmt(d) }
    fun prefs() = getSharedPreferences("lists", 0)
    fun names(): MutableSet<String> = TreeSet(prefs().getStringSet("names", emptySet()) ?: emptySet())
    fun members(n: String): MutableSet<String> = HashSet(prefs().getStringSet("list:$n", emptySet()) ?: emptySet())
    fun toast(s: String) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show() }
    fun createPlaylist() {
        val e = EditText(this); e.hint = "Playlist name"
        AlertDialog.Builder(this).setTitle("New playlist").setView(e).setPositiveButton("Create") { _, _ ->
            val n = e.text.toString().trim()
            if (n.isNotEmpty()) { val s = names(); if (!s.add(n)) toast("Playlist already exists") else { prefs().edit().putStringSet("names", s).apply(); render() } }
        }.setNegativeButton("Cancel", null).show()
    }
    fun managePlaylist(name: String) {
        AlertDialog.Builder(this).setTitle(name).setItems(arrayOf("Rename", "Delete")) { _, w ->
            if (w == 0) {
                val e = EditText(this); e.setText(name); e.setSelection(name.length)
                AlertDialog.Builder(this).setTitle("Rename playlist").setView(e).setPositiveButton("Save") { _, _ ->
                    val n = e.text.toString().trim()
                    if (n.isNotEmpty() && n != name) {
                        val ns = names()
                        if (ns.contains(n)) toast("Playlist already exists") else {
                            val ts = members(name); ns.remove(name); ns.add(n)
                            prefs().edit().putStringSet("names", ns).remove("list:$name").putStringSet("list:$n", ts).apply(); render()
                        }
                    }
                }.setNegativeButton("Cancel", null).show()
            } else AlertDialog.Builder(this).setTitle("Delete playlist?").setMessage("Music files will not be deleted.").setPositiveButton("Delete") { _, _ ->
                val ns = names(); ns.remove(name); prefs().edit().putStringSet("names", ns).remove("list:$name").apply(); render()
            }.setNegativeButton("Cancel", null).show()
        }.show()
    }
    fun trackMenu(v: View, t: Track) {
        val m = PopupMenu(this, v); m.menu.add("Track details"); m.menu.add("Add to playlist"); if (playlist != null) m.menu.add("Remove from playlist")
        m.setOnMenuItemClickListener { item ->
            when (item.title.toString()) {
                "Track details" -> AlertDialog.Builder(this).setTitle("Track details").setMessage(t.title + "\n" + t.artist + "\n" + t.album).setPositiveButton("OK", null).show()
                "Remove from playlist" -> { val n = playlist!!; val s = members(n); s.remove(t.id.toString()); prefs().edit().putStringSet("list:$n", s).apply(); render() }
                else -> {
                    val ns = names().toTypedArray()
                    if (ns.isEmpty()) createPlaylist() else AlertDialog.Builder(this).setTitle("Add to playlist").setItems(ns) { _, w ->
                        val n = ns[w]; val s = members(n); s.add(t.id.toString()); prefs().edit().putStringSet("list:$n", s).apply()
                    }.show()
                }
            }; true
        }; m.show()
    }
    fun artwork(t: Track?, size: Int, radius: Int): View {
        val v = label("♫", size, accent); v.gravity = 17; v.background = shape(panel, radius); v.clipToOutline = true
        if (t != null && Build.VERSION.SDK_INT >= 29) try {
            val bmp = contentResolver.loadThumbnail(t.uri, android.util.Size(256, 256), null)
            v.text = ""; v.background = BitmapDrawable(resources, bmp)
        } catch (_: Exception) {}
        return v
    }
    fun settings() {
        AlertDialog.Builder(this).setTitle("Settings").setItems(arrayOf("Refresh music library", "Playback settings", "About Xyphora")) { _, w ->
            when (w) {
                0 -> { refresh(); toast("Library refreshed") }
                1 -> playbackSettings()
                else -> AlertDialog.Builder(this).setTitle("Xyphora").setMessage("Local music player · v0.1").setPositiveButton("OK", null).show()
            }
        }.setNegativeButton("Close", null).show()
    }
    fun playbackSettings() {
        val s = svc ?: return
        val values = booleanArrayOf(s.shuffle, s.repeat)
        AlertDialog.Builder(this).setTitle("Playback settings").setMultiChoiceItems(arrayOf("Shuffle", "Repeat"), values) { _, w, checked ->
            values[w] = checked; if (w == 0) s.shuffle = checked else s.repeat = checked; s.saveSettings()
        }.setPositiveButton("Done") { _, _ -> render() }.show()
    }
}
