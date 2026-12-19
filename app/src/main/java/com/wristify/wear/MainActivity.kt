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

    private val spotifyLoginLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        spotifyStatusState.value = if (result.resultCode == RESULT_OK) {
            "Connected"
        } else {
            result.data?.getStringExtra(SpotifyLoginActivity.EXTRA_ERROR) ?: "Sign-in cancelled"
        }
    }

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

        spotifyClient.clientId = "bd71464afb394d96973a1150e46d3e9d"

        handleOAuthIntent(intent)
        refreshLocalAudioWithPermission()

        setContent {
            WristifyTheme {
                WristifyWatchApp(
                    localController = localController,
                    spotifyClient = spotifyClient,
                    localTracks = localTracksState.value,
                    onRefreshLocalTracks = { refreshLocalAudioWithPermission() },
                    spotifyStatus = spotifyStatusState.value,
                    onSpotifyLogin = { clientId ->
                        spotifyStatusState.value = "Opening Spotify sign-in..."
                        spotifyLoginLauncher.launch(
                            Intent(this, SpotifyLoginActivity::class.java)
                                .putExtra(SpotifyLoginActivity.EXTRA_CLIENT_ID, clientId)
                        )
                    }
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
            val error = data.getQueryParameter("error")
            if (!error.isNullOrBlank()) {
                spotifyStatusState.value = "Spotify sign-in cancelled or failed"
                return
            }
            val code = data.getQueryParameter("code") ?: return
            val state = data.getQueryParameter("state").orEmpty()
            spotifyStatusState.value = "Signing in..."
            lifecycleScope.launch {
                val ok = spotifyClient.handleAuthCode(code, state)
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
