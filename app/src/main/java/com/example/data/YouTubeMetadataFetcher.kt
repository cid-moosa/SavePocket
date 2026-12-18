package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

data class YouTubeLinkInfo(
    val videoId: String,
    val canonicalUrl: String,
    val sourceBadge: String,
    val isPlaylist: Boolean = false
)

sealed interface YouTubeFetchResult {
    data class Success(val preview: MediaPreview) : YouTubeFetchResult
    data object Unavailable : YouTubeFetchResult
    data object NetworkError : YouTubeFetchResult
}

sealed interface MediaPreviewFetchResult {
    data class Success(val preview: MediaPreview) : MediaPreviewFetchResult
    data class AuthOrExtractorNeeded(
        val url: String,
        val platformLabel: String,
        val httpCode: Int? = null
    ) : MediaPreviewFetchResult

    data object Unavailable : MediaPreviewFetchResult
    data object NetworkError : MediaPreviewFetchResult
}

data class ParsedMediaLink(
    val normalizedUrl: String,
    val platformLabel: String,
    val isYouTube: Boolean,
    val isPlaylist: Boolean,
    val videoId: String? = null
)

object MediaLinkParser {
    private val VIDEO_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")
    private val URL_CANDIDATE_REGEX = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)
    private val EXPLICIT_SCHEME_REGEX = Regex("""^[a-zA-Z][a-zA-Z0-9+.-]*:.*""")
    private val BARE_DOMAIN_REGEX = Regex(
        """^[a-zA-Z0-9-]+(\.[a-zA-Z0-9-]+)+(:[0-9]{1,5})?(/[^\s]*)?$"""
    )
    private val IPV4_REGEX = Regex("""^(\d{1,3}\.){3}\d{1,3}$""")
    private val DIRECT_MEDIA_EXTENSIONS = setOf(
        "mp4", "mkv", "webm", "mov", "m4v", "avi", "flv", "ts",
        "mp3", "m4a", "opus", "ogg", "flac", "wav", "aac", "m3u8", "mpd"
    )
    private val YOUTUBE_HOSTS = setOf(
        "youtu.be",
        "youtube.com",
        "www.youtube.com",
        "m.youtube.com",
        "music.youtube.com"
    )

    fun extractUrl(rawText: String?): String? {
        val trimmed = rawText?.trim().orEmpty()
        if (trimmed.isBlank()) return null

        val direct = validate(trimmed)
        if (direct is UrlValidationState.Valid) {
            return direct.normalizedUrl
        }

        val candidates = URL_CANDIDATE_REGEX.findAll(trimmed).map { it.value }
        for (candidate in candidates) {
            val cleaned = stripTrailingPunctuation(candidate)
            val result = validate(cleaned)
            if (result is UrlValidationState.Valid) {
                return result.normalizedUrl
            }
        }
        return null
    }

    fun parse(rawInput: String?): ParsedMediaLink? {
        val trimmed = rawInput?.trim().orEmpty()
        if (trimmed.isBlank()) return null

        val validation = validate(trimmed)
        if (validation !is UrlValidationState.Valid) return null

        val httpUrl = validation.normalizedUrl.toHttpUrlOrNull() ?: return null
        val host = httpUrl.host.lowercase(Locale.US)
        val isYouTube = host in YOUTUBE_HOSTS
        val videoId = if (isYouTube) extractYouTubeVideoId(httpUrl)?.first else null

        return ParsedMediaLink(
            normalizedUrl = validation.normalizedUrl,
            platformLabel = validation.platformLabel,
            isYouTube = isYouTube,
            isPlaylist = validation.isPlaylist,
            videoId = videoId
        )
    }

    fun validate(rawInput: String?): UrlValidationState {
        val trimmed = rawInput?.trim().orEmpty()
        if (trimmed.isBlank()) return UrlValidationState.Empty

        if (trimmed.any { it.isWhitespace() }) {
            val candidates = URL_CANDIDATE_REGEX.findAll(trimmed).map { it.value }
            for (candidate in candidates) {
                val cleaned = stripTrailingPunctuation(candidate)
                val nested = validateSingleCandidate(cleaned)
                if (nested is UrlValidationState.Valid) return nested
            }
            return UrlValidationState.Invalid("Enter a valid video or audio link")
        }

        return validateSingleCandidate(stripTrailingPunctuation(trimmed))
    }

    private fun validateSingleCandidate(candidate: String): UrlValidationState {
        if (candidate.isBlank()) return UrlValidationState.Empty

        val normalizedInput = when {
            candidate.startsWith("http://", ignoreCase = true) ||
                candidate.startsWith("https://", ignoreCase = true) -> candidate
            EXPLICIT_SCHEME_REGEX.matches(candidate) ->
                return UrlValidationState.Invalid("Only http and https links are supported")
            BARE_DOMAIN_REGEX.matches(candidate) -> "https://$candidate"
            else -> return UrlValidationState.Invalid("Enter a valid link starting with https://")
        }

        val httpUrl = normalizedInput.toHttpUrlOrNull()
            ?: return UrlValidationState.Invalid("Malformed link")

        val host = httpUrl.host.lowercase(Locale.US)
        if (!isValidHost(host)) {
            return UrlValidationState.Invalid("Invalid website host")
        }

        if (host in YOUTUBE_HOSTS) {
            return validateYouTubeUrl(httpUrl, host)
        }

        val isPlaylist = isLikelyPlaylist(host, httpUrl)
        val platformLabel = detectPlatformLabel(host, httpUrl, isPlaylist)
        return UrlValidationState.Valid(
            normalizedUrl = httpUrl.toString(),
            platformLabel = platformLabel,
            isPlaylist = isPlaylist
        )
    }

    private fun validateYouTubeUrl(httpUrl: HttpUrl, host: String): UrlValidationState {
        val segments = httpUrl.pathSegments.filter { it.isNotEmpty() }
        val firstSegment = segments.firstOrNull()?.lowercase(Locale.US)
        val listParam = httpUrl.queryParameter("list")?.takeIf { it.isNotBlank() }

        if (firstSegment == "watch") {
            val rawVideoId = httpUrl.queryParameter("v")
            if (rawVideoId == null && listParam != null) {
                val playlistUrl = buildYouTubePlaylistUrl(listParam)
                return UrlValidationState.Valid(
                    normalizedUrl = playlistUrl,
                    platformLabel = "YouTube Playlist",
                    isPlaylist = true
                )
            }
            val validId = rawVideoId?.takeIf { VIDEO_ID_REGEX.matches(it) }
                ?: return UrlValidationState.Invalid("YouTube link is missing a valid video ID")
            val normalizedUrl = buildCanonicalYouTubeWatchUrl(validId, httpUrl)
            val platform = if (host == "music.youtube.com") "YouTube Music" else "YouTube"
            return UrlValidationState.Valid(
                normalizedUrl = normalizedUrl,
                platformLabel = platform,
                isPlaylist = listParam != null
            )
        }

        if (firstSegment == "playlist") {
            if (listParam == null) {
                return UrlValidationState.Invalid("YouTube playlist link is missing a list ID")
            }
            return UrlValidationState.Valid(
                normalizedUrl = buildYouTubePlaylistUrl(listParam),
                platformLabel = "YouTube Playlist",
                isPlaylist = true
            )
        }

        val extracted = extractYouTubeVideoId(httpUrl)
        if (extracted != null) {
            val (validId, badge) = extracted
            val normalizedUrl = buildCanonicalYouTubeWatchUrl(validId, httpUrl)
            return UrlValidationState.Valid(
                normalizedUrl = normalizedUrl,
                platformLabel = badge,
                isPlaylist = listParam != null
            )
        }

        if (host == "youtu.be") {
            return UrlValidationState.Invalid("YouTube short link is missing a valid video ID")
        }

        // Channel, handle (@user), or other YouTube pages supported by yt-dlp
        if (segments.isNotEmpty()) {
            val platform = if (host == "music.youtube.com") "YouTube Music" else "YouTube"
            return UrlValidationState.Valid(
                normalizedUrl = httpUrl.toString(),
                platformLabel = platform,
                isPlaylist = listParam != null
            )
        }

        return UrlValidationState.Invalid("YouTube link is missing a video or playlist")
    }

    internal fun extractYouTubeVideoId(httpUrl: HttpUrl): Pair<String, String>? {
        val host = httpUrl.host.lowercase(Locale.US)
        val segments = httpUrl.pathSegments.filter { it.isNotEmpty() }
        val isMusic = host == "music.youtube.com"

        val candidateId: String?
        val badge: String

        when (host) {
            "youtu.be" -> {
                candidateId = segments.firstOrNull()
                badge = "YouTube"
            }
            "youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com" -> {
                val first = segments.firstOrNull()?.lowercase(Locale.US)
                when {
                    segments.isEmpty() || first == "watch" -> {
                        candidateId = httpUrl.queryParameter("v")
                        badge = if (isMusic) "YouTube Music" else "YouTube"
                    }
                    first == "shorts" && segments.size >= 2 -> {
                        candidateId = segments[1]
                        badge = "Shorts"
                    }
                    first == "live" && segments.size >= 2 -> {
                        candidateId = segments[1]
                        badge = "YouTube Live"
                    }
                    (first == "embed" || first == "v") && segments.size >= 2 -> {
                        candidateId = segments[1]
                        badge = if (isMusic) "YouTube Music" else "YouTube"
                    }
                    else -> {
                        candidateId = null
                        badge = "YouTube"
                    }
                }
            }
            else -> return null
        }

        val validId = candidateId?.takeIf { VIDEO_ID_REGEX.matches(it) } ?: return null
        return validId to badge
    }

    internal fun buildCanonicalYouTubeWatchUrl(videoId: String, sourceUrl: HttpUrl): String {
        val builder = HttpUrl.Builder()
            .scheme("https")
            .host("www.youtube.com")
            .addPathSegment("watch")
            .addQueryParameter("v", videoId)

        sourceUrl.queryParameter("list")?.takeIf { it.isNotBlank() }?.let {
            builder.addQueryParameter("list", it)
        }
        sourceUrl.queryParameter("index")?.takeIf { it.isNotBlank() }?.let {
            builder.addQueryParameter("index", it)
        }
        val timeParam = sourceUrl.queryParameter("t")?.takeIf { it.isNotBlank() }
            ?: sourceUrl.queryParameter("start")?.takeIf { it.isNotBlank() }
        if (timeParam != null) {
            builder.addQueryParameter("t", timeParam)
        }
        return builder.build().toString()
    }

    private fun buildYouTubePlaylistUrl(listId: String): String {
        return HttpUrl.Builder()
            .scheme("https")
            .host("www.youtube.com")
            .addPathSegment("playlist")
            .addQueryParameter("list", listId)
            .build()
            .toString()
    }

    private fun isLikelyPlaylist(host: String, httpUrl: HttpUrl): Boolean {
        if (!httpUrl.queryParameter("list").isNullOrBlank()) return true
        val segments = httpUrl.pathSegments.map { it.lowercase(Locale.US) }
        return when {
            host.endsWith("soundcloud.com") -> "sets" in segments
            host.endsWith("vimeo.com") -> "showcase" in segments || "album" in segments
            else -> "playlist" in segments
        }
    }

    private fun detectPlatformLabel(host: String, httpUrl: HttpUrl, isPlaylist: Boolean): String {
        val bareHost = host.removePrefix("www.").removePrefix("m.").removePrefix("mobile.")
        return when {
            bareHost == "instagram.com" || bareHost == "instagr.am" -> "Instagram"
            bareHost == "tiktok.com" || bareHost == "vm.tiktok.com" || bareHost == "vt.tiktok.com" -> "TikTok"
            bareHost == "x.com" || bareHost == "twitter.com" -> "X"
            bareHost == "vimeo.com" || bareHost == "player.vimeo.com" -> "Vimeo"
            bareHost == "soundcloud.com" || bareHost == "on.soundcloud.com" ->
                if (isPlaylist) "SoundCloud Set" else "SoundCloud"
            bareHost == "reddit.com" || bareHost == "old.reddit.com" || bareHost == "v.redd.it" -> "Reddit"
            bareHost == "twitch.tv" || bareHost == "clips.twitch.tv" -> "Twitch"
            bareHost == "facebook.com" || bareHost == "fb.watch" -> "Facebook"
            bareHost == "dailymotion.com" || bareHost == "dai.ly" -> "Dailymotion"
            bareHost == "bilibili.com" || bareHost == "b23.tv" -> "Bilibili"
            isDirectMediaUrl(httpUrl) -> "Direct Media"
            else -> bareHost
        }
    }

    private fun isDirectMediaUrl(httpUrl: HttpUrl): Boolean {
        val lastSegment = httpUrl.pathSegments.lastOrNull()?.lowercase(Locale.US).orEmpty()
        val ext = lastSegment.substringAfterLast('.', "")
        return ext in DIRECT_MEDIA_EXTENSIONS
    }

    private fun isValidHost(host: String): Boolean {
        if (host.isBlank()) return false
        if (IPV4_REGEX.matches(host)) {
            return host.split('.').all { part -> part.toIntOrNull()?.let { it in 0..255 } == true }
        }
        if (host.startsWith('.') || host.endsWith('.') || host.contains("..")) return false
        if (!host.contains('.')) return false
        val tld = host.substringAfterLast('.')
        return tld.length >= 2 && tld.all { it.isLetterOrDigit() || it == '-' }
    }

    internal fun stripTrailingPunctuation(raw: String): String {
        var result = raw.trim()
        while (result.isNotEmpty()) {
            val last = result.last()
            val shouldStrip = when (last) {
                '.', ',', ';', '!', ']', '>', '"', '\'' -> true
                ')' -> result.count { it == ')' } > result.count { it == '(' }
                else -> false
            }
            if (!shouldStrip) break
            result = result.dropLast(1)
        }
        return result
    }
}

