package com.wristify.phone

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.Wearable
import org.json.JSONObject

class PhoneAuthActivity : ComponentActivity() {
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

    private fun showMessage(message: String) {
        setContentView(
            TextView(this).apply {
                text = message
                textSize = 18f
                gravity = Gravity.CENTER
                setPadding(32, 32, 32, 32)
            }
        )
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

        Wearable.getCapabilityClient(this)
            .getCapability(WATCH_CAPABILITY, CapabilityClient.FILTER_REACHABLE)
            .addOnSuccessListener { capability ->
                val watch = capability.nodes.firstOrNull { it.isNearby }
                    ?: capability.nodes.firstOrNull()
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
        const val WATCH_CAPABILITY = "wristify_watch_auth"
        const val AUTH_PATH = "/wristify/spotify/auth"
    }
}
