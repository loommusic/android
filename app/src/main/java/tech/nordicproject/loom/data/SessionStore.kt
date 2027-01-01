package tech.nordicproject.loom.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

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

    fun loadDarkMode(): Boolean = prefs.getBoolean(KEY_DARK_MODE, false)

    fun saveDarkMode(dark: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_MODE, dark).apply()
    }

    fun loadAccentHex(): Long = prefs.getLong(KEY_ACCENT_HEX, DEFAULT_ACCENT_HEX)

    fun saveAccentHex(argb: Long) {
        prefs.edit().putLong(KEY_ACCENT_HEX, argb).apply()
    }

    fun loadOrCreateDeviceId(): String {
        val existing = prefs.getString(KEY_DEVICE_ID, null)?.takeIf { it.length >= 8 }
        if (existing != null) return existing
        val created = "mob-" + java.util.UUID.randomUUID().toString().replace("-", "").take(16)
        prefs.edit().putString(KEY_DEVICE_ID, created).apply()
        return created
    }

    // ─── Mixes and listening log, one file per listener ─────────────────────

    private val tasteDir = File(context.filesDir, "taste")

    private fun file(kind: String, userId: String) =
        File(tasteDir, "$kind-${userId.filter { it.isLetterOrDigit() || it == '-' }}.json")

    private inline fun <reified T> read(kind: String, userId: String): T? =
        runCatching { json.decodeFromString<T>(file(kind, userId).readText()) }.getOrNull()

    /** Written aside then renamed: a process killed mid-write never leaves a broken file. */
    @Synchronized
    private fun write(kind: String, userId: String, text: String) {
        runCatching {
            tasteDir.mkdirs()
            val tmp = File(tasteDir, "$kind.tmp")
            tmp.writeText(text)
            tmp.renameTo(file(kind, userId))
        }
    }

    /** What the app showed last, to open at once next time. */
    fun loadHome(userId: String): HomeSnapshot? = read("home", userId)

    fun saveHome(home: HomeSnapshot) = write("home", home.user.id, json.encodeToString(home))

    fun loadLastUserId(): String? = prefs.getString(KEY_LAST_USER, null)

    fun saveLastUserId(userId: String?) {
        prefs.edit().putString(KEY_LAST_USER, userId).apply()
    }

    fun loadTasteLog(userId: String): TasteLog = read("log", userId) ?: TasteLog()

    fun saveTasteLog(userId: String, log: TasteLog) = write("log", userId, json.encodeToString(log))

    fun loadDailyMusic(userId: String): DailyMusic = read("mixes", userId) ?: DailyMusic()

    fun saveDailyMusic(userId: String, daily: DailyMusic) = write("mixes", userId, json.encodeToString(daily))

    fun loadMixing(userId: String): MixSettings = read("mixing", userId) ?: MixSettings()

    fun saveMixing(userId: String, settings: MixSettings) = write("mixing", userId, json.encodeToString(settings))

    companion object {
        private const val KEY_TOKEN = "session_token"
        private const val KEY_YT_AUTH = "youtube_auth"
        private const val KEY_DARK_MODE = "appearance_dark_mode"
        private const val KEY_ACCENT_HEX = "appearance_accent_hex"
        private const val KEY_LAST_USER = "last_user_id"
        private const val KEY_DEVICE_ID = "connect_device_id"
        const val DEFAULT_ACCENT_HEX = 0xFFEE7D52L
    }
}