class YouTubeMetadataFetcher(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()
) {
    suspend fun fetchMetadata(link: YouTubeLinkInfo): YouTubeFetchResult {
        val parsed = ParsedMediaLink(
            normalizedUrl = link.canonicalUrl,
            platformLabel = link.sourceBadge,
            isYouTube = true,
            isPlaylist = link.isPlaylist,
            videoId = link.videoId
        )
        return when (val result = fetchPreview(parsed)) {
            is MediaPreviewFetchResult.Success -> YouTubeFetchResult.Success(result.preview)
            is MediaPreviewFetchResult.AuthOrExtractorNeeded,
            MediaPreviewFetchResult.Unavailable -> YouTubeFetchResult.Unavailable
            MediaPreviewFetchResult.NetworkError -> YouTubeFetchResult.NetworkError
        }
    }

    suspend fun fetchPreview(rawInput: String): MediaPreviewFetchResult {
        val parsed = MediaLinkParser.parse(rawInput)
            ?: return MediaPreviewFetchResult.Unavailable
        return fetchPreview(parsed)
    }

    suspend fun fetchPreview(link: ParsedMediaLink): MediaPreviewFetchResult =
        withContext(Dispatchers.IO) {
            val videoId = link.videoId
            if (!link.isYouTube || videoId.isNullOrBlank()) {
                return@withContext MediaPreviewFetchResult.AuthOrExtractorNeeded(
                    url = link.normalizedUrl,
                    platformLabel = link.platformLabel
                )
            }

            // Query oEmbed using the clean video watch URL for reliability while preserving
            // full query params (&list=, &index=, &t=) on MediaPreview.url.
            val oEmbedTarget = "https://www.youtube.com/watch?v=$videoId"
            val encodedTarget = URLEncoder.encode(oEmbedTarget, "UTF-8")
            val oEmbedUrl = "https://www.youtube.com/oembed?url=$encodedTarget&format=json"

            val request = Request.Builder()
                .url(oEmbedUrl)
                .header("Accept", "application/json")
                .header("User-Agent", "SavePocket/2.4 Android")
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext when (response.code) {
                            401, 403 -> MediaPreviewFetchResult.AuthOrExtractorNeeded(
                                url = link.normalizedUrl,
                                platformLabel = link.platformLabel,
                                httpCode = response.code
                            )
                            400, 404 -> MediaPreviewFetchResult.Unavailable
                            else -> MediaPreviewFetchResult.NetworkError
                        }
                    }

                    val body = response.body?.string().orEmpty()
                    if (body.isBlank()) {
                        return@withContext MediaPreviewFetchResult.Unavailable
                    }

                    val fields = parseJsonStringFields(body)
                        ?: return@withContext MediaPreviewFetchResult.Unavailable
                    val title = fields["title"]?.trim().orEmpty()
                    if (title.isEmpty()) {
                        return@withContext MediaPreviewFetchResult.Unavailable
                    }
                    val channel = fields["author_name"]?.trim()?.ifEmpty { link.platformLabel }
                        ?: link.platformLabel
                    val rawThumbnail = fields["thumbnail_url"]?.trim().orEmpty()
                    val thumbnailUrl = rawThumbnail.ifEmpty {
                        "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
                    }

                    MediaPreviewFetchResult.Success(
                        MediaPreview(
                            url = link.normalizedUrl,
                            title = title,
                            channel = channel,
                            duration = link.platformLabel,
                            thumbnailUrl = thumbnailUrl,
                            platform = link.platformLabel,
                            isPlaylist = link.isPlaylist
                        )
                    )
                }
            } catch (_: IOException) {
                MediaPreviewFetchResult.NetworkError
            } catch (_: Exception) {
                MediaPreviewFetchResult.Unavailable
            }
        }

    companion object {
        fun extractYouTubeUrl(rawText: String?): String? {
            val trimmed = rawText?.trim().orEmpty()
            if (trimmed.isBlank()) return null

            parseYouTubeLink(trimmed)?.let { return it.canonicalUrl }

            val extracted = MediaLinkParser.extractUrl(trimmed) ?: return null
            return parseYouTubeLink(extracted)?.canonicalUrl
        }

        fun parseYouTubeLink(rawInput: String?): YouTubeLinkInfo? {
            val trimmed = rawInput?.trim().orEmpty()
            if (trimmed.isBlank() || trimmed.any { it.isWhitespace() }) return null

            val validation = MediaLinkParser.validate(trimmed)
            if (validation !is UrlValidationState.Valid) return null

            val httpUrl = validation.normalizedUrl.toHttpUrlOrNull() ?: return null
            val (validId, badge) = MediaLinkParser.extractYouTubeVideoId(httpUrl) ?: return null

            return YouTubeLinkInfo(
                videoId = validId,
                canonicalUrl = MediaLinkParser.buildCanonicalYouTubeWatchUrl(validId, httpUrl),
                sourceBadge = badge,
                isPlaylist = validation.isPlaylist
            )
        }
    }
}

