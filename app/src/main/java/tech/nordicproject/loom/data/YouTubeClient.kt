package tech.nordicproject.loom.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.abs

class YouTubeClient(
    private val context: Context,
    private val sessionStore: SessionStore,
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build(),
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    @Volatile
    private var cachedVisitorId: Pair<Long, String>? = null

    private fun upgradeThumb(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val idx = url.indexOf("=w")
        return if (idx > 0) "${url.substring(0, idx)}=w544-h544-l90-rj" else url
    }

    private fun upgradeBanner(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val idx = url.indexOf("=w")
        return if (idx > 0) "${url.substring(0, idx)}=w1440-h600-p-l90-rj" else url
    }

    private fun parseDurationText(s: String): Long? {
        val parts = s.trim().split(':')
        return when (parts.size) {
            2 -> {
                val m = parts[0].toLongOrNull() ?: return null
                val sec = parts[1].toLongOrNull() ?: return null
                (m * 60 + sec) * 1000L
            }
            3 -> {
                val h = parts[0].toLongOrNull() ?: return null
                val m = parts[1].toLongOrNull() ?: return null
                val sec = parts[2].toLongOrNull() ?: return null
                (h * 3600 + m * 60 + sec) * 1000L
            }
            else -> null
        }
    }

    // ─── YouTube TV OAuth2 Device Flow (Optional) ───────────────────────────

    suspend fun startDeviceAuth(): Result<DeviceAuthChallenge> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = buildJsonObject {
                put("client_id", YT_TV_CLIENT_ID)
                put("scope", YT_OAUTH_SCOPE)
                put("device_id", "loom-android-vr")
                put("device_model", "ytlr::")
            }.toString()
            val req = Request.Builder()
                .url("https://oauth2.googleapis.com/device/code")
                .post(payload.toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { res ->
                val text = res.body?.string().orEmpty()
                if (!res.isSuccessful) error("YouTube auth start failed (HTTP ${res.code})")
                val obj = json.parseToJsonElement(text).jsonObject
                DeviceAuthChallenge(
                    deviceCode = obj["device_code"]?.jsonPrimitive?.contentOrNull
                        ?: error("Missing device_code"),
                    userCode = obj["user_code"]?.jsonPrimitive?.contentOrNull
                        ?: error("Missing user_code"),
                    verificationUrl = obj["verification_url"]?.jsonPrimitive?.contentOrNull
                        ?: "https://www.google.com/device",
                    intervalSecs = (obj["interval"]?.jsonPrimitive?.longOrNull ?: 5L).coerceAtLeast(3L),
                    expiresInSecs = obj["expires_in"]?.jsonPrimitive?.longOrNull ?: 600L,
                )
            }
        }
    }

    suspend fun pollDeviceAuthOnce(deviceCode: String): Result<YouTubeAuthState?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = buildJsonObject {
                    put("client_id", YT_TV_CLIENT_ID)
                    put("client_secret", YT_TV_CLIENT_SECRET)
                    put("code", deviceCode)
                    put("grant_type", "http://oauth.net/grant_type/device/1.0")
                }.toString()
                val req = Request.Builder()
                    .url("https://oauth2.googleapis.com/token")
                    .post(payload.toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { res ->
                    val text = res.body?.string().orEmpty()
                    val obj = json.parseToJsonElement(text).jsonObject
                    val err = obj["error"]?.jsonPrimitive?.contentOrNull
                    if (err != null) {
                        return@runCatching when (err) {
                            "authorization_pending", "slow_down" -> null
                            "access_denied" -> error("Authorization denied.")
                            "expired_token" -> error("Code expired. Please try again.")
                            else -> error("YouTube auth error: $err")
                        }
                    }
                    val refresh = obj["refresh_token"]?.jsonPrimitive?.contentOrNull
                        ?: error("Missing refresh_token")
                    val access = obj["access_token"]?.jsonPrimitive?.contentOrNull
                    val expiresIn = obj["expires_in"]?.jsonPrimitive?.longOrNull ?: 3500L
                    val state = YouTubeAuthState(
                        refreshToken = refresh,
                        accessToken = access,
                        expiresAtUnix = System.currentTimeMillis() / 1000L + (expiresIn - 60L).coerceAtLeast(60L),
                    )
                    sessionStore.saveYouTubeAuth(state)
                    state
                }
            }
        }

    // ─── Visitor Data Cache (10 min + 3x retry) ─────────────────────────────

    private suspend fun getVisitorId(forceRefresh: Boolean): String? = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            val cached = cachedVisitorId
            if (cached != null && now - cached.first < 600_000L) {
                return@withContext cached.second
            }
        }
        val body = buildJsonObject {
            put("context", buildJsonObject {
                put("client", buildJsonObject {
                    put("clientName", "VISIONOS")
                    put("clientVersion", VISIONOS_VERSION)
                    put("deviceMake", "Apple")
                    put("deviceModel", "RealityDevice17,1")
                    put("userAgent", VISIONOS_UA)
                    put("osName", "visionOS")
                    put("osVersion", "26.5.23O471")
                    put("hl", "en")
                    put("gl", "US")
                })
            })
        }.toString()

        repeat(3) { attempt ->
            if (attempt > 0) delay(180L * attempt)
            val vid = runCatching {
                val req = Request.Builder()
                    .url("https://www.youtube.com/youtubei/v1/visitor_id?prettyPrint=false")
                    .header("User-Agent", VISIONOS_UA)
                    .header("X-YouTube-Client-Name", "101")
                    .header("X-YouTube-Client-Version", VISIONOS_VERSION)
                    .post(body.toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { res ->
                    val obj = json.parseToJsonElement(res.body?.string().orEmpty()).jsonObject
                    obj["responseContext"]?.jsonObject?.get("visitorData")?.jsonPrimitive?.contentOrNull
                }
            }.getOrNull()
            if (!vid.isNullOrBlank()) {
                cachedVisitorId = now to vid
                return@withContext vid
            }
        }
        null
    }

    // ─── Candidate Video Matching ───────────────────────────────────────────

    private data class CandidateVideo(
        val videoId: String,
        val durationMs: Long,
        val score: Long,
        val artists: List<String> = emptyList(),
    )

    private fun JsonElement?.asObj(): JsonObject? = this as? JsonObject
    private fun JsonElement?.asArr(): JsonArray? = this as? JsonArray
    private fun JsonElement?.asStr(): String? = (this as? JsonPrimitive)?.contentOrNull

    private fun splitArtistNames(raw: String): List<String> {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return emptyList()
        return cleaned
            .split(Regex("""\s*(?:,|&|\bfeat\.?\b|\bft\.?\b|\bx\b)\s*""", RegexOption.IGNORE_CASE))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    fun extractFeatArtists(title: String, existing: List<String>): List<String> {
        val out = mutableListOf<String>()
        for (raw in existing) {
            for (name in splitArtistNames(raw)) {
                if (out.none { it.equals(name, ignoreCase = true) }) out.add(name)
            }
        }
        val lower = title.lowercase()
        for (marker in listOf("(feat. ", "(ft. ", "(feat ", "(ft ", "[feat. ", "[ft. ")) {
            val idx = lower.indexOf(marker)
            if (idx >= 0) {
                val after = title.substring(idx + marker.length)
                val endChar = if (marker.startsWith("[")) ']' else ')'
                val slice = after.substringBefore(endChar)
                for (name in splitArtistNames(slice)) {
                    if (out.none { it.equals(name, ignoreCase = true) }) out.add(name)
                }
            }
        }
        return out
    }

    private fun extractArtistsFromRuns(runs: JsonArray?): List<String> {
        if (runs == null) return emptyList()
        // Collect text before the first "•" / "·" metadata separator (which precedes album / plays / year)
        val beforeBullet = StringBuilder()
        for (el in runs) {
            val txt = el.asObj()?.get("text").asStr() ?: continue
            if (txt.contains("•") || txt.contains("·")) {
                val head = txt.substringBefore("•").substringBefore("·")
                beforeBullet.append(head)
                break
            }
            beforeBullet.append(txt)
        }
        val trimmed = beforeBullet.toString().trim()
        if (trimmed.equals("song", ignoreCase = true) || trimmed.equals("video", ignoreCase = true)) {
            val full = runs.mapNotNull { it.asObj()?.get("text").asStr() }.joinToString("")
            val seg = full.split("•", "·").map { it.trim() }.firstOrNull { s ->
                s.isNotEmpty() &&
                    !s.equals("song", ignoreCase = true) &&
                    !s.equals("video", ignoreCase = true) &&
                    !s.contains("plays", ignoreCase = true) &&
                    !s.contains("views", ignoreCase = true) &&
                    parseDurationText(s) == null
            }
            if (seg != null) return splitArtistNames(seg)
        }
        return splitArtistNames(trimmed)
    }

    private fun collectRunsText(el: JsonElement, out: MutableList<String>) {
        when (el) {
            is JsonObject -> {
                el["text"].asStr()?.let { out.add(it) }
                el.values.forEach { collectRunsText(it, out) }
            }
            is JsonArray -> el.forEach { collectRunsText(it, out) }
            else -> {}
        }
    }

    private fun extractVideoId(el: JsonElement): String? {
        when (el) {
            is JsonObject -> {
                val id = el["videoId"].asStr()
                if (id != null && id.length == 11) return id
                for (v in el.values) {
                    val found = extractVideoId(v)
                    if (found != null) return found
                }
            }
            is JsonArray -> {
                for (v in el) {
                    val found = extractVideoId(v)
                    if (found != null) return found
                }
            }
            else -> {}
        }
        return null
    }

    private fun foldDiacritics(s: String): String {
        val norm = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
        return norm.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace("œ", "oe", ignoreCase = true)
            .replace("æ", "ae", ignoreCase = true)
            .lowercase()
    }

    private fun normalizeForScoring(s: String): String {
        val folded = foldDiacritics(s)
        val base = folded.substringBefore("(").substringBefore("[")
        return base.replace(Regex("[^a-z0-9\\s]"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")
    }

    private fun scoreTitleAndArtist(
        candTitle: String,
        candAllText: String,
        targetTitle: String,
        targetArtist: String,
    ): Long {
        val tNorm = normalizeForScoring(targetTitle)
        val aNorm = normalizeForScoring(targetArtist)
        val ctNorm = normalizeForScoring(candTitle)
        val allNorm = foldDiacritics(candAllText)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")

        var score = 0L
        if (tNorm.isNotEmpty()) {
            when {
                ctNorm == tNorm -> score += 140
                ctNorm.contains(tNorm) || allNorm.contains(tNorm) -> score += 105
                else -> {
                    val tWords = tNorm.split(" ").filter { it.length >= 2 }
                    val matched = tWords.count { allNorm.contains(it) }
                    if (tWords.isNotEmpty() && matched * 4 >= tWords.size * 3) {
                        score += 70
                    } else {
                        score -= 220
                    }
                }
            }
        }
        if (aNorm.isNotEmpty()) {
            if (allNorm.contains(aNorm)) {
                score += 90
            } else {
                val aWords = aNorm.split(" ").filter { it.length >= 2 }
                val matched = aWords.count { allNorm.contains(it) }
                if (aWords.isNotEmpty() && matched * 2 >= aWords.size) {
                    score += 45
                } else {
                    score -= 150
                }
            }
        }
        return score
    }

    private fun collectYtmCandidates(
        el: JsonElement,
        targetTitle: String,
        targetArtist: String,
        targetDurationMs: Long,
        out: MutableList<CandidateVideo>,
    ) {
        when (el) {
            is JsonObject -> {
                val renderer = el["musicResponsiveListItemRenderer"]
                if (renderer != null) {
                    val vid = extractVideoId(renderer)
                    if (vid != null) {
                        val texts = mutableListOf<String>()
                        collectRunsText(renderer, texts)
                        var durMs = 0L
                        for (t in texts) parseDurationText(t)?.let { durMs = it }
                        val cols = renderer.asObj()?.get("flexColumns").asArr()
                        val candTitle = cols?.getOrNull(0).asObj()
                            ?.get("musicResponsiveListItemFlexColumnRenderer").asObj()
                            ?.get("text").asObj()
                            ?.get("runs").asArr()
                            ?.firstOrNull().asObj()
                            ?.get("text").asStr().orEmpty()
                        val allText = texts.joinToString(" ")
                        val joined = foldDiacritics(allText)
                        val tLow = foldDiacritics(targetTitle)
                        // 145 base = 100 + 45 official YTM studio bonus
                        var score = 145L + scoreTitleAndArtist(candTitle, allText, targetTitle, targetArtist)
                        if (joined.contains("remix") && !tLow.contains("remix")) score -= 140
                        if ((joined.contains("live") || joined.contains("concert") || joined.contains("session")) &&
                            !tLow.contains("live") && !tLow.contains("concert")
                        ) score -= 140
                        if ((joined.contains("acoustic") && !tLow.contains("acoustic")) ||
                            (joined.contains("cover") && !tLow.contains("cover")) ||
                            (joined.contains("instrumental") && !tLow.contains("instrumental")) ||
                            joined.contains("karaoke") ||
                            joined.contains("slowed") || joined.contains("sped up") ||
                            joined.contains("speed up") || joined.contains("reverb") ||
                            joined.contains("nightcore") || joined.contains("pitched") ||
                            joined.contains("8d audio") || joined.contains(" 8d") ||
                            joined.contains("(8d") || joined.contains("mashup") ||
                            joined.contains("type beat")
                        ) score -= 250
                        if (targetDurationMs > 0 && durMs > 0) {
                            val diff = abs(targetDurationMs - durMs) / 1000L
                            score += when {
                                diff <= 3 -> 80
                                diff <= 8 -> 50
                                diff <= 15 -> 20
                                else -> -diff.coerceAtMost(90)
                            }
                        }
                        val flexRuns = cols?.getOrNull(1).asObj()
                            ?.get("musicResponsiveListItemFlexColumnRenderer").asObj()
                            ?.get("text").asObj()
                            ?.get("runs").asArr()
                        val artists = extractArtistsFromRuns(flexRuns)
                        out.add(CandidateVideo(vid, durMs, score, artists))
                    }
                }
                el.values.forEach { collectYtmCandidates(it, targetTitle, targetArtist, targetDurationMs, out) }
            }
            is JsonArray -> el.forEach { collectYtmCandidates(it, targetTitle, targetArtist, targetDurationMs, out) }
            else -> {}
        }
    }

    private fun collectWebCandidates(
        el: JsonElement,
        targetTitle: String,
        targetArtist: String,
        targetDurationMs: Long,
        out: MutableList<CandidateVideo>,
    ) {
        when (el) {
            is JsonObject -> {
                val r = el["videoRenderer"] as? JsonObject
                if (r != null) {
                    val vid = r["videoId"].asStr()
                    if (vid != null && vid.length == 11) {
                        val title = r["title"].asObj()?.get("runs").asArr()
                            ?.firstOrNull().asObj()?.get("text").asStr().orEmpty()
                        val owner = r["ownerText"].asObj()?.get("runs").asArr()
                            ?.firstOrNull().asObj()?.get("text").asStr().orEmpty()
                        val durMs = r["lengthText"].asObj()?.get("simpleText")
                            .asStr()?.let(::parseDurationText) ?: 0L
                        val allText = "$title $owner"
                        val joined = foldDiacritics(allText)
                        val tLow = foldDiacritics(targetTitle)
                        var score = 80L + scoreTitleAndArtist(title, allText, targetTitle, targetArtist)
                        if (owner.contains("Topic", ignoreCase = true) ||
                            joined.contains("official audio") ||
                            joined.contains("audio officiel")
                        ) {
                            score += 35
                        } else if (joined.contains("official") || joined.contains("officiel")) {
                            score += 12
                        }
                        if (joined.contains("non-officiel") || joined.contains("non officiel")) {
                            score -= 25
                        }
                        if ((joined.contains("live") || joined.contains("concert") ||
                                joined.contains("festival") || joined.contains("zenith") ||
                                joined.contains("accorhotels") || joined.contains("bercy")) &&
                            !tLow.contains("live") && !tLow.contains("concert")
                        ) score -= 160
                        if (joined.contains("remix") && !tLow.contains("remix")) score -= 160
                        if (joined.contains("slowed") || joined.contains("sped up") ||
                            joined.contains("speed up") || joined.contains("reverb") ||
                            joined.contains("nightcore") || joined.contains("pitched") ||
                            joined.contains("8d audio") || joined.contains(" 8d") ||
                            joined.contains("(8d") || joined.contains("mashup") ||
                            joined.contains("type beat") ||
                            (joined.contains("cover") && !tLow.contains("cover")) ||
                            joined.contains("karaoke") ||
                            (joined.contains("instrumental") && !tLow.contains("instrumental")) ||
                            (joined.contains("acoustic") && !tLow.contains("acoustic"))
                        ) score -= 250
                        if (targetDurationMs > 0 && durMs > 0) {
                            val diff = abs(targetDurationMs - durMs) / 1000L
                            score += when {
                                diff <= 3 -> 80
                                diff <= 8 -> 50
                                diff <= 15 -> 20
                                else -> -diff.coerceAtMost(90)
                            }
                        }
                        out.add(CandidateVideo(vid, durMs, score))
                    }
                }
                el.values.forEach { collectWebCandidates(it, targetTitle, targetArtist, targetDurationMs, out) }
            }
            is JsonArray -> el.forEach { collectWebCandidates(it, targetTitle, targetArtist, targetDurationMs, out) }
            else -> {}
        }
    }

    private suspend fun findYouTubeVideoCandidatesTiered(
        track: ApiTrack,
    ): Triple<List<String>, List<String>, List<String>> = withContext(Dispatchers.IO) {
        val artist = track.artists.firstOrNull().orEmpty()
        val query = "${track.title} $artist".trim()
        val ytmVids = mutableListOf<String>()
        val webVids = mutableListOf<String>()
        var resolvedArtists = emptyList<String>()

        // 1. YouTube Music WEB_REMIX search (official Songs ONLY)
        runCatching {
            val payload = buildJsonObject {
                put("context", ytmClientContext())
                put("query", query)
                put("params", "EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D")
            }.toString()
            val req = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/search?prettyPrint=false")
                .header("User-Agent", WEB_UA)
                .header("Origin", "https://music.youtube.com")
                .post(payload.toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { res ->
                if (res.isSuccessful) {
                    val root = json.parseToJsonElement(res.body?.string().orEmpty())
                    val cands = mutableListOf<CandidateVideo>()
                    collectYtmCandidates(root, track.title, artist, track.durationMs, cands)
                    cands.sortByDescending { it.score }
                    cands.firstOrNull()?.let { best ->
                        if (best.score >= 180L && best.artists.isNotEmpty()) {
                            resolvedArtists = best.artists
                        }
                    }
                    cands.filter { it.score >= 180L }.take(3).forEach { c ->
                        if (c.videoId !in ytmVids) ytmVids.add(c.videoId)
                    }
                }
            }
        }

        // 2. Standard YouTube WEB candidates (kept strictly separate as Tier 3 fallback after SoundCloud)
        runCatching {
            val payload = buildJsonObject {
                put("context", buildJsonObject {
                    put("client", buildJsonObject {
                        put("clientName", "WEB")
                        put("clientVersion", "2.20250319.01.00")
                        put("hl", "en")
                        put("gl", "US")
                    })
                })
                put("query", query)
            }.toString()
            val req = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/search?prettyPrint=false")
                .header("User-Agent", WEB_UA)
                .post(payload.toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { res ->
                if (res.isSuccessful) {
                    val root = json.parseToJsonElement(res.body?.string().orEmpty())
                    val cands = mutableListOf<CandidateVideo>()
                    collectWebCandidates(root, track.title, artist, track.durationMs, cands)
                    cands.sortByDescending { it.score }
                    cands.take(4).forEach { c ->
                        if (c.videoId !in ytmVids && c.videoId !in webVids) webVids.add(c.videoId)
                    }
                }
            }
        }

        Triple(ytmVids, webVids, resolvedArtists)
    }

    suspend fun findYouTubeVideoCandidates(track: ApiTrack): List<String> {
        val (ytm, web, _) = findYouTubeVideoCandidatesTiered(track)
        return (ytm + web).distinct()
    }

    // ─── Audio Stream Resolution & Reliable 1 MiB Chunked Caching ───────────

    private fun collectStreamCandidates(root: JsonObject): List<Triple<String, Long, Long?>> {
        val adaptive = root["streamingData"]?.jsonObject?.get("adaptiveFormats")?.jsonArray
            ?: return emptyList()
        data class Scored(val score: Long, val url: String, val durMs: Long, val contentLen: Long?)
        val scored = mutableListOf<Scored>()

        for (el in adaptive) {
            val fmt = el as? JsonObject ?: continue
            val url = fmt["url"]?.jsonPrimitive?.contentOrNull ?: continue
            val mime = fmt["mimeType"]?.jsonPrimitive?.contentOrNull.orEmpty()
            if (!mime.startsWith("audio/mp4") || !mime.contains("mp4a")) continue

            val itag = fmt["itag"]?.jsonPrimitive?.longOrNull ?: 0L
            val sampleRate = fmt["audioSampleRate"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0L
            // Skip 22.05kHz HE-AAC SBR (itag 139 / mp4a.40.5) which sounds muffled!
            if (itag == 139L || mime.contains("mp4a.40.5") || (sampleRate in 1..44099)) continue

            val channels = fmt["audioChannels"]?.jsonPrimitive?.longOrNull ?: 2L
            val bitrate = fmt["averageBitrate"]?.jsonPrimitive?.longOrNull
                ?: fmt["bitrate"]?.jsonPrimitive?.longOrNull ?: 0L
            val qualityStr = fmt["audioQuality"]?.jsonPrimitive?.contentOrNull.orEmpty()

            var score = bitrate.coerceAtMost(512_000L)
            if (mime.contains("mp4a.40.2")) score += 20_000_000L
            if (sampleRate >= 44_100L) score += 10_000_000L
            when (qualityStr) {
                "AUDIO_QUALITY_HIGH" -> score += 5_000_000L
                "AUDIO_QUALITY_MEDIUM" -> score += 3_000_000L
                "AUDIO_QUALITY_LOW" -> score -= 3_000_000L
            }
            if (itag == 141L) score += 4_000_000L
            else if (itag == 140L) score += 2_000_000L
            if (channels == 2L) score += 1_000_000L

            val durMs = fmt["approxDurationMs"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0L
            val contentLen = fmt["contentLength"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()
            scored.add(Scored(score, url, durMs, contentLen))
        }

        scored.sortByDescending { it.score }
        return scored.map { Triple(it.url, it.durMs, it.contentLen) }
    }

    private fun requestPlayer(
        clientId: String,
        clientVersion: String,
        userAgent: String,
        body: String,
        visitorId: String?,
    ): JsonObject? {
        return runCatching {
            val b = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
                .header("User-Agent", userAgent)
                .header("X-YouTube-Client-Name", clientId)
                .header("X-YouTube-Client-Version", clientVersion)
                .post(body.toRequestBody(jsonMedia))
            if (!visitorId.isNullOrBlank()) {
                b.header("X-Goog-Visitor-Id", visitorId)
            }
            http.newCall(b.build()).execute().use { res ->
                if (!res.isSuccessful) return@runCatching null
                json.parseToJsonElement(res.body?.string().orEmpty()).jsonObject
            }
        }.getOrNull()
    }

    private fun parseContentRangeTotal(header: String?): Long? {
        if (header.isNullOrBlank()) return null
        val slash = header.lastIndexOf('/')
        if (slash < 0) return null
        val total = header.substring(slash + 1).trim()
        return if (total == "*") null else total.toLongOrNull()
    }

    private fun trimToCompleteMp4Boxes(bytes: ByteArray): ByteArray {
        var pos = 0
        var lastCompleteEnd = 0
        var lastMoofStart = 0
        while (pos + 8 <= bytes.size) {
            val size = ((bytes[pos].toInt() and 0xFF) shl 24) or
                ((bytes[pos + 1].toInt() and 0xFF) shl 16) or
                ((bytes[pos + 2].toInt() and 0xFF) shl 8) or
                (bytes[pos + 3].toInt() and 0xFF)
            if (size < 8) break
            val type = String(bytes, pos + 4, 4, Charsets.US_ASCII)
            if (pos + size > bytes.size) {
                if (type == "mdat" && lastMoofStart > 0) {
                    lastCompleteEnd = lastMoofStart
                }
                break
            }
            if (type == "moof") lastMoofStart = pos
            pos += size
            if (type != "moof") lastCompleteEnd = pos
        }
        return if (lastCompleteEnd >= 1024) bytes.copyOf(lastCompleteEnd) else bytes
    }

    private suspend fun downloadAudioBytes(resolved: ResolvedAudio): Result<Pair<ByteArray, Boolean>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val chunkSize = 1024L * 1024L // 1 MiB finite ranges
                val maxBytes = 35L * 1024L * 1024L
                var knownTotal = resolved.contentLength?.takeIf { it in 1..maxBytes }
                var totalLen = knownTotal ?: (12L * 1024L * 1024L)
                val out = java.io.ByteArrayOutputStream()
                var offset = 0L
                var isPartial = false

                while (offset < totalLen) {
                    // The song was skipped: stop downloading it.
                    currentCoroutineContext().ensureActive()
                    val end = minOf(offset + chunkSize - 1, totalLen - 1)
                    val rangeHdr = "bytes=$offset-$end"
                    var chunk: ByteArray? = null
                    var hitCap = false
                    var lastErr = ""

                    for (attempt in 0 until 3) {
                        if (attempt > 0) delay(220L * attempt)
                        try {
                            val req = Request.Builder()
                                .url(resolved.url)
                                .header("User-Agent", resolved.userAgent)
                                .header("Accept", "*/*")
                                .header("Range", rangeHdr)
                                .get()
                                .build()
                            http.newCall(req).execute().use { res ->
                                val code = res.code
                                if (code == 416 && offset > 0) {
                                    knownTotal = offset
                                    totalLen = offset
                                    chunk = ByteArray(0)
                                    return@use
                                }
                                if (code == 403) {
                                    if (out.size() >= 256 * 1024) {
                                        hitCap = true
                                        return@use
                                    }
                                    lastErr = "HTTP 403"
                                    return@use
                                }
                                if (code == 408 || code == 429 || code in 500..599) {
                                    lastErr = "Transient HTTP $code"
                                    return@use
                                }
                                if (code !in 200..299) {
                                    error("Audio stream returned HTTP $code")
                                }
                                parseContentRangeTotal(res.header("Content-Range"))?.let { cr ->
                                    if (cr in 1..maxBytes) {
                                        knownTotal = cr
                                        totalLen = cr
                                    }
                                }
                                val b = res.body?.bytes() ?: ByteArray(0)
                                if (b.isNotEmpty()) chunk = b else lastErr = "Empty chunk"
                            }
                        } catch (e: Exception) {
                            lastErr = e.message ?: "Network error"
                        }
                        if (chunk != null || hitCap) break
                    }

                    if (hitCap) {
                        isPartial = true
                        break
                    }
                    val c = chunk
                    if (c == null) {
                        if (out.size() >= 256 * 1024) {
                            isPartial = true
                            break
                        }
                        error(lastErr.ifEmpty { "Failed downloading audio stream." })
                    }
                    if (c.isEmpty()) break
                    offset += c.size.toLong()
                    out.write(c)
                    if (knownTotal == null && c.size.toLong() < chunkSize) break
                }

                var finalBytes = out.toByteArray()
                knownTotal?.let { expected ->
                    if (finalBytes.size.toLong() + 16_384L < expected) {
                        isPartial = true
                    }
                }
                if (isPartial) {
                    finalBytes = trimToCompleteMp4Boxes(finalBytes)
                }
                if (finalBytes.size < 1024) error("Empty audio stream received.")
                finalBytes to isPartial
            }
        }

    suspend fun resolveAndDownloadAudio(videoId: String): Result<Pair<ResolvedAudio, ByteArray>> =
        withContext(Dispatchers.IO) {
            var lastErr = "Could not resolve playable audio stream."
            var bestPartial: Pair<ResolvedAudio, ByteArray>? = null
            var activeVisitor = getVisitorId(false)

            // 1. Primary: VISIONOS with cached visitorData, then force-refreshed visitorData
            for (forceRefresh in listOf(false, true)) {
                if (forceRefresh) activeVisitor = getVisitorId(true)
                val body = buildJsonObject {
                    put("videoId", videoId)
                    put("context", buildJsonObject {
                        put("client", buildJsonObject {
                            put("clientName", "VISIONOS")
                            put("clientVersion", VISIONOS_VERSION)
                            put("deviceMake", "Apple")
                            put("deviceModel", "RealityDevice17,1")
                            put("userAgent", VISIONOS_UA)
                            put("osName", "visionOS")
                            put("osVersion", "26.5.23O471")
                            if (activeVisitor != null) put("visitorData", activeVisitor!!)
                            put("hl", "en")
                            put("gl", "US")
                        })
                    })
                    put("contentCheckOk", true)
                    put("racyCheckOk", true)
                }.toString()

                val root = requestPlayer("101", VISIONOS_VERSION, VISIONOS_UA, body, activeVisitor)
                    ?: continue
                for ((url, durMs, cl) in collectStreamCandidates(root)) {
                    val resolved = ResolvedAudio(videoId, url, VISIONOS_UA, durMs, cl, "VISIONOS", false)
                    downloadAudioBytes(resolved).fold(
                        onSuccess = { (bytes, partial) ->
                            if (!partial) return@withContext Result.success(resolved to bytes)
                            val p = resolved.copy(isPartialPreview = true) to bytes
                            if (bestPartial == null || bytes.size > bestPartial!!.second.size) {
                                bestPartial = p
                            }
                        },
                        onFailure = { lastErr = it.message ?: lastErr },
                    )
                }
            }

            // 2. Fallback clients: ANDROID_VR & IOS
            val fallbacks = listOf(
                Triple("ANDROID_VR", "28", ANDROID_VR_VERSION to ANDROID_VR_UA),
                Triple("IOS", "5", IOS_VERSION to IOS_UA),
            )
            for ((label, cid, verUa) in fallbacks) {
                val (cver, ua) = verUa
                val body = buildJsonObject {
                    put("videoId", videoId)
                    put("context", buildJsonObject {
                        put("client", buildJsonObject {
                            put("clientName", label)
                            put("clientVersion", cver)
                            if (label == "ANDROID_VR") {
                                put("deviceMake", "Oculus")
                                put("deviceModel", "Quest 3")
                                put("osName", "Android")
                                put("osVersion", "12L")
                                put("androidSdkVersion", 32)
                            } else {
                                put("deviceMake", "Apple")
                                put("deviceModel", "iPhone16,2")
                                put("osName", "iPhone")
                                put("osVersion", "18.3.2.22D82")
                            }
                            if (activeVisitor != null) put("visitorData", activeVisitor!!)
                            put("hl", "en")
                            put("gl", "US")
                        })
                    })
                    put("contentCheckOk", true)
                    put("racyCheckOk", true)
                }.toString()
                val root = requestPlayer(cid, cver, ua, body, activeVisitor) ?: continue
                for ((url, durMs, cl) in collectStreamCandidates(root)) {
                    val resolved = ResolvedAudio(videoId, url, ua, durMs, cl, label, false)
                    downloadAudioBytes(resolved).fold(
                        onSuccess = { (bytes, partial) ->
                            if (!partial) return@withContext Result.success(resolved to bytes)
                            val p = resolved.copy(isPartialPreview = true) to bytes
                            if (bestPartial == null || bytes.size > bestPartial!!.second.size) {
                                bestPartial = p
                            }
                        },
                        onFailure = { lastErr = it.message ?: lastErr },
                    )
                }
            }

            bestPartial?.let { return@withContext Result.success(it) }
            Result.failure(IllegalStateException(lastErr))
        }

    data class CachedTrackAudio(
        val videoId: String,
        val file: File,
        val durationMs: Long,
        val isPartialPreview: Boolean,
        val resolvedArtists: List<String> = emptyList(),
    )

    private fun writeAudioCache(videoId: String, bytes: ByteArray): File {
        val dir = File(context.cacheDir, "loom_audio").apply { mkdirs() }
        // Keep cache tidy (max ~14 cached tracks)
        val existing = dir.listFiles()?.sortedBy { it.lastModified() }.orEmpty()
        if (existing.size > 14) {
            existing.take(existing.size - 12).forEach { it.delete() }
        }
        val file = File(dir, "$videoId.m4a")
        FileOutputStream(file).use { it.write(bytes) }
        return file
    }

    @Volatile
    private var cachedScClientId: String? = null

    private fun getSoundCloudClientId(): String? {
        cachedScClientId?.let { return it }
        return runCatching {
            val html = http.newCall(
                Request.Builder().url("https://soundcloud.com").header("User-Agent", WEB_UA).get().build()
            ).execute().use { if (it.isSuccessful) it.body?.string().orEmpty() else "" }
            val scripts = Regex("""https://a-v2\.sndcdn\.com/assets/[^"]+\.js""")
                .findAll(html).map { it.value }.toList()
            for (scriptUrl in scripts.takeLast(5).reversed()) {
                val js = http.newCall(
                    Request.Builder().url(scriptUrl).header("User-Agent", WEB_UA).get().build()
                ).execute().use { if (it.isSuccessful) it.body?.string().orEmpty() else "" }
                val cid = Regex("""client_id\s*:\s*"([a-zA-Z0-9]{20,40})"""").find(js)?.groupValues?.getOrNull(1)
                if (!cid.isNullOrBlank()) {
                    cachedScClientId = cid
                    return@runCatching cid
                }
            }
            null
        }.getOrNull()
    }

    /**
     * Combine fMP4 HLS init (`ftyp` + `moov`) and media segments (`styp` + `sidx` + `moof` + `mdat`)
     * into a single spec-compliant fMP4 with ONE unified `sidx` covering all segments so ExoPlayer
     * immediately sees the exact full duration and seeks accurately to any timestamp!
     */
    private fun assembleFmp4WithUnifiedSidx(initBytes: ByteArray, segments: List<ByteArray>): ByteArray {
        fun u32(b: ByteArray, o: Int): Long =
            ((b[o].toLong() and 0xFF) shl 24) or
                ((b[o + 1].toLong() and 0xFF) shl 16) or
                ((b[o + 2].toLong() and 0xFF) shl 8) or
                (b[o + 3].toLong() and 0xFF)

        fun u16(b: ByteArray, o: Int): Int =
            ((b[o].toInt() and 0xFF) shl 8) or (b[o + 1].toInt() and 0xFF)

        fun writeU32(out: java.io.ByteArrayOutputStream, v: Long) {
            out.write(((v ushr 24) and 0xFF).toInt())
            out.write(((v ushr 16) and 0xFF).toInt())
            out.write(((v ushr 8) and 0xFF).toInt())
            out.write((v and 0xFF).toInt())
        }

        fun writeU16(out: java.io.ByteArrayOutputStream, v: Int) {
            out.write((v ushr 8) and 0xFF)
            out.write(v and 0xFF)
        }

        var refId = 1L
        var timescale = 44100L
        var earliestPts = 0L
        var gotHeader = false
        val frags = mutableListOf<Pair<ByteArray, Long>>()

        for (seg in segments) {
            var i = 0
            var segDur = 0L
            val fragBuf = java.io.ByteArrayOutputStream(seg.size)
            while (i + 8 <= seg.size) {
                val sz = u32(seg, i).toInt()
                if (sz < 8 || i + sz > seg.size) break
                val t0 = seg[i + 4].toInt().toChar()
                val t1 = seg[i + 5].toInt().toChar()
                val t2 = seg[i + 6].toInt().toChar()
                val t3 = seg[i + 7].toInt().toChar()
                val isSidx = t0 == 's' && t1 == 'i' && t2 == 'd' && t3 == 'x'
                val isStyp = t0 == 's' && t1 == 't' && t2 == 'y' && t3 == 'p'
                if (isSidx && sz >= 44) {
                    val ver = seg[i + 8].toInt() and 0xFF
                    if (!gotHeader) {
                        refId = u32(seg, i + 12)
                        timescale = u32(seg, i + 16)
                        earliestPts = if (ver == 0) u32(seg, i + 20)
                        else if (sz >= 48) u32(seg, i + 24) else 0L
                        gotHeader = true
                    }
                    val entryOff = if (ver == 0) i + 32 else i + 40
                    val countOff = if (ver == 0) i + 30 else i + 38
                    val count = u16(seg, countOff)
                    for (r in 0 until count) {
                        val eo = entryOff + r * 12
                        if (eo + 12 <= i + sz) {
                            segDur += u32(seg, eo + 4)
                        }
                    }
                } else if (!isStyp) {
                    fragBuf.write(seg, i, sz)
                }
                i += sz
            }
            val f = fragBuf.toByteArray()
            if (f.isNotEmpty()) frags.add(f to segDur)
        }

        if (!gotHeader || frags.isEmpty() || frags.size > 65535) {
            val flat = java.io.ByteArrayOutputStream(initBytes.size + segments.sumOf { it.size })
            flat.write(initBytes)
            segments.forEach { flat.write(it) }
            return flat.toByteArray()
        }

        val sidxSize = (32 + frags.size * 12).toLong()
        val out = java.io.ByteArrayOutputStream(
            initBytes.size + sidxSize.toInt() + frags.sumOf { it.first.size }
        )
        out.write(initBytes)

        // Unified version-0 sidx box covering all fragments
        writeU32(out, sidxSize)
        out.write(byteArrayOf('s'.code.toByte(), 'i'.code.toByte(), 'd'.code.toByte(), 'x'.code.toByte()))
        writeU32(out, 0L) // version=0, flags=0
        writeU32(out, refId)
        writeU32(out, timescale)
        writeU32(out, earliestPts)
        writeU32(out, 0L) // first_offset=0
        writeU16(out, 0)  // reserved
        writeU16(out, frags.size)

        for ((frag, dur) in frags) {
            writeU32(out, frag.size.toLong() and 0x7FFFFFFFL)
            writeU32(out, dur)
            writeU32(out, 0x90000000L) // starts_with_SAP=1, SAP_type=1
        }
        for ((frag, _) in frags) {
            out.write(frag)
        }
        return out.toByteArray()
    }

    private fun resolveSoundCloudFallback(track: ApiTrack, resolvedArtists: List<String>): CachedTrackAudio? {
        val cid = getSoundCloudClientId() ?: return null
        val artist = track.artists.firstOrNull().orEmpty()
        val query = "${track.title} $artist".trim()
        val encodedQ = java.net.URLEncoder.encode(query, "UTF-8")
        val searchUrl = "https://api-v2.soundcloud.com/search/tracks?q=$encodedQ&client_id=$cid&limit=8"

        val root = runCatching {
            http.newCall(Request.Builder().url(searchUrl).header("User-Agent", WEB_UA).get().build()).execute().use { res ->
                if (!res.isSuccessful) return@use null
                json.parseToJsonElement(res.body?.string().orEmpty()).asObj()
            }
        }.getOrNull() ?: return null

        val collection = root["collection"].asArr() ?: return null
        val tLow = foldDiacritics(track.title)

        data class ScPick(val score: Long, val durMs: Long, val auth: String, val item: JsonObject)
        var best: ScPick? = null

        for (el in collection) {
            val item = el.asObj() ?: continue
            val policy = item["policy"].asStr().orEmpty()
            if (policy.equals("SNIP", ignoreCase = true)) continue
            val durMs = (item["duration"] as? JsonPrimitive)?.longOrNull ?: 0L
            val fullDurMs = (item["full_duration"] as? JsonPrimitive)?.longOrNull ?: durMs
            if (durMs < 45_000L || fullDurMs > durMs + 15_000L) continue

            val title = item["title"].asStr().orEmpty()
            val user = item["user"].asObj()?.get("username").asStr().orEmpty()
            val allText = "$title $user"
            val joined = foldDiacritics(allText)

            var score = 80L + scoreTitleAndArtist(title, allText, track.title, artist)
            if (foldDiacritics(user).trim() == foldDiacritics(artist).trim()) score += 45
            if (joined.contains("remix") && !tLow.contains("remix")) score -= 250
            if (joined.contains("slowed") || joined.contains("sped up") ||
                joined.contains("speed up") || joined.contains("reverb") ||
                joined.contains("nightcore") || joined.contains("pitched") ||
                joined.contains("8d") || joined.contains("mashup") ||
                joined.contains("instrumental") || joined.contains("karaoke") ||
                (joined.contains(" x ") && !tLow.contains(" x ")) ||
                (joined.contains("cover") && !tLow.contains("cover")) ||
                (joined.contains("live") && !tLow.contains("live"))
            ) score -= 250

            if (track.durationMs > 0 && durMs > 0) {
                val diff = abs(track.durationMs - durMs) / 1000L
                score += when {
                    diff <= 5 -> 80
                    diff <= 12 -> 40
                    diff > 20 -> -180
                    else -> -diff.coerceAtMost(100)
                }
            }
            if (score >= 210L && (best == null || score > best!!.score)) {
                val auth = item["track_authorization"].asStr().orEmpty()
                best = ScPick(score, durMs, auth, item)
            }
        }

        val pick = best ?: return null
        val transcodings = pick.item["media"].asObj()?.get("transcodings").asArr() ?: return null
        val encodedAuth = java.net.URLEncoder.encode(pick.auth, "UTF-8")

        val ordered = transcodings.mapNotNull { it.asObj() }
            .filter { (it["snipped"] as? JsonPrimitive)?.contentOrNull?.toBooleanStrictOrNull() != true }
            .sortedBy { t ->
                val fmt = t["format"].asObj()
                val mime = fmt?.get("mime_type").asStr().orEmpty()
                val proto = fmt?.get("protocol").asStr().orEmpty()
                val preset = t["preset"].asStr().orEmpty()
                when {
                    proto == "progressive" -> 0
                    mime.contains("mp4a.40.2") && preset.contains("160") -> 1
                    mime.contains("mp4a.40.2") -> 2
                    else -> 3
                }
            }

        val trackScId = (pick.item["id"] as? JsonPrimitive)?.contentOrNull ?: track.id.hashCode().toString()
        for (t in ordered) {
            val baseUrl = t["url"].asStr() ?: continue
            val proto = t["format"].asObj()?.get("protocol").asStr().orEmpty()
            val sep = if (baseUrl.contains("?")) "&" else "?"
            val reqUrl = "$baseUrl${sep}client_id=$cid&track_authorization=$encodedAuth"
            val streamUrl = runCatching {
                http.newCall(Request.Builder().url(reqUrl).header("User-Agent", WEB_UA).get().build()).execute().use { res ->
                    if (!res.isSuccessful) return@use null
                    json.parseToJsonElement(res.body?.string().orEmpty()).asObj()?.get("url").asStr()
                }
            }.getOrNull() ?: continue

            if (proto == "progressive") {
                val bytes = runCatching {
                    http.newCall(Request.Builder().url(streamUrl).header("User-Agent", WEB_UA).get().build()).execute().use { res ->
                        if (res.isSuccessful) res.body?.bytes() else null
                    }
                }.getOrNull()
                if (bytes != null && bytes.size > 100_000) {
                    val file = writeAudioCache("sc_$trackScId", bytes)
                    return CachedTrackAudio("", file, pick.durMs, false, resolvedArtists)
                }
            } else if (proto == "hls") {
                val m3u8 = runCatching {
                    http.newCall(Request.Builder().url(streamUrl).header("User-Agent", WEB_UA).get().build()).execute().use { res ->
                        if (res.isSuccessful) res.body?.string() else null
                    }
                }.getOrNull() ?: continue
                var initUrl: String? = null
                val mediaUrls = mutableListOf<String>()
                for (rawLine in m3u8.lines()) {
                    val l = rawLine.trim()
                    if (l.startsWith("#EXT-X-MAP:URI=\"")) {
                        initUrl = l.removePrefix("#EXT-X-MAP:URI=\"").substringBefore("\"")
                    } else if (l.isNotEmpty() && !l.startsWith("#")) {
                        mediaUrls.add(l)
                    }
                }
                if (mediaUrls.isEmpty() || mediaUrls.size > 200) continue

                fun fetchSeg(u: String): ByteArray? = runCatching {
                    http.newCall(Request.Builder().url(u).header("User-Agent", WEB_UA).get().build()).execute().use { r ->
                        if (r.isSuccessful) r.body?.bytes() else null
                    }
                }.getOrNull()

                val initBytes = if (initUrl != null) fetchSeg(initUrl) ?: continue else ByteArray(0)
                val segChunks = mutableListOf<ByteArray>()
                var ok = true
                for (seg in mediaUrls) {
                    val chunk = fetchSeg(seg)
                    if (chunk == null) {
                        ok = false
                        break
                    }
                    segChunks.add(chunk)
                }
                if (!ok) continue

                val bytes = if (initBytes.isNotEmpty()) {
                    assembleFmp4WithUnifiedSidx(initBytes, segChunks)
                } else {
                    val flat = java.io.ByteArrayOutputStream(segChunks.sumOf { it.size })
                    segChunks.forEach { flat.write(it) }
                    flat.toByteArray()
                }
                if (bytes.size > 100_000) {
                    val file = writeAudioCache("sc_$trackScId", bytes)
                    return CachedTrackAudio("", file, pick.durMs, false, resolvedArtists)
                }
            }
        }
        return null
    }

    suspend fun resolveTrackAudioToFile(
        track: ApiTrack,
        cachedVid: String?,
    ): Result<CachedTrackAudio> = withContext(Dispatchers.IO) {
        val tried = mutableSetOf<String>()
        var lastErr = "Could not resolve playable audio stream."
        var bestPartial: Triple<String, ResolvedAudio, ByteArray>? = null

        fun isShort(res: ResolvedAudio): Boolean {
            if (res.isPartialPreview) return true
            if (track.durationMs > 45_000L && res.durationMs > 0 && res.durationMs + 20_000L < track.durationMs) {
                return true
            }
            return false
        }

        suspend fun tryVid(vid: String): CachedTrackAudio? {
            if (!tried.add(vid)) return null
            // Reuse local complete cached file if still present & sizable
            val cacheFile = File(File(context.cacheDir, "loom_audio"), "$vid.m4a")
            if (cacheFile.exists() && cacheFile.length() > 300_000L) {
                cacheFile.setLastModified(System.currentTimeMillis())
                return CachedTrackAudio(vid, cacheFile, track.durationMs, false)
            }
            val result = resolveAndDownloadAudio(vid)
            result.fold(
                onSuccess = { (resolved, bytes) ->
                    if (!isShort(resolved)) {
                        val file = writeAudioCache(vid, bytes)
                        return CachedTrackAudio(vid, file, resolved.durationMs, false)
                    }
                    if (bestPartial == null || bytes.size > bestPartial!!.third.size) {
                        bestPartial = Triple(vid, resolved, bytes)
                    }
                },
                onFailure = { lastErr = it.message ?: lastErr },
            )
            return null
        }

        if (!cachedVid.isNullOrBlank()) {
            tryVid(cachedVid)?.let { return@withContext Result.success(it) }
        }

        val (ytmVids, webVids, ytmArtists) = findYouTubeVideoCandidatesTiered(track)

        // Tier 1: Official YouTube Music studio songs ONLY
        for (vid in ytmVids) {
            tryVid(vid)?.let {
                return@withContext Result.success(it.copy(resolvedArtists = ytmArtists))
            }
        }

        // Tier 2: SoundCloud official / clean 160 kbps AAC-LC studio track
        resolveSoundCloudFallback(track, ytmArtists)?.let {
            return@withContext Result.success(it)
        }

        // Tier 3: YouTube Web ONLY if neither YouTube Music nor SoundCloud succeeded
        for (vid in webVids) {
            tryVid(vid)?.let {
                return@withContext Result.success(it.copy(resolvedArtists = ytmArtists))
            }
        }

        bestPartial?.let { (vid, resolved, bytes) ->
            val file = writeAudioCache("${vid}_partial", bytes)
            return@withContext Result.success(
                CachedTrackAudio(vid, file, resolved.durationMs, true, ytmArtists)
            )
        }

        Result.failure(IllegalStateException(lastErr))
    }

    suspend fun downloadDirectUrlToFile(
        key: String,
        url: String,
        headers: Map<String, String>?,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val b = Request.Builder().url(url).get()
            headers?.forEach { (k, v) -> b.header(k, v) }
            http.newCall(b.build()).execute().use { res ->
                if (!res.isSuccessful) error("Direct stream HTTP ${res.code}")
                val bytes = res.body?.bytes() ?: error("Empty direct stream")
                if (bytes.size < 1024) error("Empty direct stream")
                writeAudioCache("srv_${key.hashCode()}", bytes)
            }
        }
    }

    // ─── YouTube Music Radio (Up Next / Similar Vibe) & Genres ──────────────

    private fun ytmClientContext() = buildJsonObject {
        put("client", buildJsonObject {
            put("clientName", "WEB_REMIX")
            put("clientVersion", "1.20250317.01.00")
            put("hl", "en")
            put("gl", "US")
        })
    }

    private fun postYtm(endpoint: String, payload: JsonObject): JsonElement? {
        return runCatching {
            val req = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/$endpoint?prettyPrint=false")
                .header("User-Agent", WEB_UA)
                .header("Origin", "https://music.youtube.com")
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@runCatching null
                json.parseToJsonElement(res.body?.string().orEmpty())
            }
        }.getOrNull()
    }

    private fun collectRadioItems(
        el: JsonElement,
        out: MutableList<Pair<String, ApiTrack>>,
        seen: MutableSet<String>,
    ) {
        when (el) {
            is JsonObject -> {
                val r = el["playlistPanelVideoRenderer"] as? JsonObject
                if (r != null) {
                    val vid = r["videoId"].asStr()
                    if (vid != null && vid.length == 11 && seen.add(vid)) {
                        val title = r["title"].asObj()?.get("runs").asArr()
                            ?.firstOrNull().asObj()?.get("text").asStr()?.trim().orEmpty()
                        val artistsList = extractArtistsFromRuns(
                            r["longBylineText"].asObj()?.get("runs").asArr()
                                ?: r["shortBylineText"].asObj()?.get("runs").asArr()
                        ).ifEmpty { listOf("Unknown artist") }
                        val dur = r["lengthText"].asObj()?.get("runs").asArr()
                            ?.firstOrNull().asObj()?.get("text").asStr()
                            ?.let(::parseDurationText) ?: 0L
                        val cover = r["thumbnail"].asObj()?.get("thumbnails").asArr()
                            ?.lastOrNull().asObj()?.get("url").asStr()
                            ?.let(::upgradeThumb)
                        if (title.isNotEmpty()) {
                            out.add(
                                vid to ApiTrack(
                                    id = "yt:$vid",
                                    title = title,
                                    artists = artistsList,
                                    album = null,
                                    durationMs = dur,
                                    coverUrl = cover,
                                )
                            )
                        }
                    }
                }
                el.values.forEach { collectRadioItems(it, out, seen) }
            }
            is JsonArray -> el.forEach { collectRadioItems(it, out, seen) }
            else -> {}
        }
    }

    suspend fun fetchRadioTracks(seedTrack: ApiTrack, limit: Int = 18): List<Pair<String, ApiTrack>> =
        withContext(Dispatchers.IO) {
            val seedVid = seedTrack.id.removePrefix("yt:").takeIf { seedTrack.id.startsWith("yt:") }
                ?: findYouTubeVideoCandidates(seedTrack).firstOrNull()
                ?: return@withContext emptyList()
            val payload = buildJsonObject {
                put("context", ytmClientContext())
                put("videoId", seedVid)
                put("playlistId", "RDAMVM$seedVid")
                put("isAudioOnly", true)
            }
            val root = postYtm("next", payload) ?: return@withContext emptyList()
            val out = mutableListOf<Pair<String, ApiTrack>>()
            val seen = mutableSetOf(seedVid)
            collectRadioItems(root, out, seen)
            out.take(limit)
        }

    suspend fun fetchGenreTracks(genreName: String, limit: Int = 20): List<Pair<String, ApiTrack>> =
        withContext(Dispatchers.IO) {
            val searchPayload = buildJsonObject {
                put("context", ytmClientContext())
                put("query", "$genreName hits playlist")
                put("params", "EgeKAQQoAEABagoQAxAEEAkQBRAK")
            }
            val searchRoot = postYtm("search", searchPayload)
            var playlistBrowseId: String? = null
            if (searchRoot != null) {
                val pls = mutableListOf<YtmPlaylistSummary>()
                collectPlaylistsFromSearch(searchRoot, pls, mutableSetOf())
                playlistBrowseId = pls.firstOrNull()?.browseId
            }
            if (playlistBrowseId != null) {
                val detail = fetchCollectionDetail(playlistBrowseId).getOrNull()
                if (detail != null && detail.tracks.isNotEmpty()) {
                    return@withContext detail.tracks.take(limit).map {
                        it.id.removePrefix("yt:") to it
                    }
                }
            }
            // Fallback: radio seeded from genre top song
            val fallbackSeed = ApiTrack("seed", "$genreName top song", listOf(genreName))
            fetchRadioTracks(fallbackSeed, limit)
        }

    // ─── Multi-Entity Search (Artists, Albums, Playlists) ───────────────────

    private fun extractThumbFromObj(obj: JsonObject): String? {
        val t1 = obj["thumbnail"].asObj()?.get("musicThumbnailRenderer").asObj()
            ?.get("thumbnail").asObj()?.get("thumbnails").asArr()
            ?.lastOrNull().asObj()?.get("url").asStr()
        val t2 = obj["thumbnailRenderer"].asObj()?.get("musicThumbnailRenderer").asObj()
            ?.get("thumbnail").asObj()?.get("thumbnails").asArr()
            ?.lastOrNull().asObj()?.get("url").asStr()
        return upgradeThumb(t1 ?: t2)
    }

    private fun extractBrowseIdFromNav(obj: JsonObject): String? {
        return obj["navigationEndpoint"].asObj()?.get("browseEndpoint").asObj()
            ?.get("browseId").asStr()
    }

    private fun extractFlexColText(renderer: JsonObject, colIdx: Int): String {
        val cols = renderer["flexColumns"].asArr() ?: return ""
        val col = cols.getOrNull(colIdx).asObj()
            ?.get("musicResponsiveListItemFlexColumnRenderer").asObj() ?: return ""
        val runs = col["text"].asObj()?.get("runs").asArr() ?: return ""
        return runs.mapNotNull { it.asObj()?.get("text").asStr() }.joinToString("")
    }

    private fun collectArtistsFromSearch(
        el: JsonElement,
        out: MutableList<YtmArtistSummary>,
        seen: MutableSet<String>,
    ) {
        when (el) {
            is JsonObject -> {
                val r = el["musicResponsiveListItemRenderer"] as? JsonObject
                if (r != null) {
                    val bid = extractBrowseIdFromNav(r)
                    if (bid != null && bid.startsWith("UC") && seen.add(bid)) {
                        val name = extractFlexColText(r, 0).trim()
                        val sub = extractFlexColText(r, 1).trim()
                        if (name.isNotEmpty()) {
                            out.add(YtmArtistSummary(bid, name, sub, extractThumbFromObj(r)))
                        }
                    }
                }
                el.values.forEach { collectArtistsFromSearch(it, out, seen) }
            }
            is JsonArray -> el.forEach { collectArtistsFromSearch(it, out, seen) }
            else -> {}
        }
    }

    private fun collectAlbumsFromSearch(
        el: JsonElement,
        out: MutableList<YtmAlbumSummary>,
        seen: MutableSet<String>,
    ) {
        when (el) {
            is JsonObject -> {
                val r = el["musicResponsiveListItemRenderer"] as? JsonObject
                if (r != null) {
                    val bid = extractBrowseIdFromNav(r)
                    if (bid != null && bid.startsWith("MPRE") && seen.add(bid)) {
                        val title = extractFlexColText(r, 0).trim()
                        val sub = extractFlexColText(r, 1).trim()
                        if (title.isNotEmpty()) {
                            out.add(
                                YtmAlbumSummary(
                                    browseId = bid,
                                    title = title,
                                    subtitle = sub,
                                    coverUrl = extractThumbFromObj(r),
                                    isSingle = sub.lowercase().contains("single") || sub.lowercase().contains("ep"),
                                )
                            )
                        }
                    }
                }
                el.values.forEach { collectAlbumsFromSearch(it, out, seen) }
            }
            is JsonArray -> el.forEach { collectAlbumsFromSearch(it, out, seen) }
            else -> {}
        }
    }

    private fun collectPlaylistsFromSearch(
        el: JsonElement,
        out: MutableList<YtmPlaylistSummary>,
        seen: MutableSet<String>,
    ) {
        when (el) {
            is JsonObject -> {
                val r = el["musicResponsiveListItemRenderer"] as? JsonObject
                if (r != null) {
                    val bid = extractBrowseIdFromNav(r)
                    if (bid != null && (bid.startsWith("VL") || bid.startsWith("PL") || bid.startsWith("RDCLAK")) && seen.add(bid)) {
                        val title = extractFlexColText(r, 0).trim()
                        val sub = extractFlexColText(r, 1).trim()
                        if (title.isNotEmpty()) {
                            out.add(YtmPlaylistSummary(bid, title, sub, extractThumbFromObj(r)))
                        }
                    }
                }
                el.values.forEach { collectPlaylistsFromSearch(it, out, seen) }
            }
            is JsonArray -> el.forEach { collectPlaylistsFromSearch(it, out, seen) }
            else -> {}
        }
    }

    suspend fun searchRichEntities(query: String): YtmSearchBundle = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext YtmSearchBundle()

        val artists = mutableListOf<YtmArtistSummary>()
        val albums = mutableListOf<YtmAlbumSummary>()
        val playlists = mutableListOf<YtmPlaylistSummary>()

        // Artists search
        postYtm(
            "search",
            buildJsonObject {
                put("context", ytmClientContext())
                put("query", q)
                put("params", "EgWKAQIgAWoKEAkQChADEAUQBA%3D%3D")
            },
        )?.let { collectArtistsFromSearch(it, artists, mutableSetOf()) }

        // Albums search
        postYtm(
            "search",
            buildJsonObject {
                put("context", ytmClientContext())
                put("query", q)
                put("params", "EgWKAQIYAWoKEAkQChADEAUQBA%3D%3D")
            },
        )?.let { collectAlbumsFromSearch(it, albums, mutableSetOf()) }

        // Community & Featured Playlists search
        postYtm(
            "search",
            buildJsonObject {
                put("context", ytmClientContext())
                put("query", q)
                put("params", "EgeKAQQoAEABagoQAxAEEAkQBRAK")
            },
        )?.let { collectPlaylistsFromSearch(it, playlists, mutableSetOf()) }

        YtmSearchBundle(
            artists = artists.take(10),
            albums = albums.take(12),
            playlists = playlists.take(10),
        )
    }

    private fun collectYtmSongsMeta(
        el: JsonElement,
        out: MutableList<Triple<String, List<String>, String>>,
        seen: MutableSet<String>,
    ) {
        when (el) {
            is JsonObject -> {
                val r = el["musicResponsiveListItemRenderer"].asObj()
                if (r != null) {
                    val vid = extractVideoId(r)
                    if (vid != null && seen.add(vid)) {
                        val cols = r["flexColumns"].asArr()
                        val title = cols?.getOrNull(0).asObj()
                            ?.get("musicResponsiveListItemFlexColumnRenderer").asObj()
                            ?.get("text").asObj()
                            ?.get("runs").asArr()
                            ?.firstOrNull().asObj()
                            ?.get("text").asStr().orEmpty().trim()
                        val artistRuns = cols?.getOrNull(1).asObj()
                            ?.get("musicResponsiveListItemFlexColumnRenderer").asObj()
                            ?.get("text").asObj()
                            ?.get("runs").asArr()
                        val artists = extractArtistsFromRuns(artistRuns)
                        if (title.isNotEmpty() && artists.isNotEmpty()) {
                            out.add(Triple(title, artists, vid))
                        }
                    }
                }
                el.values.forEach { collectYtmSongsMeta(it, out, seen) }
            }
            is JsonArray -> el.forEach { collectYtmSongsMeta(it, out, seen) }
            else -> {}
        }
    }

    suspend fun searchYtmSongsMeta(query: String): List<Triple<String, List<String>, String>> =
        withContext(Dispatchers.IO) {
            val q = query.trim()
            if (q.isEmpty()) return@withContext emptyList()
            val out = mutableListOf<Triple<String, List<String>, String>>()
            val seen = mutableSetOf<String>()
            postYtm(
                "search",
                buildJsonObject {
                    put("context", ytmClientContext())
                    put("query", q)
                    put("params", "EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D")
                },
            )?.let { collectYtmSongsMeta(it, out, seen) }
            out
        }

    private fun normalizeMatchTitle(s: String): String {
        val base = s.lowercase().substringBefore("(").substringBefore("[")
        return base.replace(Regex("[^\\p{L}\\p{N}\\s]"), "")
            .trim()
            .replace(Regex("\\s+"), " ")
    }

    fun enrichTracksFromYtm(
        tracks: List<ApiTrack>,
        ytmSongs: List<Triple<String, List<String>, String>>,
    ): List<ApiTrack> = tracks.map { track ->
        val parsed = extractFeatArtists(track.title, track.artists)
        var t = if (parsed.size > track.artists.size) track.copy(artists = parsed) else track
        val normT = normalizeMatchTitle(t.title)
        val primaryArtist = t.artists.firstOrNull()?.lowercase().orEmpty()
        if (normT.isNotEmpty() && primaryArtist.isNotEmpty()) {
            val match = ytmSongs.firstOrNull { (ytTitle, ytArtists, _) ->
                if (ytArtists.size <= t.artists.size) return@firstOrNull false
                val normY = normalizeMatchTitle(ytTitle)
                val titleOk = normY == normT ||
                    (normT.length >= 4 && (normY.contains(normT) || normT.contains(normY)))
                val artistOk = ytArtists.any { a ->
                    val al = a.lowercase()
                    al == primaryArtist || al.contains(primaryArtist) || primaryArtist.contains(al)
                }
                titleOk && artistOk
            }
            if (match != null) {
                t = t.copy(artists = match.second)
            }
        }
        t
    }

    // ─── Artist Detail Page & Album / Playlist Detail Page ──────────────────

    private fun parseListTrack(r: JsonObject, fallbackArtist: String?, fallbackCover: String?): ApiTrack? {
        val vid = extractVideoId(r) ?: return null
        val title = extractFlexColText(r, 0).trim().ifEmpty { return null }
        val col1 = extractFlexColText(r, 1).trim()
        val firstSegment = col1.split("•", "·")
            .map { it.trim() }
            .firstOrNull {
                it.isNotEmpty() && !it.contains("plays", true) && !it.contains("views", true) &&
                    !it.equals("Song", true) && !it.equals("Video", true) &&
                    parseDurationText(it) == null
            }
        val artists = firstSegment?.let(::splitArtistNames).orEmpty()
            .ifEmpty { listOfNotNull(fallbackArtist?.takeIf { it.isNotBlank() }) }
            .ifEmpty { listOf("Unknown artist") }
        val allTexts = mutableListOf<String>()
        collectRunsText(r, allTexts)
        var durMs = 0L
        for (t in allTexts) parseDurationText(t)?.let { durMs = it }
        val cover = extractThumbFromObj(r) ?: fallbackCover
        return ApiTrack("yt:$vid", title, artists, null, durMs, cover)
    }

    private fun collectTwoRowCards(
        el: JsonElement,
        albums: MutableList<YtmAlbumSummary>,
        singles: MutableList<YtmAlbumSummary>,
        playlists: MutableList<YtmPlaylistSummary>,
        related: MutableList<YtmArtistSummary>,
        seen: MutableSet<String>,
    ) {
        when (el) {
            is JsonObject -> {
                val r = el["musicTwoRowItemRenderer"] as? JsonObject
                if (r != null) {
                    val bid = extractBrowseIdFromNav(r)
                    if (bid != null && seen.add(bid)) {
                        val title = r["title"]?.jsonObject?.get("runs")?.jsonArray
                            ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                            ?.joinToString("")?.trim().orEmpty()
                        val sub = r["subtitle"]?.jsonObject?.get("runs")?.jsonArray
                            ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                            ?.joinToString("")?.trim().orEmpty()
                        val thumb = extractThumbFromObj(r)
                        if (title.isNotEmpty()) {
                            when {
                                bid.startsWith("UC") -> related.add(YtmArtistSummary(bid, title, sub, thumb))
                                bid.startsWith("MPRE") -> {
                                    val isSingle = sub.lowercase().contains("single") || sub.lowercase().contains("ep")
                                    val card = YtmAlbumSummary(bid, title, sub, thumb, isSingle)
                                    if (isSingle) singles.add(card) else albums.add(card)
                                }
                                bid.startsWith("VL") || bid.startsWith("PL") || bid.startsWith("RDCLAK") -> {
                                    playlists.add(YtmPlaylistSummary(bid, title, sub, thumb))
                                }
                            }
                        }
                    }
                }
                el.values.forEach { collectTwoRowCards(it, albums, singles, playlists, related, seen) }
            }
            is JsonArray -> el.forEach { collectTwoRowCards(it, albums, singles, playlists, related, seen) }
            else -> {}
        }
    }

    private fun collectTracksFromElement(
        el: JsonElement,
        fallbackArtist: String?,
        fallbackCover: String?,
        out: MutableList<ApiTrack>,
        seen: MutableSet<String>,
    ) {
        when (el) {
            is JsonObject -> {
                val r = el["musicResponsiveListItemRenderer"] as? JsonObject
                if (r != null) {
                    val track = parseListTrack(r, fallbackArtist, fallbackCover)
                    if (track != null && seen.add(track.id)) {
                        out.add(track)
                    }
                }
                el.values.forEach { collectTracksFromElement(it, fallbackArtist, fallbackCover, out, seen) }
            }
            is JsonArray -> el.forEach { collectTracksFromElement(it, fallbackArtist, fallbackCover, out, seen) }
            else -> {}
        }
    }

    suspend fun fetchArtistByName(name: String): Result<YtmArtistDetail> = withContext(Dispatchers.IO) {
        val bundle = searchRichEntities(name)
        val first = bundle.artists.firstOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Artist \"$name\" not found."))
        fetchArtistDetail(first.browseId)
    }

    suspend fun fetchArtistDetail(browseId: String): Result<YtmArtistDetail> = withContext(Dispatchers.IO) {
        runCatching {
            val root = postYtm(
                "browse",
                buildJsonObject {
                    put("context", ytmClientContext())
                    put("browseId", browseId)
                },
            )?.jsonObject ?: error("Could not load artist page.")

            val header = root["header"].asObj()?.get("musicImmersiveHeaderRenderer").asObj()
                ?: root["header"].asObj()?.get("musicVisualHeaderRenderer").asObj()
                ?: root["header"].asObj()?.values?.firstOrNull() as? JsonObject

            val name = header?.get("title").asObj()?.get("runs").asArr()
                ?.firstOrNull().asObj()?.get("text").asStr()?.trim()
                ?: "Artist"
            val desc = header?.get("description").asObj()?.get("runs").asArr()
                ?.mapNotNull { it.asObj()?.get("text").asStr() }
                ?.joinToString("")?.trim()?.takeIf { it.isNotEmpty() }
            val monthly = header?.get("monthlyListenerCount").asObj()?.get("runs").asArr()
                ?.mapNotNull { it.asObj()?.get("text").asStr() }
                ?.joinToString("")?.trim()?.takeIf { it.isNotEmpty() }
            val subs = header?.get("subscriptionButton").asObj()
                ?.get("subscribeButtonRenderer").asObj()
                ?.get("longSubscriberCountText").asObj()?.get("runs").asArr()
                ?.firstOrNull().asObj()?.get("text").asStr()
                ?: header?.get("subscriptionButton").asObj()
                    ?.get("subscribeButtonRenderer").asObj()
                    ?.get("shortSubscriberCountText").asObj()?.get("runs").asArr()
                    ?.firstOrNull().asObj()?.get("text").asStr()

            val rawThumb = header?.get("thumbnail").asObj()?.get("musicThumbnailRenderer").asObj()
                ?.get("thumbnail").asObj()?.get("thumbnails").asArr()
                ?.lastOrNull().asObj()?.get("url").asStr()

            val topSongs = mutableListOf<ApiTrack>()
            collectTracksFromElement(root, name, upgradeThumb(rawThumb), topSongs, mutableSetOf())

            val albums = mutableListOf<YtmAlbumSummary>()
            val singles = mutableListOf<YtmAlbumSummary>()
            val playlists = mutableListOf<YtmPlaylistSummary>()
            val related = mutableListOf<YtmArtistSummary>()
            collectTwoRowCards(root, albums, singles, playlists, related, mutableSetOf())

            YtmArtistDetail(
                browseId = browseId,
                name = name,
                description = desc,
                subscribers = subs,
                monthlyListeners = monthly,
                bannerUrl = upgradeBanner(rawThumb),
                avatarUrl = upgradeThumb(rawThumb),
                topSongs = topSongs.take(15),
                albums = albums.take(12),
                singles = singles.take(12),
                playlists = playlists.take(10),
                relatedArtists = related.take(10),
            )
        }
    }

    suspend fun fetchCollectionDetail(browseId: String): Result<YtmCollectionDetail> =
        withContext(Dispatchers.IO) {
            runCatching {
                val root = postYtm(
                    "browse",
                    buildJsonObject {
                        put("context", ytmClientContext())
                        put("browseId", browseId)
                    },
                )?.jsonObject ?: error("Could not load collection.")

                var headerObj: JsonObject? = null
                fun findHeader(el: JsonElement) {
                    if (headerObj != null) return
                    when (el) {
                        is JsonObject -> {
                            el["musicResponsiveHeaderRenderer"]?.let { headerObj = it.jsonObject; return }
                            el["musicDetailHeaderRenderer"]?.let { headerObj = it.jsonObject; return }
                            el.values.forEach(::findHeader)
                        }
                        is JsonArray -> el.forEach(::findHeader)
                        else -> {}
                    }
                }
                findHeader(root)

                val title = headerObj?.get("title")?.jsonObject?.get("runs")?.jsonArray
                    ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                    ?.joinToString("")?.trim()?.ifEmpty { "Collection" } ?: "Collection"
                val sub = headerObj?.get("subtitle")?.jsonObject?.get("runs")?.jsonArray
                    ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                    ?.joinToString("")?.trim().orEmpty()
                val secondSub = headerObj?.get("secondSubtitle")?.jsonObject?.get("runs")?.jsonArray
                    ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                    ?.joinToString("")?.trim().orEmpty()
                val fullSub = listOf(sub, secondSub).filter { it.isNotEmpty() }.joinToString(" • ")

                var artistName: String? = null
                var artistBid: String? = null
                val strapRuns = headerObj?.get("straplineTextOne")?.jsonObject?.get("runs")?.jsonArray
                    ?: headerObj?.get("subtitle")?.jsonObject?.get("runs")?.jsonArray
                strapRuns?.forEach { runEl ->
                    val run = runEl.jsonObject
                    val bid = run["navigationEndpoint"]?.jsonObject?.get("browseEndpoint")?.jsonObject
                        ?.get("browseId")?.jsonPrimitive?.contentOrNull
                    if (bid != null && bid.startsWith("UC") && artistBid == null) {
                        artistBid = bid
                        artistName = run["text"]?.jsonPrimitive?.contentOrNull?.trim()
                    }
                }
                if (artistName == null) {
                    artistName = strapRuns?.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull?.trim()
                }

                val cover = headerObj?.let(::extractThumbFromObj)
                val desc = headerObj?.get("description")?.jsonObject
                    ?.get("musicDescriptionShelfRenderer")?.jsonObject
                    ?.get("description")?.jsonObject?.get("runs")?.jsonArray
                    ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                    ?.joinToString("")?.trim()

                val tracks = mutableListOf<ApiTrack>()
                collectTracksFromElement(root, artistName, cover, tracks, mutableSetOf())

                YtmCollectionDetail(
                    browseId = browseId,
                    title = title,
                    subtitle = fullSub,
                    artistName = artistName,
                    artistBrowseId = artistBid,
                    coverUrl = cover,
                    description = desc,
                    tracks = tracks,
                )
            }
        }

    companion object {
        private const val YT_TV_CLIENT_ID =
            "861556708454-d6dlm3lh05idd8npek18k6be8ba3oc68.apps.googleusercontent.com"
        private const val YT_TV_CLIENT_SECRET = "SboVhoG9s0rNafixCSGGKXAT"
        private const val YT_OAUTH_SCOPE =
            "http://gdata.youtube.com https://www.googleapis.com/auth/youtube"

        private const val VISIONOS_VERSION = "1.02"
        private const val VISIONOS_UA =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15"

        private const val ANDROID_VR_VERSION = "1.65.10"
        private const val ANDROID_VR_UA =
            "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"

        private const val IOS_VERSION = "20.10.4"
        private const val IOS_UA =
            "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"

        private const val WEB_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
    }
}
