package com.wristify.wear.ui

import android.app.AlertDialog
import android.text.InputType
import android.widget.EditText
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.*
import com.wristify.wear.model.*
import com.wristify.wear.player.LocalAudioController
import com.wristify.wear.spotify.SpotifyConnectClient
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun WristifyWatchApp(
    localController: LocalAudioController,
    spotifyClient: SpotifyConnectClient,
    localTracks: List<LocalTrack>,
    onRefreshLocalTracks: () -> Unit,
    spotifyStatus: String,
    onSpotifyStatusChange: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var screen by remember { mutableStateOf(WatchScreen.NOW_PLAYING) }
    var source by remember { mutableStateOf(AudioSource.LOCAL_WATCH) }
    var currentIndex by remember { mutableStateOf(0) }
    var isPlaying by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var volumePct by remember { mutableStateOf(70) }
    var playlists by remember { mutableStateOf<List<SpotifyPlaylist>>(emptyList()) }
    var activeSpotifyTitle by remember { mutableStateOf("Spotify Connect") }
    var spotifyClientId by remember { mutableStateOf(spotifyClient.clientId) }

    val currentLocal = localTracks.getOrNull(currentIndex)

    LaunchedEffect(isPlaying, source, currentIndex) {
        while (isPlaying && source == AudioSource.LOCAL_WATCH) {
            val pos = localController.currentPositionMs().toFloat()
            val dur = localController.currentDurationMs().toFloat().coerceAtLeast(1f)
            progress = (pos / dur).coerceIn(0f, 1f)
            delay(300)
        }
    }

    LaunchedEffect(spotifyClient.isConnected) {
        if (spotifyClient.isConnected) {
            playlists = spotifyClient.getPlaylists()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SpotifyDarkBg)
    ) {
        // Circular watch-edge progress ring
        CircularProgressIndicator(
            progress = progress,
            modifier = Modifier.fillMaxSize().padding(3.dp),
            startAngle = -90f,
            indicatorColor = SpotifyGreen,
            trackColor = Color.White.copy(alpha = 0.1f),
            strokeWidth = 4.dp
        )

        TimeText(modifier = Modifier.padding(top = 4.dp))

        when (screen) {
            WatchScreen.NOW_PLAYING -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = if (source == AudioSource.SPOTIFY_CONNECT) "SPOTIFY REMOTE" else "WATCH STORAGE",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = SpotifyGreen
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = when {
                            source == AudioSource.SPOTIFY_CONNECT -> activeSpotifyTitle
                            currentLocal != null -> currentLocal.title
                            else -> "No Local Audio"
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = when {
                            source == AudioSource.SPOTIFY_CONNECT -> spotifyStatus
                            currentLocal != null -> currentLocal.artist
                            else -> "Add MP3s or connect Spotify"
                        },
                        fontSize = 11.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (source == AudioSource.SPOTIFY_CONNECT) {
                                    scope.launch { spotifyClient.previous() }
                                } else if (localTracks.isNotEmpty()) {
                                    currentIndex = (currentIndex - 1 + localTracks.size) % localTracks.size
                                    localController.playTrack(localTracks[currentIndex])
                                    isPlaying = true
                                }
                            },
                            modifier = Modifier.size(36.dp),
                            colors = ButtonDefaults.secondaryButtonColors()
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(20.dp))
                        }

                        Button(
                            onClick = {
                                if (source == AudioSource.SPOTIFY_CONNECT) {
                                    scope.launch {
                                        if (isPlaying) spotifyClient.pause() else spotifyClient.resume()
                                        isPlaying = !isPlaying
                                    }
                                } else if (localTracks.isNotEmpty()) {
                                    if (!localController.isPlaying() && progress == 0f) {
                                        localController.playTrack(localTracks[currentIndex])
                                        isPlaying = true
                                    } else {
                                        isPlaying = localController.togglePlayPause()
                                    }
                                }
                            },
                            modifier = Modifier.size(48.dp),
                            colors = ButtonDefaults.primaryButtonColors()
                        ) {
                            Icon(
                                if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Play/Pause",
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        Button(
                            onClick = {
                                if (source == AudioSource.SPOTIFY_CONNECT) {
                                    scope.launch { spotifyClient.next() }
                                } else if (localTracks.isNotEmpty()) {
                                    currentIndex = (currentIndex + 1) % localTracks.size
                                    localController.playTrack(localTracks[currentIndex])
                                    isPlaying = true
                                }
                            },
                            modifier = Modifier.size(36.dp),
                            colors = ButtonDefaults.secondaryButtonColors()
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", modifier = Modifier.size(20.dp))
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    NavDots(current = screen, onSelect = { screen = it })
                }
            }

            WatchScreen.LOCAL_AUDIO -> {
                val listState = rememberScalingLazyListState()
                Column(modifier = Modifier.fillMaxSize()) {
                    ScalingLazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(top = 26.dp, bottom = 6.dp, start = 14.dp, end = 14.dp)
                    ) {
                        item {
                            Text("Watch Audio", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                        }
                        if (localTracks.isEmpty()) {
                            item {
                                Chip(
                                    onClick = onRefreshLocalTracks,
                                    label = { Text("Scan Watch Files", maxLines = 1) },
                                    secondaryLabel = { Text("Tap to load MP3/WAV", maxLines = 1) },
                                    colors = ChipDefaults.secondaryChipColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            items(localTracks.size) { idx ->
                                val trk = localTracks[idx]
                                Chip(
                                    onClick = {
                                        source = AudioSource.LOCAL_WATCH
                                        currentIndex = idx
                                        localController.playTrack(trk)
                                        isPlaying = true
                                        screen = WatchScreen.NOW_PLAYING
                                    },
                                    label = { Text(trk.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    secondaryLabel = { Text(trk.artist, maxLines = 1) },
                                    colors = if (idx == currentIndex && source == AudioSource.LOCAL_WATCH)
                                        ChipDefaults.primaryChipColors() else ChipDefaults.secondaryChipColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    Box(Modifier.fillMaxWidth().padding(bottom = 10.dp), contentAlignment = Alignment.Center) {
                        NavDots(current = screen, onSelect = { screen = it })
                    }
                }
            }

            WatchScreen.SPOTIFY_CONNECT -> {
                val listState = rememberScalingLazyListState()
                Column(modifier = Modifier.fillMaxSize()) {
                    ScalingLazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(top = 26.dp, bottom = 6.dp, start = 14.dp, end = 14.dp)
                    ) {
                        item {
                            Text("Spotify Connect", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SpotifyGreen)
                        }
                        if (!spotifyClient.isConnected) {
                            item {
                                Chip(
                                    onClick = {
                                        if (spotifyClientId.isNotBlank()) {
                                            spotifyClient.requestPhoneLogin(spotifyClientId, onSpotifyStatusChange)
                                        } else {
                                            val input = EditText(context).apply {
                                                hint = "Spotify Client ID"
                                                inputType = InputType.TYPE_CLASS_TEXT
                                                setSingleLine(true)
                                            }
                                            AlertDialog.Builder(context)
                                                .setTitle("Set Spotify Client ID")
                                                .setMessage("Get the Client ID from your Spotify Developer app.")
                                                .setView(input)
                                                .setNegativeButton("Cancel", null)
                                                .setPositiveButton("Save and sign in") { _, _ ->
                                                    val id = input.text.toString().trim()
                                                    if (id.isNotEmpty()) {
                                                        spotifyClient.clientId = id
                                                        spotifyClientId = id
                                                        spotifyClient.requestPhoneLogin(id, onSpotifyStatusChange)
                                                    }
                                                }
                                                .show()
                                        }
                                    },
                                    label = { Text(if (spotifyClientId.isBlank()) "Set Client ID" else "Sign in Spotify", maxLines = 1) },
                                    secondaryLabel = { Text("Uses wristify://callback", maxLines = 1) },
                                    colors = ChipDefaults.primaryChipColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            item {
                                Text(
                                    text = spotifyStatus,
                                    fontSize = 10.sp,
                                    color = TextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            items(playlists) { pl ->
                                Chip(
                                    onClick = {
                                        source = AudioSource.SPOTIFY_CONNECT
                                        activeSpotifyTitle = pl.name
                                        scope.launch {
                                            localController.pause()
                                            spotifyClient.playPlaylist(pl.uri)
                                            isPlaying = true
                                        }
                                        screen = WatchScreen.NOW_PLAYING
                                    },
                                    label = { Text(pl.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    secondaryLabel = { Text("${pl.trackCount} tracks", maxLines = 1) },
                                    colors = ChipDefaults.secondaryChipColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            item {
                                Chip(
                                    onClick = {
                                        spotifyClient.disconnect()
                                        playlists = emptyList()
                                        source = AudioSource.LOCAL_WATCH
                                    },
                                    label = { Text("Disconnect", maxLines = 1) },
                                    colors = ChipDefaults.secondaryChipColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    Box(Modifier.fillMaxWidth().padding(bottom = 10.dp), contentAlignment = Alignment.Center) {
                        NavDots(current = screen, onSelect = { screen = it })
                    }
                }
            }

            WatchScreen.VOLUME -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("Volume", fontSize = 12.sp, color = TextSecondary)
                    Text("$volumePct%", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Button(
                            onClick = {
                                volumePct = (volumePct - 10).coerceAtLeast(0)
                                localController.setVolume(volumePct / 100f)
                                if (source == AudioSource.SPOTIFY_CONNECT) {
                                    scope.launch { spotifyClient.setVolumePercent(volumePct) }
                                }
                            },
                            modifier = Modifier.size(40.dp),
                            colors = ButtonDefaults.secondaryButtonColors()
                        ) {
                            Icon(Icons.Rounded.VolumeDown, contentDescription = "Volume down")
                        }
                        Button(
                            onClick = {
                                volumePct = (volumePct + 10).coerceAtMost(100)
                                localController.setVolume(volumePct / 100f)
                                if (source == AudioSource.SPOTIFY_CONNECT) {
                                    scope.launch { spotifyClient.setVolumePercent(volumePct) }
                                }
                            },
                            modifier = Modifier.size(40.dp),
                            colors = ButtonDefaults.primaryButtonColors()
                        ) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = "Volume up")
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    NavDots(current = screen, onSelect = { screen = it })
                }
            }
        }
    }
}

@Composable
private fun NavDots(current: WatchScreen, onSelect: (WatchScreen) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        WatchScreen.values().forEach { s ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(22.dp)
                    .clickable { onSelect(s) }
            ) {
                Icon(
                    imageVector = when (s) {
                        WatchScreen.NOW_PLAYING -> Icons.Rounded.PlayCircle
                        WatchScreen.LOCAL_AUDIO -> Icons.Rounded.LibraryMusic
                        WatchScreen.SPOTIFY_CONNECT -> Icons.Rounded.Cast
                        WatchScreen.VOLUME -> Icons.Rounded.VolumeUp
                    },
                    contentDescription = s.name,
                    tint = if (s == current) SpotifyGreen else TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
