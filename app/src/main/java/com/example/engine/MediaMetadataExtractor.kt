package com.example.engine

import android.content.Context
import com.example.data.DownloadFormat
import com.example.data.MediaCatalog
import com.example.data.MediaLinkParser
import com.example.data.MediaPreview
import com.example.data.MediaPreviewFetchResult
import com.example.data.ParsedMediaLink
import com.example.data.PreviewErrorReason
import com.example.data.PreviewUiState
import com.example.data.UrlValidationState
import com.example.data.YouTubeMetadataFetcher
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.mapper.VideoFormat
import com.yausername.youtubedl_android.mapper.VideoInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale

class MediaMetadataExtractor(
    private val context: Context,
    private val cookieSyncManager: CookieSyncManager,
    private val youTubeMetadataFetcher: YouTubeMetadataFetcher = YouTubeMetadataFetcher()
) {
    private val appContext = context.applicationContext

    suspend fun extractPreview(
        rawInput: String,
        useBrowserCookies: Boolean = false
    ): PreviewUiState = withContext(Dispatchers.IO) {
        when (val validation = MediaLinkParser.validate(rawInput)) {
            UrlValidationState.Empty -> return@withContext PreviewUiState.Idle
            is UrlValidationState.Invalid -> {
                return@withContext PreviewUiState.Error(
                    reason = PreviewErrorReason.INVALID_URL,
                    message = validation.reason
                )
            }
            is UrlValidationState.Valid -> Unit
        }

        val parsed = MediaLinkParser.parse(rawInput)
            ?: return@withContext PreviewUiState.Error(
                reason = PreviewErrorReason.INVALID_URL,
                message = "Enter a valid video or audio link"
            )

        if (!EngineInitializer.isNetworkAvailable(appContext)) {
            return@withContext PreviewUiState.Error(
                reason = PreviewErrorReason.OFFLINE,
                message = "No active internet connection"
            )
        }

        // Fast path for standard non-playlist YouTube links when cookies aren't explicitly forced
        var fastPreview: MediaPreview? = null
        if (parsed.isYouTube && !parsed.videoId.isNullOrBlank() && !parsed.isPlaylist && !useBrowserCookies) {
            when (val oEmbed = youTubeMetadataFetcher.fetchPreview(parsed)) {
                is MediaPreviewFetchResult.Success -> {
                    fastPreview = oEmbed.preview
                }
                is MediaPreviewFetchResult.AuthOrExtractorNeeded -> Unit
                MediaPreviewFetchResult.NetworkError -> {
                    return@withContext PreviewUiState.Error(
                        reason = PreviewErrorReason.OFFLINE,
                        message = "Couldn't reach media host"
                    )
                }
                MediaPreviewFetchResult.Unavailable -> Unit
            }
        }

        // Enrich with full yt-dlp VideoInfo (duration, playlist count, format sizes),
        // or perform full extraction for non-YouTube / protected links.
        val ytDlpResult = extractViaYtDlp(parsed, useBrowserCookies)
        if (ytDlpResult is PreviewUiState.Success) {
            return@withContext ytDlpResult
        }
        if (fastPreview != null) {
            return@withContext PreviewUiState.Success(fastPreview)
        }
        ytDlpResult
    }

    /**
     * Emits fast oEmbed preview immediately when available, then emits enriched
     * yt-dlp metadata (duration + format size estimates) without blocking the UI.
     */
    fun extractPreviewFlow(
        rawInput: String,
        useBrowserCookies: Boolean = false
    ): Flow<PreviewUiState> = flow {
        when (val validation = MediaLinkParser.validate(rawInput)) {
            UrlValidationState.Empty -> {
                emit(PreviewUiState.Idle)
                return@flow
            }
            is UrlValidationState.Invalid -> {
                emit(PreviewUiState.Error(PreviewErrorReason.INVALID_URL, validation.reason))
                return@flow
            }
            is UrlValidationState.Valid -> Unit
        }

        val parsed = MediaLinkParser.parse(rawInput)
        if (parsed == null) {
            emit(PreviewUiState.Error(PreviewErrorReason.INVALID_URL, "Enter a valid video or audio link"))
            return@flow
        }

        if (!EngineInitializer.isNetworkAvailable(appContext)) {
            emit(PreviewUiState.Error(PreviewErrorReason.OFFLINE, "No active internet connection"))
            return@flow
        }

        emit(PreviewUiState.Loading)

        var emittedFastSuccess = false
        if (parsed.isYouTube && !parsed.videoId.isNullOrBlank() && !parsed.isPlaylist && !useBrowserCookies) {
            when (val oEmbed = youTubeMetadataFetcher.fetchPreview(parsed)) {
                is MediaPreviewFetchResult.Success -> {
                    emit(PreviewUiState.Success(oEmbed.preview))
                    emittedFastSuccess = true
                }
                MediaPreviewFetchResult.NetworkError -> {
                    emit(PreviewUiState.Error(PreviewErrorReason.OFFLINE, "Couldn't reach media host"))
                    return@flow
                }
                is MediaPreviewFetchResult.AuthOrExtractorNeeded,
                MediaPreviewFetchResult.Unavailable -> Unit
            }
        }

        val ytDlpState = extractViaYtDlp(parsed, useBrowserCookies)
        if (ytDlpState is PreviewUiState.Success) {
            emit(ytDlpState)
        } else if (!emittedFastSuccess) {
            emit(ytDlpState)
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun extractViaYtDlp(
        parsed: ParsedMediaLink,
        useBrowserCookies: Boolean
    ): PreviewUiState {
        if (!EngineInitializer.ensureInitialized(appContext)) {
            return PreviewUiState.Error(
                reason = PreviewErrorReason.UNAVAILABLE,
                message = "Download engine is still initializing"
            )
        }

        val cookiesPath = if (useBrowserCookies) {
            cookieSyncManager.getCookiesFilePathIfValid(parsed.normalizedUrl)
        } else {
            null
        }

        // First attempt
        val firstAttempt = runYtDlpExtraction(
            parsed = parsed,
            cookiesPath = cookiesPath,
            useYoutubeClientFallback = false
        )
        if (firstAttempt is PreviewUiState.Success) return firstAttempt

        // Retry with Android/web player client fallback on YouTube if needed
        if (parsed.isYouTube && firstAttempt is PreviewUiState.Error &&
            firstAttempt.reason != PreviewErrorReason.OFFLINE
        ) {
            val existingCookies = cookiesPath ?: cookieSyncManager.getCookiesFilePathIfValid(parsed.normalizedUrl)
            val fallbackAttempt = runYtDlpExtraction(
                parsed = parsed,
                cookiesPath = existingCookies,
                useYoutubeClientFallback = true
            )
            if (fallbackAttempt is PreviewUiState.Success) return fallbackAttempt
            if (fallbackAttempt is PreviewUiState.Error &&
                fallbackAttempt.reason == PreviewErrorReason.AUTH_REQUIRED
            ) {
                return fallbackAttempt
            }
        }

        // If auth failed and we didn't try existing cookies yet, try once with synced WebView cookies
        if (firstAttempt is PreviewUiState.Error &&
            firstAttempt.reason == PreviewErrorReason.AUTH_REQUIRED &&
            cookiesPath == null
        ) {
            val availableCookies = cookieSyncManager.getCookiesFilePathIfValid(parsed.normalizedUrl)
            if (availableCookies != null) {
                val cookieAttempt = runYtDlpExtraction(
                    parsed = parsed,
                    cookiesPath = availableCookies,
                    useYoutubeClientFallback = parsed.isYouTube
                )
                if (cookieAttempt is PreviewUiState.Success) return cookieAttempt
                return cookieAttempt
            }
        }

        return firstAttempt
    }

    private fun runYtDlpExtraction(
        parsed: ParsedMediaLink,
        cookiesPath: String?,
        useYoutubeClientFallback: Boolean
    ): PreviewUiState {
        return try {
            if (parsed.isPlaylist) {
                extractPlaylistPreview(parsed, cookiesPath, useYoutubeClientFallback)
            } else {
                extractSingleVideoPreview(parsed, cookiesPath, useYoutubeClientFallback)
            }
        } catch (t: Throwable) {
            classifyExtractionError(t)
        }
    }

    private fun extractSingleVideoPreview(
        parsed: ParsedMediaLink,
        cookiesPath: String?,
        useYoutubeClientFallback: Boolean
    ): PreviewUiState {
        val request = YoutubeDLRequest(parsed.normalizedUrl).apply {
            addOption("--no-playlist")
            addOption("--geo-bypass")
            addOption("--no-warnings")
            if (!cookiesPath.isNullOrBlank()) {
                addOption("--cookies", cookiesPath)
            }
            if (useYoutubeClientFallback) {
                addOption("--extractor-args", "youtube:player_client=android,web")
            }
        }

        val info = YoutubeDL.getInstance().getInfo(request)
        val preview = mapVideoInfoToPreview(parsed, info)
        return PreviewUiState.Success(preview)
    }

    private fun extractPlaylistPreview(
        parsed: ParsedMediaLink,
        cookiesPath: String?,
        useYoutubeClientFallback: Boolean
    ): PreviewUiState {
        val request = YoutubeDLRequest(parsed.normalizedUrl).apply {
            addOption("--dump-single-json")
            addOption("--flat-playlist")
            addOption("--yes-playlist")
            addOption("--geo-bypass")
            addOption("--no-warnings")
            if (!cookiesPath.isNullOrBlank()) {
                addOption("--cookies", cookiesPath)
            }
            if (useYoutubeClientFallback) {
                addOption("--extractor-args", "youtube:player_client=android,web")
            }
        }

        val response = YoutubeDL.getInstance().execute(request)
        val rawJson = response.out.trim()
        if (rawJson.isBlank()) {
            return PreviewUiState.Error(PreviewErrorReason.UNAVAILABLE, "No playlist metadata returned")
        }

        val json = JSONObject(rawJson)
        val entries = json.optJSONArray("entries")
        val entryCount = json.optInt("playlist_count", 0)
            .takeIf { it > 0 }
            ?: entries?.length()?.takeIf { it > 0 }
        val firstEntry = entries?.optJSONObject(0)

        val title = json.optString("title").takeIf { it.isNotBlank() }
            ?: firstEntry?.optString("title")?.takeIf { it.isNotBlank() }
            ?: "Playlist"
        val channel = json.optString("uploader").takeIf { it.isNotBlank() }
            ?: json.optString("channel").takeIf { it.isNotBlank() }
            ?: firstEntry?.optString("uploader")?.takeIf { it.isNotBlank() }
            ?: parsed.platformLabel
        val durationSec = firstEntry?.optInt("duration", 0)?.coerceAtLeast(0) ?: 0
        val thumb = extractBestJsonThumbnail(json)
            ?: firstEntry?.let { extractBestJsonThumbnail(it) }
            .orEmpty()

        val durationLabel = when {
            entryCount != null && entryCount > 0 -> "$entryCount videos"
            durationSec > 0 -> formatDuration(durationSec)
            else -> parsed.platformLabel
        }

        return PreviewUiState.Success(
            MediaPreview(
                url = parsed.normalizedUrl,
                title = title,
                channel = channel,
                duration = durationLabel,
                thumbnailUrl = thumb,
                durationSeconds = durationSec,
                platform = parsed.platformLabel,
                isPlaylist = true,
                playlistCount = entryCount
            )
        )
    }

    private fun extractBestJsonThumbnail(json: JSONObject): String? {
        val direct = json.optString("thumbnail").takeIf { it.isNotBlank() }
        if (direct != null) return direct
        val thumbs = json.optJSONArray("thumbnails") ?: return null
        for (i in thumbs.length() - 1 downTo 0) {
            val url = thumbs.optJSONObject(i)?.optString("url")?.takeIf { it.isNotBlank() }
            if (url != null) return url
        }
        return null
    }

    internal fun mapVideoInfoToPreview(parsed: ParsedMediaLink, info: VideoInfo): MediaPreview {
        val title = info.fulltitle?.takeIf { it.isNotBlank() }
            ?: info.title?.takeIf { it.isNotBlank() }
            ?: "Untitled media"
        val channel = info.uploader?.takeIf { it.isNotBlank() }
            ?: info.uploaderId?.takeIf { it.isNotBlank() }
            ?: parsed.platformLabel
        val durationSec = info.duration.coerceAtLeast(0)
        val durationLabel = if (durationSec > 0) {
            formatDuration(durationSec)
        } else {
            parsed.platformLabel
        }
        val thumbnailUrl = info.thumbnail?.takeIf { it.isNotBlank() }
            ?: info.thumbnails?.lastOrNull { !it.url.isNullOrBlank() }?.url
            ?: parsed.videoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
            .orEmpty()

        val estimatedSizes = estimateSizesByFormat(info, durationSec)

        return MediaPreview(
            url = parsed.normalizedUrl,
            title = title,
            channel = channel,
            duration = durationLabel,
            thumbnailUrl = thumbnailUrl,
            durationSeconds = durationSec,
            platform = parsed.platformLabel,
            isPlaylist = parsed.isPlaylist,
            playlistCount = null,
            estimatedSizesByFormat = estimatedSizes
        )
    }

    private fun estimateSizesByFormat(
        info: VideoInfo,
        durationSec: Int
    ): Map<DownloadFormat, String> {
        val formats = info.formats.orEmpty()
        if (formats.isEmpty() && info.fileSize <= 0L && info.fileSizeApproximate <= 0L) {
            return emptyMap()
        }

        val audioFormats = formats.filter { fmt ->
            val hasAudio = fmt.acodec != null && fmt.acodec != "none"
            val noVideo = fmt.vcodec == null || fmt.vcodec == "none"
            hasAudio && noVideo
        }
        val bestAudioBytes = audioFormats
            .mapNotNull { resolveFormatBytes(it, durationSec) }
            .maxOrNull()
            ?: if (durationSec > 0) (192L * 1000L / 8L) * durationSec else 0L

        val videoFormats = formats.filter { fmt ->
            val hasVideo = fmt.vcodec != null && fmt.vcodec != "none"
            hasVideo && fmt.height > 0
        }

        val result = mutableMapOf<DownloadFormat, String>()

        if (bestAudioBytes > 0L) {
            result[DownloadFormat.AUDIO_MP3] = MediaCatalog.formatBytes(bestAudioBytes)
        }

        val heightCaps = listOf(
            DownloadFormat.ULTRA_4K to 2160,
            DownloadFormat.HD_1080P to 1080,
            DownloadFormat.DATA_SAVER_720P to 720,
            DownloadFormat.SMALL_480P to 480
        )

        for ((format, cap) in heightCaps) {
            val matching = videoFormats
                .filter { it.height <= cap }
                .sortedWith(compareByDescending<VideoFormat> { it.height }.thenByDescending { it.tbr })
            val picked = matching.firstOrNull()
            val bytes = if (picked != null) {
                val videoBytes = resolveFormatBytes(picked, durationSec) ?: 0L
                val needsAudioMux = picked.acodec == null || picked.acodec == "none"
                if (videoBytes > 0L) {
                    videoBytes + if (needsAudioMux) bestAudioBytes else 0L
                } else {
                    0L
                }
            } else {
                val topBytes = info.fileSize.takeIf { it > 0L } ?: info.fileSizeApproximate
                if (format == DownloadFormat.HD_1080P && topBytes > 0L) topBytes else 0L
            }
            if (bytes > 0L) {
                result[format] = MediaCatalog.formatBytes(bytes)
            }
        }

        return result
    }

    private fun resolveFormatBytes(format: VideoFormat, durationSec: Int): Long? {
        if (format.fileSize > 0L) return format.fileSize
        if (format.fileSizeApproximate > 0L) return format.fileSizeApproximate
        if (durationSec > 0 && format.tbr > 0) {
            return (format.tbr.toLong() * 1000L / 8L) * durationSec
        }
        if (durationSec > 0 && format.abr > 0) {
            return (format.abr.toLong() * 1000L / 8L) * durationSec
        }
        return null
    }

    private fun classifyExtractionError(t: Throwable): PreviewUiState.Error {
        val message = t.message.orEmpty()
        val lower = message.lowercase(Locale.US)

        val isOffline = t is UnknownHostException ||
            t is SocketTimeoutException ||
            t is InterruptedIOException ||
            OFFLINE_INDICATORS.any { it in lower }

        if (isOffline) {
            return PreviewUiState.Error(
                reason = PreviewErrorReason.OFFLINE,
                message = "Couldn't reach media host"
            )
        }

        val isAuthRequired = AUTH_INDICATORS.any { it in lower }
        if (isAuthRequired) {
            return PreviewUiState.Error(
                reason = PreviewErrorReason.AUTH_REQUIRED,
                message = "Sign in to unlock this protected or age-restricted video"
            )
        }

        return PreviewUiState.Error(
            reason = PreviewErrorReason.UNAVAILABLE,
            message = message.lineSequence().firstOrNull()?.take(180)
                ?: "This link may be private, deleted, or unsupported."
        )
    }

    companion object {
        private val AUTH_INDICATORS = listOf(
            "sign in",
            "login required",
            "log in",
            "logged in",
            "cookies",
            "http error 401",
            "http error 403",
            "401 unauthorized",
            "403 forbidden",
            "members-only",
            "members only",
            "confirm your age",
            "age-restricted",
            "not a bot",
            "private video",
            "authentication"
        )

        private val OFFLINE_INDICATORS = listOf(
            "unable to download webpage",
            "failed to resolve",
            "temporary failure in name resolution",
            "no address associated with hostname",
            "network is unreachable",
            "connection timed out",
            "timed out",
            "connection reset",
            "connection refused",
            "ssl"
        )

        fun formatDuration(totalSeconds: Int): String {
            if (totalSeconds <= 0) return "0:00"
            val hours = totalSeconds / 3600
            val minutes = (totalSeconds % 3600) / 60
            val seconds = totalSeconds % 60
            return if (hours > 0) {
                String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format(Locale.US, "%d:%02d", minutes, seconds)
            }
        }
    }
}
