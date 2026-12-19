package com.wristify.wear

import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.wristify.wear.spotify.SpotifyConnectClient
import kotlinx.coroutines.launch

class SpotifyLoginActivity : ComponentActivity() {
    companion object {
        const val EXTRA_CLIENT_ID = "spotify_client_id"
        const val EXTRA_ERROR = "spotify_login_error"
    }

    private lateinit var status: TextView
    private var handlingCallback = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val clientId = intent.getStringExtra(EXTRA_CLIENT_ID).orEmpty()
        if (clientId.isBlank()) {
            finishWithError("Spotify Client ID is missing")
            return
        }

        val spotifyClient = SpotifyConnectClient(this)
        val authorizeUri = spotifyClient.createAuthorizationUri(clientId)
        status = TextView(this).apply {
            text = "Sign in to Spotify"
            gravity = Gravity.CENTER
            setPadding(12, 8, 12, 8)
        }
        val webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest
                ): Boolean = handleNavigation(request.url.toString())

                @Suppress("DEPRECATION")
                override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean =
                    handleNavigation(url)
            }
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(status, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ))
            addView(webView, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ))
        }
        setContentView(layout)
        webView.loadUrl(authorizeUri.toString())

        webView.setDownloadListener { _, _, _, _, _ ->
            status.text = "Spotify sign-in cannot download files here"
        }
    }

    private fun handleNavigation(url: String): Boolean {
        val uri = android.net.Uri.parse(url)
        if (uri.scheme != "wristify" || uri.host != "callback") {
            return uri.scheme != "https" && uri.scheme != "http"
        }
        if (handlingCallback) return true

        handlingCallback = true
        val error = uri.getQueryParameter("error")
        if (!error.isNullOrBlank()) {
            finishWithError("Spotify sign-in failed: $error")
            return true
        }
        val code = uri.getQueryParameter("code")
        val state = uri.getQueryParameter("state").orEmpty()
        if (code.isNullOrBlank()) {
            finishWithError("Spotify returned no authorization code")
            return true
        }

        status.text = "Finishing sign-in..."
        lifecycleScope.launch {
            val connected = SpotifyConnectClient(this@SpotifyLoginActivity)
                .handleAuthCode(code, state)
            if (connected) {
                setResult(RESULT_OK)
                finish()
            } else {
                finishWithError("Spotify sign-in failed; check the redirect URI in your Spotify app settings")
            }
        }
        return true
    }

    private fun finishWithError(message: String) {
        setResult(RESULT_CANCELED, intent.putExtra(EXTRA_ERROR, message))
        finish()
    }
}
