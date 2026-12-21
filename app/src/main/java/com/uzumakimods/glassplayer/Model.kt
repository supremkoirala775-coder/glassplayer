package com.uzumakimods.glassplayer

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Collections

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val uri: Uri
)

data class Accent(val name: String, val color: Color)

val Accents = listOf(
    Accent("OnePlus Red", Color(0xFFEB0028)),
    Accent("Violet", Color(0xFF8B7CFF)),
    Accent("Sky", Color(0xFF4FC3F7)),
    Accent("Rose", Color(0xFFFF6B9A)),
    Accent("Mint", Color(0xFF5EEAD4)),
    Accent("Amber", Color(0xFFFFB74D))
)

fun fmt(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

object Library {
    fun scan(ctx: Context, minSeconds: Int): List<Song> {
        val out = ArrayList<Song>()
        val base = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val proj = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION
        )
        val sel = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= ?"
        val args = arrayOf((minSeconds * 1000L).toString())
        val order = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
        ctx.contentResolver.query(base, proj, sel, args, order)?.use { c ->
            val iId = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val iTitle = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val iArtist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val iAlbum = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val iAlbumId = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val iDur = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            while (c.moveToNext()) {
                val id = c.getLong(iId)
                out.add(
                    Song(
                        id = id,
                        title = clean(c.getString(iTitle), "Unknown"),
                        artist = clean(c.getString(iArtist), "Unknown artist"),
                        album = clean(c.getString(iAlbum), "Unknown album"),
                        albumId = c.getLong(iAlbumId),
                        durationMs = c.getLong(iDur),
                        uri = ContentUris.withAppendedId(base, id)
                    )
                )
            }
        }
        return out
    }

    private fun clean(s: String?, fallback: String) =
        if (s.isNullOrBlank() || s == "<unknown>") fallback else s
}

object Art {
    private val cache = LruCache<Long, ImageBitmap>(80)
    private val missing: MutableSet<Long> = Collections.synchronizedSet(HashSet())

    suspend fun load(ctx: Context, s: Song): ImageBitmap? {
        val key = if (s.albumId > 0) s.albumId else -s.id
        cache.get(key)?.let { return it }
        if (key in missing) return null
        return withContext(Dispatchers.IO) {
            try {
                val b = ctx.contentResolver.loadThumbnail(s.uri, Size(512, 512), null).asImageBitmap()
                cache.put(key, b)
                b
            } catch (e: Exception) {
                missing.add(key)
                null
            }
        }
    }
}
