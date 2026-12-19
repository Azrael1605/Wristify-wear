package com.wristify.wear.model

import android.net.Uri

data class LocalTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val contentUri: Uri
)

data class SpotifyPlaylist(
    val id: String,
    val name: String,
    val trackCount: Int,
    val uri: String
)

enum class WatchScreen {
    NOW_PLAYING,
    LOCAL_AUDIO,
    SPOTIFY_CONNECT,
    VOLUME
}

enum class AudioSource {
    LOCAL_WATCH,
    SPOTIFY_CONNECT
}