private fun parseJsonStringFields(jsonBody: String): Map<String, String>? {
    val trimmed = jsonBody.trim()
    if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) return null
    val result = mutableMapOf<String, String>()
    var idx = 1
    val len = trimmed.length

    fun skipWhitespace() {
        while (idx < len && trimmed[idx].isWhitespace()) idx++
    }

    fun readString(): String? {
        if (idx >= len || trimmed[idx] != '"') return null
        idx++
        val sb = StringBuilder()
        while (idx < len) {
            val ch = trimmed[idx++]
            when (ch) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (idx >= len) return null
                    when (val esc = trimmed[idx++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (idx + 4 > len) return null
                            val code = trimmed.substring(idx, idx + 4).toIntOrNull(16) ?: return null
                            sb.append(code.toChar())
                            idx += 4
                        }
                        else -> sb.append(esc)
                    }
                }
                else -> sb.append(ch)
            }
        }
        return null
    }

    fun skipValue() {
        skipWhitespace()
        if (idx >= len) return
        when (trimmed[idx]) {
            '"' -> readString()
            '{' -> {
                var depth = 0
                while (idx < len) {
                    when (trimmed[idx]) {
                        '"' -> readString()
                        '{' -> { depth++; idx++ }
                        '}' -> { depth--; idx++; if (depth <= 0) return }
                        else -> idx++
                    }
                }
            }
            '[' -> {
                var depth = 0
                while (idx < len) {
                    when (trimmed[idx]) {
                        '"' -> readString()
                        '[' -> { depth++; idx++ }
                        ']' -> { depth--; idx++; if (depth <= 0) return }
                        else -> idx++
                    }
                }
            }
            else -> {
                while (idx < len && trimmed[idx] !in charArrayOf(',', '}')) idx++
            }
        }
    }

    while (idx < len) {
        skipWhitespace()
        if (idx < len && trimmed[idx] == '}') break
        if (idx < len && trimmed[idx] == ',') { idx++; continue }
        val key = readString() ?: return null
        skipWhitespace()
        if (idx >= len || trimmed[idx] != ':') return null
        idx++
        skipWhitespace()
        if (idx < len && trimmed[idx] == '"') {
            val value = readString() ?: return null
            result[key] = value
        } else {
            skipValue()
        }
    }
    return result
}
