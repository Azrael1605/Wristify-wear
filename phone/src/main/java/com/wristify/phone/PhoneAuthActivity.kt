package com.wristify.phone

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.Wearable
import org.json.JSONObject

class PhoneAuthActivity : ComponentActivity(), MessageClient.OnMessageReceivedListener {
    private lateinit var statusText: TextView

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showMessage("Wristify Companion is ready. Allow notifications, then start Spotify sign-in from your watch.")
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        handleCallback(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleCallback(intent)
    }

    override fun onStart() {
        super.onStart()
        CompanionState.activityVisible = true
        Wearable.getMessageClient(this).addListener(this)
    }

    override fun onStop() {
        CompanionState.activityVisible = false
        Wearable.getMessageClient(this).removeListener(this)
        super.onStop()
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (messageEvent.path != LOGIN_PATH) return

        val uri = Uri.parse(String(messageEvent.data, Charsets.UTF_8))
        if (uri.scheme != "https" || uri.host != "accounts.spotify.com" ||
            uri.path != "/authorize" ||
            uri.getQueryParameter("response_type") != "code" ||
            uri.getQueryParameter("redirect_uri") != "wristify://callback" ||
            uri.getQueryParameter("code_challenge_method") != "S256" ||
            uri.getQueryParameter("code_challenge").isNullOrBlank()
        ) return

        statusText.text = "Opening Spotify sign-in..."
        startActivity(Intent(Intent.ACTION_VIEW, uri))
    }

    private fun showMessage(message: String) {
        statusText = TextView(this).apply {
            text = message
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
        }
        setContentView(statusText)
    }

    private fun handleCallback(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme != "wristify" || uri.host != "callback") return

        val code = uri.getQueryParameter("code").orEmpty()
        val state = uri.getQueryParameter("state").orEmpty()
        val error = uri.getQueryParameter("error").orEmpty()
        if (code.isBlank() && error.isBlank()) {
            Toast.makeText(this, "Spotify returned no authorization code.", Toast.LENGTH_LONG).show()
            return
        }

        val payload = JSONObject()
            .put("code", code)
            .put("state", state)
            .put("error", error)
            .toString()
            .toByteArray(Charsets.UTF_8)

        Wearable.getNodeClient(this)
            .connectedNodes
            .addOnSuccessListener { nodes ->
                val watch = nodes.firstOrNull { it.isNearby }
                    ?: nodes.firstOrNull()
                if (watch == null) {
                    Toast.makeText(this, "Wristify watch app isn't connected.", Toast.LENGTH_LONG).show()
                    return@addOnSuccessListener
                }

                Wearable.getMessageClient(this)
                    .sendMessage(watch.id, AUTH_PATH, payload)
                    .addOnSuccessListener {
                        Toast.makeText(this, "Return to Wristify on your watch.", Toast.LENGTH_LONG).show()
                        finish()
                    }
                    .addOnFailureListener {
                        Toast.makeText(this, "Couldn't send sign-in back to the watch.", Toast.LENGTH_LONG).show()
                    }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Couldn't find the Wristify watch app.", Toast.LENGTH_LONG).show()
            }
    }

    private companion object {
        const val LOGIN_PATH = "/wristify/spotify/login"
        const val AUTH_PATH = "/wristify/spotify/auth"
    }
}
