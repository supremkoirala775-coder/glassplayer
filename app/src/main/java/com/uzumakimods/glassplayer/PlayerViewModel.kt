package com.uzumakimods.glassplayer

import android.app.Application
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PlayerViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("glass", Context.MODE_PRIVATE)

    // library
    var songs by mutableStateOf<List<Song>>(emptyList()); private set
    var scanning by mutableStateOf(false); private set
    private var byId: Map<Long, Song> = emptyMap()

    // appearance + scan settings
    var accentIndex by mutableIntStateOf(prefs.getInt("accent", 0)); private set
    var glass by mutableFloatStateOf(prefs.getFloat("glass", 0.12f)); private set
    var artBackdrop by mutableStateOf(prefs.getBoolean("art", true)); private set
    var minSeconds by mutableIntStateOf(prefs.getInt("minSec", 30)); private set

    // playback state
    var current by mutableStateOf<Song?>(null); private set
    var isPlaying by mutableStateOf(false); private set
    var position by mutableLongStateOf(0L); private set
    var duration by mutableLongStateOf(0L); private set
    var shuffle by mutableStateOf(false); private set
    var repeatMode by mutableIntStateOf(Player.REPEAT_MODE_OFF); private set
    var sleepLeftMin by mutableIntStateOf(0); private set

    private var controller: MediaController? = null
    private var sleepJob: Job? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) { sync() }
    }

    init {
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        future.addListener({
            try {
                controller = future.get()
                controller?.addListener(listener)
                sync()
            } catch (_: Exception) { }
        }, ContextCompat.getMainExecutor(app))

        viewModelScope.launch {
            while (true) {
                delay(500)
                if (isPlaying) position = controller?.currentPosition ?: 0L
            }
        }
    }

    private fun sync() {
        val c = controller ?: return
        isPlaying = c.isPlaying
        shuffle = c.shuffleModeEnabled
        repeatMode = c.repeatMode
        duration = c.duration.coerceAtLeast(0L)
        position = c.currentPosition.coerceAtLeast(0L)
        val id = c.currentMediaItem?.mediaId?.toLongOrNull()
        current = if (id == null) null else byId[id]
    }

    fun scan() {
        if (scanning) return
        scanning = true
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) {
                runCatching { Library.scan(getApplication(), minSeconds) }.getOrDefault(emptyList())
            }
            songs = list
            byId = list.associateBy { it.id }
            scanning = false
            sync()
        }
    }

    private fun Song.toItem(): MediaItem = MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(uri)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setArtworkUri(
                    ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId)
                )
                .build()
        )
        .build()

    fun play(list: List<Song>, index: Int) {
        val c = controller ?: return
        if (list.isEmpty()) return
        c.setMediaItems(list.map { it.toItem() }, index.coerceIn(0, list.lastIndex), 0L)
        c.prepare()
        c.play()
    }

    fun togglePlay() { controller?.let { if (it.isPlaying) it.pause() else it.play() } }
    fun next() { controller?.seekToNextMediaItem() }
    fun prev() {
        controller?.let { if (it.currentPosition > 3000) it.seekTo(0) else it.seekToPreviousMediaItem() }
    }
    fun seek(ms: Long) { controller?.seekTo(ms); position = ms }
    fun toggleShuffle() { controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }
    fun cycleRepeat() {
        controller?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun setSleep(min: Int) {
        sleepJob?.cancel()
        sleepLeftMin = min
        if (min <= 0) return
        sleepJob = viewModelScope.launch {
            while (sleepLeftMin > 0) {
                delay(60_000)
                sleepLeftMin--
            }
            controller?.pause()
        }
    }

    fun setAccent(i: Int) { accentIndex = i; prefs.edit().putInt("accent", i).apply() }
    fun updateGlass(v: Float) { glass = v; prefs.edit().putFloat("glass", v).apply() }
    fun setArt(v: Boolean) { artBackdrop = v; prefs.edit().putBoolean("art", v).apply() }
    fun setMinSeconds(s: Int) { minSeconds = s; prefs.edit().putInt("minSec", s).apply(); scan() }

    override fun onCleared() {
        controller?.release()
        super.onCleared()
    }
}
