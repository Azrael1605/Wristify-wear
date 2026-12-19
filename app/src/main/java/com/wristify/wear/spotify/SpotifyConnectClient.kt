package com.wristify.wear.spotify

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.wristify.wear.model.SpotifyPlaylist
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Spotify Web API Connect Client (OAuth 2.0 PKCE).
 * Controls playback on active Spotify Premium devices and browses playlists.
 */
class SpotifyConnectClient(private val context: Context) {

    companion object {
        const val REDIRECT_URI = "wristify://callback"
        private const val PREFS = "wristify_spotify_prefs"
        const val PHONE_CAPABILITY = "wristify_phone_auth"
        const val LOGIN_PATH = "/wristify/spotify/login"
        const val AUTH_PATH = "/wristify/spotify/auth"
        private const val SCOPES =
            "user-read-playback-state user-modify-playback-state playlist-read-private user-library-read"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }

    private val client = OkHttpClient()
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var clientId: String
        get() = prefs.getString("client_id", "") ?: ""
        set(value) = prefs.edit().putString("client_id", value.trim()).apply()

    var accessToken: String
        get() = prefs.getString("access_token", "") ?: ""
        private set(value) = prefs.edit().putString("access_token", value).apply()

    private var refreshToken: String
        get() = prefs.getString("refresh_token", "") ?: ""
        set(value) = prefs.edit().putString("refresh_token", value).apply()

    private var codeVerifier: String
        get() = prefs.getString("code_verifier", "") ?: ""
        set(value) = prefs.edit().putString("code_verifier", value).apply()

    private var authState: String
        get() = prefs.getString("auth_state", "") ?: ""
        set(value) = prefs.edit().putString("auth_state", value).apply()

    val isConnected: Boolean
        get() = accessToken.isNotBlank()

    fun requestPhoneLogin(newClientId: String, onStatus: (String) -> Unit) {
        clientId = newClientId
        val verifier = generateVerifier()
        codeVerifier = verifier
        val state = generateVerifier()
        authState = state
        val challenge = sha256Base64Url(verifier)

        val uri = Uri.parse("https://accounts.spotify.com/authorize").buildUpon()
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("client_id", clientId)
            .appendQueryParameter("scope", SCOPES)
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("state", state)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("code_challenge", challenge)
            .build()

        Wearable.getCapabilityClient(context)
            .getCapability(PHONE_CAPABILITY, com.google.android.gms.wearable.CapabilityClient.FILTER_REACHABLE)
            .addOnSuccessListener { capability ->
                val phone = capability.nodes.firstOrNull { it.isNearby }
                    ?: capability.nodes.firstOrNull()
                if (phone == null) {
                    onStatus("Install Wristify Companion on your connected phone")
                    return@addOnSuccessListener
                }
                Wearable.getMessageClient(context)
                    .sendMessage(phone.id, LOGIN_PATH, uri.toString().toByteArray(Charsets.UTF_8))
                    .addOnSuccessListener { onStatus("Continue Spotify sign-in on your phone") }
                    .addOnFailureListener { onStatus("Couldn't contact your phone; check its connection") }
            }
            .addOnFailureListener { onStatus("Couldn't find Wristify Companion on your phone") }
    }

    suspend fun handleAuthCode(code: String, returnedState: String): Boolean = withContext(Dispatchers.IO) {
        if (clientId.isBlank() || codeVerifier.isBlank() ||
            authState.isBlank() || returnedState != authState
        ) return@withContext false
        val body = FormBody.Builder()
            .add("client_id", clientId)
            .add("grant_type", "authorization_code")
            .add("code", code)
            .add("redirect_uri", REDIRECT_URI)
            .add("code_verifier", codeVerifier)
            .build()

        val req = Request.Builder()
            .url("https://accounts.spotify.com/api/token")
            .post(body)
            .build()

        val success = runCatching {
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use false
                val json = JSONObject(res.body?.string().orEmpty())
                accessToken = json.optString("access_token", "")
                val rt = json.optString("refresh_token", "")
                if (rt.isNotBlank()) refreshToken = rt
                accessToken.isNotBlank()
            }
        }.getOrDefault(false)
        codeVerifier = ""
        authState = ""
        success
    }

    suspend fun getPlaylists(): List<SpotifyPlaylist> = withContext(Dispatchers.IO) {
        if (!isConnected) return@withContext emptyList()
        val req = Request.Builder()
            .url("https://api.spotify.com/v1/me/playlists?limit=15")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        runCatching {
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use emptyList()
                val json = JSONObject(res.body?.string().orEmpty())
                val items = json.optJSONArray("items") ?: return@use emptyList()
                buildList {
                    for (i in 0 until items.length()) {
                        val obj = items.getJSONObject(i)
                        val countObj = obj.optJSONObject("items") ?: obj.optJSONObject("tracks")
                        add(
                            SpotifyPlaylist(
                                id = obj.optString("id"),
                                name = obj.optString("name", "Playlist"),
                                trackCount = countObj?.optInt("total", 0) ?: 0,
                                uri = obj.optString("uri")
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun sendPlaybackCommand(endpoint: String, method: String = "POST", jsonBody: String? = null): Boolean =
        withContext(Dispatchers.IO) {
            if (!isConnected) return@withContext false
            val builder = Request.Builder()
                .url("https://api.spotify.com/v1/me/player$endpoint")
                .header("Authorization", "Bearer $accessToken")

            val body = (jsonBody ?: "{}").toRequestBody(JSON_MEDIA)
            when (method) {
                "PUT" -> builder.put(body)
                "POST" -> builder.post(body)
                else -> builder.get()
            }

            runCatching {
                client.newCall(builder.build()).execute().use { it.isSuccessful || it.code == 204 }
            }.getOrDefault(false)
        }

    suspend fun playPlaylist(contextUri: String): Boolean =
        sendPlaybackCommand("/play", "PUT", JSONObject().put("context_uri", contextUri).toString())

    suspend fun pause(): Boolean = sendPlaybackCommand("/pause", "PUT")
    suspend fun resume(): Boolean = sendPlaybackCommand("/play", "PUT", "{}")
    suspend fun next(): Boolean = sendPlaybackCommand("/next", "POST")
    suspend fun previous(): Boolean = sendPlaybackCommand("/previous", "POST")
    suspend fun setVolumePercent(pct: Int): Boolean =
        sendPlaybackCommand("/volume?volume_percent=${pct.coerceIn(0, 100)}", "PUT")

    fun disconnect() {
        prefs.edit()
            .remove("access_token")
            .remove("refresh_token")
            .remove("code_verifier")
            .remove("auth_state")
            .apply()
    }

    private fun generateVerifier(): String {
        val bytes = ByteArray(48)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }

    private fun sha256Base64Url(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }
}
