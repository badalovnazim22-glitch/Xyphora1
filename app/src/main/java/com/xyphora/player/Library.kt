package com.xyphora.player
import android.content.*
import android.provider.MediaStore
object Library {
    fun scan(c: Context): ArrayList<Track> {
        val list = arrayListOf<Track>()
        val base = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        try {
            c.contentResolver.query(base, arrayOf("_id", "title", "artist", "album", "_data"), "is_music != 0", null, "title COLLATE NOCASE ASC")?.use { cur ->
                while (cur.moveToNext()) {
                    val id = cur.getLong(0)
                    list.add(Track(id, cur.getString(1).orEmpty(), cur.getString(2).orEmpty(), cur.getString(3).orEmpty(), ContentUris.withAppendedId(base, id), cur.getString(4).orEmpty().substringBeforeLast("/", "Music"))))
                }
            }
        } catch (_: SecurityException) {}
        return list
    }
    fun favorite(c: Context, id: Long) = c.getSharedPreferences("music", 0).getBoolean("fav$id", false)
    fun toggle(c: Context, id: Long) {
        c.getSharedPreferences("music", 0).edit().putBoolean("fav$id", !favorite(c, id)).apply()
    }
}
