package com.wristify.wear.player

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.wristify.wear.model.LocalTrack

class LocalAudioController(private val context: Context) {

    private val exoPlayer: ExoPlayer = ExoPlayer.Builder(context).build()

    var onStateChanged: ((isPlaying: Boolean, positionMs: Long, durationMs: Long) -> Unit)? = null

    init {
        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                emitState()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                emitState()
            }
        })
    }

    fun scanWatchAudio(): List<LocalTrack> {
        val list = mutableListOf<LocalTrack>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DURATION
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        try {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol) ?: "Unknown Track"
                    val artist = cursor.getString(artistCol) ?: "Watch Storage"
                    val duration = cursor.getLong(durCol).coerceAtLeast(1000L)
                    val uri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    list.add(LocalTrack(id, title, artist, duration, uri))
                }
            }
        } catch (_: SecurityException) {
            // Permission not granted yet
        }
        return list
    }

    fun playTrack(track: LocalTrack) {
        exoPlayer.setMediaItem(MediaItem.fromUri(track.contentUri))
        exoPlayer.prepare()
        exoPlayer.play()
        emitState()
    }

    fun togglePlayPause(): Boolean {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            exoPlayer.play()
        }
        emitState()
        return exoPlayer.isPlaying
    }

    fun pause() {
        exoPlayer.pause()
        emitState()
    }

    fun setVolume(fraction: Float) {
        exoPlayer.volume = fraction.coerceIn(0f, 1f)
    }

    fun currentPositionMs(): Long = exoPlayer.currentPosition.coerceAtLeast(0L)
    fun currentDurationMs(): Long = exoPlayer.duration.coerceAtLeast(1L)
    fun isPlaying(): Boolean = exoPlayer.isPlaying

    private fun emitState() {
        onStateChanged?.invoke(
            exoPlayer.isPlaying,
            exoPlayer.currentPosition.coerceAtLeast(0L),
            exoPlayer.duration.coerceAtLeast(1L)
        )
    }

    fun release() {
        exoPlayer.release()
    }
}
