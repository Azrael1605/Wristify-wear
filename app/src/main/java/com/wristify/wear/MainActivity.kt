package com.wristify.wear

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.wristify.wear.model.LocalTrack
import com.wristify.wear.player.LocalAudioController
import com.wristify.wear.spotify.SpotifyConnectClient
import com.wristify.wear.ui.WristifyTheme
import com.wristify.wear.ui.WristifyWatchApp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var localController: LocalAudioController
    private lateinit var spotifyClient: SpotifyConnectClient

    private var localTracksState = mutableStateOf<List<LocalTrack>>(emptyList())
    private var spotifyStatusState = mutableStateOf("Ready")

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            localTracksState.value = localController.scanWatchAudio()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        localController = LocalAudioController(this)
        spotifyClient = SpotifyConnectClient(this)

        // Optional: set your Spotify Client ID once here before building the APK:
        // spotifyClient.clientId = "YOUR_SPOTIFY_CLIENT_ID"

        handleOAuthIntent(intent)
        refreshLocalAudioWithPermission()

        setContent {
            WristifyTheme {
                WristifyWatchApp(
                    localController = localController,
                    spotifyClient = spotifyClient,
                    localTracks = localTracksState.value,
                    onRefreshLocalTracks = { refreshLocalAudioWithPermission() },
                    spotifyStatus = spotifyStatusState.value
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleOAuthIntent(intent)
    }

    private fun handleOAuthIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "wristify" && data.host == "callback") {
            val code = data.getQueryParameter("code") ?: return
            spotifyStatusState.value = "Signing in..."
            lifecycleScope.launch {
                val ok = spotifyClient.handleAuthCode(code)
                spotifyStatusState.value = if (ok) "Connected" else "Auth failed"
            }
        }
    }

    private fun refreshLocalAudioWithPermission() {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED) {
            localTracksState.value = localController.scanWatchAudio()
        } else {
            permissionLauncher.launch(perm)
        }
    }

    override fun onDestroy() {
        localController.release()
        super.onDestroy()
    }
}
