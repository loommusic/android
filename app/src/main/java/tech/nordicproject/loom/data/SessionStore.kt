package tech.nordicproject.loom.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class SessionStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("loom_session_store", Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun loadToken(): String? = prefs.getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() }

    fun saveToken(token: String) {
        prefs.edit().putString(KEY_TOKEN, token).apply()
    }

    fun clearToken() {
        prefs.edit().remove(KEY_TOKEN).apply()
    }

    fun loadYouTubeAuth(): YouTubeAuthState? {
        val raw = prefs.getString(KEY_YT_AUTH, null) ?: return null
        return runCatching { json.decodeFromString<YouTubeAuthState>(raw) }.getOrNull()
    }

    fun isYouTubeConnected(): Boolean =
        loadYouTubeAuth()?.refreshToken?.isNotBlank() == true

    fun saveYouTubeAuth(state: YouTubeAuthState) {
        prefs.edit().putString(KEY_YT_AUTH, json.encodeToString(state)).apply()
    }

    fun clearYouTubeAuth() {
        prefs.edit().remove(KEY_YT_AUTH).apply()
    }

    companion object {
        private const val KEY_TOKEN = "session_token"
        private const val KEY_YT_AUTH = "youtube_auth"
    }
}
