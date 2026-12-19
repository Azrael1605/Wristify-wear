package com.wristify.phone

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService

class SpotifyLoginListenerService : WearableListenerService() {
    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (messageEvent.path != LOGIN_PATH) return
        if (CompanionState.activityVisible) return

        val uri = Uri.parse(String(messageEvent.data, Charsets.UTF_8))
        if (uri.scheme != "https" || uri.host != "accounts.spotify.com" ||
            uri.path != "/authorize" ||
            uri.getQueryParameter("response_type") != "code" ||
            uri.getQueryParameter("redirect_uri") != "wristify://callback" ||
            uri.getQueryParameter("code_challenge_method") != "S256" ||
            uri.getQueryParameter("code_challenge").isNullOrBlank()
        ) return

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Spotify sign-in",
                    NotificationManager.IMPORTANCE_HIGH
                )
            )
        }

        val openLogin = PendingIntent.getActivity(
            this,
            0,
            Intent(Intent.ACTION_VIEW, uri),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Continue Spotify sign-in")
            .setContentText("Tap to open Spotify in your browser")
            .setContentIntent(openLogin)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    private companion object {
        const val LOGIN_PATH = "/wristify/spotify/login"
        const val CHANNEL_ID = "spotify_sign_in"
        const val NOTIFICATION_ID = 1
    }
}
