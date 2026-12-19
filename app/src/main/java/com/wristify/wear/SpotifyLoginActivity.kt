package com.wristify.wear

import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.graphics.Color
import android.webkit.ConsoleMessage
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebChromeClient
import android.webkit.WebViewClient
import android.webkit.WebResourceError
import android.webkit.WebResourceResponse
import android.webkit.SslErrorHandler
import android.net.http.SslError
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
        if (WebView.getCurrentWebViewPackage() == null) {
            finishWithError("This watch has no WebView provider installed")
            return
        }

        val spotifyClient = SpotifyConnectClient(this)
        val authorizeUri = spotifyClient.createAuthorizationUri(clientId)
        status = TextView(this).apply {
            text = "Loading Spotify sign-in..."
            gravity = Gravity.CENTER
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.WHITE)
            setPadding(12, 8, 12, 8)
        }
        val webView = WebView(this).apply {
            setBackgroundColor(Color.WHITE)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView, newProgress: Int) {
                    if (!handlingCallback && newProgress < 100) {
                        status.text = "Loading Spotify sign-in... $newProgress%"
                    }
                }

                override fun onConsoleMessage(consoleMessage: ConsoleMessage): Boolean {
                    if (consoleMessage.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                        status.text = "Spotify page error: ${consoleMessage.message()}"
                    }
                    return true
                }
            }
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) {
                    if (!handlingCallback) {
                        status.text = view.title?.takeIf { it.isNotBlank() } ?: "Spotify sign-in page loaded"
                    }
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest
                ): Boolean = handleNavigation(request.url.toString())

                @Suppress("DEPRECATION")
                override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean =
                    handleNavigation(url)

                override fun onReceivedError(
                    view: WebView,
                    request: WebResourceRequest,
                    error: WebResourceError
                ) {
                    if (request.isForMainFrame) {
                        status.text = "Page load failed (${error.errorCode}): ${error.description}"
                    }
                }

                override fun onReceivedHttpError(
                    view: WebView,
                    request: WebResourceRequest,
                    response: WebResourceResponse
                ) {
                    if (request.isForMainFrame && response.statusCode >= 400) {
                        status.text = "Spotify returned HTTP ${response.statusCode}"
                    }
                }

                override fun onReceivedSslError(
                    view: WebView,
                    handler: SslErrorHandler,
                    error: SslError
                ) {
                    handler.cancel()
                    status.text = "Secure connection failed: ${error.primaryError}"
                }
            }
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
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
