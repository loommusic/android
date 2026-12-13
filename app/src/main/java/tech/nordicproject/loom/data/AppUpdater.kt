package tech.nordicproject.loom.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class AppUpdateInfo(
    val version: String,
    val tagName: String,
    val releaseNotes: String,
    val assetName: String,
    val downloadUrl: String,
    val assetSize: Long,
)

@Serializable
private data class GhReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val body: String? = null,
    val draft: Boolean = false,
    val assets: List<GhAssetDto> = emptyList(),
)

@Serializable
private data class GhAssetDto(
    val name: String = "",
    @SerialName("browser_download_url") val downloadUrl: String = "",
    val size: Long = 0L,
)

object AppUpdater {
    const val GITHUB_REPO = "loommusic/android"

    private val json = Json { ignoreUnknownKeys = true }

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun parseSemver(raw: String): Triple<Int, Int, Int> {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        val parts = cleaned.split('.')
        val maj = parts.getOrNull(0)?.toIntOrNull() ?: 0
        val min = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val pat = parts.getOrNull(2)?.toIntOrNull() ?: 0
        return Triple(maj, min, pat)
    }

    fun isNewerVersion(latest: String, current: String): Boolean {
        val (lMaj, lMin, lPat) = parseSemver(latest)
        val (cMaj, cMin, cPat) = parseSemver(current)
        if (lMaj != cMaj) return lMaj > cMaj
        if (lMin != cMin) return lMin > cMin
        return lPat > cPat
    }

    suspend fun checkForUpdate(currentVersion: String): Result<AppUpdateInfo?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://api.github.com/repos/$GITHUB_REPO/releases/latest"
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "LoomAndroid/$currentVersion")
                    .header("Accept", "application/vnd.github+json")
                    .get()
                    .build()

                http.newCall(req).execute().use { res ->
                    if (res.code == 404) return@runCatching null
                    val body = res.body?.string().orEmpty()
                    if (!res.isSuccessful) {
                        error("GitHub API error (HTTP ${res.code})")
                    }
                    val dto = json.decodeFromString<GhReleaseDto>(body)
                    if (dto.draft || !isNewerVersion(dto.tagName, currentVersion)) {
                        return@runCatching null
                    }
                    val apkAsset = dto.assets.firstOrNull {
                        it.name.endsWith(".apk", ignoreCase = true)
                    } ?: return@runCatching null

                    val cleanVer = dto.tagName.trim().removePrefix("v").removePrefix("V")
                    val notes = dto.body.orEmpty()
                        .lines()
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .take(3)
                        .joinToString(" • ")

                    AppUpdateInfo(
                        version = cleanVer,
                        tagName = dto.tagName,
                        releaseNotes = notes,
                        assetName = apkAsset.name,
                        downloadUrl = apkAsset.downloadUrl,
                        assetSize = apkAsset.size,
                    )
                }
            }
        }

    suspend fun downloadApk(
        context: Context,
        info: AppUpdateInfo,
        currentVersion: String,
        onProgress: (Float) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            // Clean previous cached APKs so cache stays lean
            dir.listFiles()?.forEach { old -> old.delete() }

            val safeName = info.assetName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val dest = File(dir, safeName)

            val req = Request.Builder()
                .url(info.downloadUrl)
                .header("User-Agent", "LoomAndroid/$currentVersion")
                .header("Accept", "application/octet-stream")
                .get()
                .build()

            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    error("APK download failed (HTTP ${res.code})")
                }
                val body = res.body ?: error("Empty APK response")
                val total = body.contentLength().takeIf { it > 0L } ?: info.assetSize
                body.byteStream().use { input ->
                    FileOutputStream(dest).use { output ->
                        val buf = ByteArray(16 * 1024)
                        var copied = 0L
                        var lastEmit = 0L
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            copied += read
                            if (total > 0L) {
                                val now = System.currentTimeMillis()
                                if (now - lastEmit >= 80L || copied >= total) {
                                    lastEmit = now
                                    onProgress((copied.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                                }
                            }
                        }
                        output.flush()
                    }
                }
            }
            onProgress(1f)
            dest
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun installApk(context: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }
}
