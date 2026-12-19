package com.wristify.wear

import android.content.Intent
import android.net.Uri
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import org.json.JSONObject

class SpotifyAuthListenerService : WearableListenerService() {
    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (messageEvent.path != AUTH_PATH) return

        val auth = JSONObject(String(messageEvent.data, Charsets.UTF_8))
        val callback = Uri.Builder()
            .scheme("wristify")
            .authority("callback")
            .apply {
                auth.optString("code").takeIf { it.isNotBlank() }?.let {
                    appendQueryParameter("code", it)
                }
                auth.optString("state").takeIf { it.isNotBlank() }?.let {
                    appendQueryParameter("state", it)
                }
                auth.optString("error").takeIf { it.isNotBlank() }?.let {
                    appendQueryParameter("error", it)
                }
            }
            .build()

        startActivity(
            Intent(this, MainActivity::class.java)
                .setData(callback)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        )
    }

    private companion object {
        const val AUTH_PATH = "/wristify/spotify/auth"
    }
}
