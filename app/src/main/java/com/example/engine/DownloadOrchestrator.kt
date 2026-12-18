package com.example.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.work.BackoffPolicy
import androidx.work.Configuration
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.data.AudioBitrate
import com.example.data.AudioFormat
import com.example.data.DownloadEntity
import com.example.data.DownloadFormat
import com.example.data.DownloadRepository
import com.example.data.DownloadStatus
import com.example.data.FfmpegAudioBitrate
import com.example.data.FfmpegAudioCodec
import com.example.data.FfmpegContainer
import com.example.data.FfmpegEncodeSpeed
import com.example.data.FfmpegMode
import com.example.data.FfmpegOptions
import com.example.data.FfmpegPreset
import com.example.data.FfmpegQualityCrf
import com.example.data.FfmpegResolutionCap
import com.example.data.FfmpegVideoCodec
import com.example.data.FilenameTemplate
import com.example.data.MediaCategory
import com.example.data.MediaPreview
import com.example.data.PreferencesRepository
import com.example.data.SavePocketDatabase
import com.example.data.SpeedLimit
import com.example.data.SponsorBlockCategory
import com.example.data.SponsorBlockMode
import com.example.data.SubtitleFormat
import com.example.data.SubtitleLanguage
import com.example.data.VideoCodec
import com.example.data.VideoContainer
import com.example.data.YtDlpOptions
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class TransferTelemetry(
    val downloadId: Long,
    val speedText: String = "",
    val etaText: String = "",
    val detailText: String = "",
    val networkLabel: String = ""
)

data class DownloadJobConfig(
    val selectedFormat: DownloadFormat = DownloadFormat.HD_1080P,
    val clipEnabled: Boolean = false,
    val clipStart: String = "00:00",
    val clipEnd: String = "",
    val playlistItemsRange: String = "",
    val ytDlpOptions: YtDlpOptions = YtDlpOptions()
)

class DownloadOrchestrator private constructor(
    context: Context,
    private val downloadRepository: DownloadRepository,
    private val preferencesRepository: PreferencesRepository,
    private val storageExporter: StorageExporter
) {
    private val appContext = context.applicationContext
    private val workManager: WorkManager?
        get() = runCatching {
            if (!WorkManager.isInitialized()) {
                val config = (appContext as? Configuration.Provider)?.workManagerConfiguration
                    ?: Configuration.Builder().build()
                WorkManager.initialize(appContext, config)
            }
            WorkManager.getInstance(appContext)
        }.getOrNull()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queueMutex = Mutex()

    private val _telemetry = MutableStateFlow<Map<Long, TransferTelemetry>>(emptyMap())
    val telemetry: StateFlow<Map<Long, TransferTelemetry>> = _telemetry.asStateFlow()

    @Volatile
    private var networkCallbackRegistered = false

    init {
        registerConnectivityWatcher()
    }

    fun updateTelemetry(
        downloadId: Long,
        speedText: String,
        etaText: String,
        detailText: String = "",
        networkLabel: String = detectNetworkTransportLabel(appContext)
    ) {
        _telemetry.update { current ->
            current + (
                downloadId to TransferTelemetry(
                    downloadId = downloadId,
                    speedText = speedText,
                    etaText = etaText,
                    detailText = detailText,
                    networkLabel = networkLabel
                )
            )
        }
    }

    fun clearTelemetry(downloadId: Long) {
        _telemetry.update { current -> current - downloadId }
    }

    suspend fun enqueueNewDownload(
        preview: MediaPreview,
        selectedFormat: DownloadFormat,
        ytDlpOptions: YtDlpOptions,
        ffmpegOptions: FfmpegOptions,
        clipEnabled: Boolean,
        clipStart: String,
        clipEnd: String,
        playlistItemsRange: String
    ): Long {
        val prefs = preferencesRepository.preferencesFlow.first()
        val jobConfig = DownloadJobConfig(
            selectedFormat = selectedFormat,
            clipEnabled = clipEnabled,
            clipStart = clipStart,
            clipEnd = clipEnd,
            playlistItemsRange = playlistItemsRange,
            ytDlpOptions = ytDlpOptions
        )
        val ytDlpJson = EngineJsonCodec.encodeJobConfig(jobConfig)
        val ffmpegJson = EngineJsonCodec.encodeFfmpegOptions(ffmpegOptions)

        val formatLabel = ytDlpOptions.buildDownloadFormatLabel(
            selectedFormat = selectedFormat,
            clipEnabled = clipEnabled
        )
        val estimatedSize = preview.estimatedSizesByFormat[selectedFormat] ?: selectedFormat.sizeLabel

        var insertedId = 0L
        var shouldStartNow = false

        queueMutex.withLock {
            val all = downloadRepository.downloadsFlow.first()
            val hasActive = all.any { it.downloadStatus.isActiveSlotItem }
            val initialStatus = if (hasActive) DownloadStatus.QUEUED else DownloadStatus.DOWNLOADING

            val entity = DownloadEntity(
                title = preview.title,
                channel = preview.channel,
                duration = preview.duration,
                formatLabel = formatLabel,
                sizeLabel = estimatedSize,
                thumbnailUrl = preview.thumbnailUrl,
                sourceUrl = preview.url,
                category = if (selectedFormat.isAudio) MediaCategory.AUDIO.name else MediaCategory.VIDEO.name,
                status = initialStatus.name,
                progress = if (hasActive) 0 else 1,
                includeSubtitles = ytDlpOptions.includeSubtitles,
                saveCoverPicture = ytDlpOptions.saveCoverPicture,
                ffmpegEnabled = ffmpegOptions.enabled,
                ffmpegMode = ffmpegOptions.mode.name,
                targetContainer = ffmpegOptions.outputContainer.label,
                ffmpegSummary = if (ffmpegOptions.enabled) ffmpegOptions.buildBadgeLabel() else "",
                removeOriginalAfterConvert = ffmpegOptions.removeSourceAfterConvert,
                createdAt = System.currentTimeMillis(),
                savedFolderLabel = prefs.downloadFolder,
                durationSeconds = preview.durationSeconds,
                ytDlpOptionsJson = ytDlpJson,
                ffmpegOptionsJson = ffmpegJson
            )
            insertedId = downloadRepository.insert(entity)
            shouldStartNow = !hasActive
        }

        if (shouldStartNow) {
            updateTelemetry(
                downloadId = insertedId,
                speedText = "",
                etaText = "",
                detailText = "Starting",
                networkLabel = detectNetworkTransportLabel(appContext)
            )
            enqueueWorkerForItem(
                downloadId = insertedId,
                convertOnly = false
            )
        }
        return insertedId
    }

    suspend fun enqueueConversionForExistingItem(
        existing: DownloadEntity,
        ffmpegOptions: FfmpegOptions
    ): Long {
        val coercedFfmpeg = ffmpegOptions.coerced().copy(enabled = true)
        val ffmpegJson = EngineJsonCodec.encodeFfmpegOptions(coercedFfmpeg)
        val nextStage = if (coercedFfmpeg.mode == FfmpegMode.REMUX && !coercedFfmpeg.outputContainer.isAudioOnly) {
            DownloadStatus.REMUXING
        } else {
            DownloadStatus.TRANSCODING
        }

        var targetId = existing.id
        var startNow = false

        queueMutex.withLock {
            val all = downloadRepository.downloadsFlow.first()
            val hasActive = all.any { it.id != existing.id && it.downloadStatus.isActiveSlotItem }
            val assignedStatus = if (hasActive) DownloadStatus.QUEUED else nextStage

            if (coercedFfmpeg.removeSourceAfterConvert) {
                downloadRepository.startExistingConversion(
                    id = existing.id,
                    status = assignedStatus,
                    progress = 0,
                    ffmpegEnabled = true,
                    ffmpegMode = coercedFfmpeg.mode,
                    targetContainer = coercedFfmpeg.outputContainer.label,
                    ffmpegSummary = coercedFfmpeg.buildBadgeLabel(),
                    removeOriginalAfterConvert = true
                )
                // Persist latest FFmpeg JSON alongside the existing row
                val updated = downloadRepository.getById(existing.id)
                if (updated != null) {
                    downloadRepository.insert(updated.copy(ffmpegOptionsJson = ffmpegJson))
                }
                targetId = existing.id
            } else {
                val copyJob = existing.copy(
                    id = 0,
                    status = assignedStatus.name,
                    progress = 0,
                    ffmpegEnabled = true,
                    ffmpegMode = coercedFfmpeg.mode.name,
                    targetContainer = coercedFfmpeg.outputContainer.label,
                    ffmpegSummary = coercedFfmpeg.buildBadgeLabel(),
                    removeOriginalAfterConvert = false,
                    createdAt = System.currentTimeMillis(),
                    errorMessage = null,
                    stageBeforePause = null,
                    ffmpegOptionsJson = ffmpegJson
                )
                targetId = downloadRepository.insert(copyJob)
            }
            startNow = !hasActive
        }

        if (startNow) {
            enqueueWorkerForItem(
                downloadId = targetId,
                convertOnly = true
            )
        }
        return targetId
    }

    suspend fun pauseItem(item: DownloadEntity) {
        val current = downloadRepository.getById(item.id) ?: return
        val status = current.downloadStatus
        if (!status.isProcessingActive && status != DownloadStatus.WAITING_FOR_WIFI) return

        val stageToRemember = when (status) {
            DownloadStatus.WAITING_FOR_WIFI -> DownloadStatus.DOWNLOADING
            else -> status
        }
        downloadRepository.pauseItem(current.id, stageToRemember, current.progress)
        YoutubeDL.getInstance().destroyProcessById(processIdFor(current.id))
        workManager?.cancelUniqueWork(workNameFor(current.id))
        clearTelemetry(current.id)
    }

    suspend fun resumeOrRetryItem(item: DownloadEntity) {
        val current = downloadRepository.getById(item.id) ?: return
        val convertOnly = isConvertOnlyJob(current)

        when (current.downloadStatus) {
            DownloadStatus.PAUSED -> {
                val resumeStage = current.parsedStageBeforePause?.takeIf {
                    it != DownloadStatus.WAITING_FOR_WIFI
                } ?: if (convertOnly) {
                    if (current.parsedFfmpegMode == FfmpegMode.REMUX) DownloadStatus.REMUXING
                    else DownloadStatus.TRANSCODING
                } else {
                    DownloadStatus.DOWNLOADING
                }
                downloadRepository.clearErrorAndSetStatus(current.id, resumeStage, current.progress)
            }
            DownloadStatus.FAILED,
            DownloadStatus.WAITING_FOR_WIFI -> {
                val nextStage = if (convertOnly) {
                    if (current.parsedFfmpegMode == FfmpegMode.REMUX) DownloadStatus.REMUXING
                    else DownloadStatus.TRANSCODING
                } else {
                    DownloadStatus.DOWNLOADING
                }
                downloadRepository.clearErrorAndSetStatus(
                    id = current.id,
                    status = nextStage,
                    progress = current.progress
                )
            }
            else -> return
        }

        enqueueWorkerForItem(
            downloadId = current.id,
            convertOnly = convertOnly
        )
    }

    suspend fun cancelItem(item: DownloadEntity) {
        val current = downloadRepository.getById(item.id) ?: return
        YoutubeDL.getInstance().destroyProcessById(processIdFor(current.id))
        workManager?.cancelUniqueWork(workNameFor(current.id))
        clearTelemetry(current.id)
        storageExporter.cleanupJobStagingDir(current.id)

        val wasExistingSavedConversion = isConvertOnlyJob(current) &&
            current.removeOriginalAfterConvert &&
            (!current.localFilePath.isNullOrBlank() || !current.outputUri.isNullOrBlank())

        if (wasExistingSavedConversion) {
            downloadRepository.restoreSavedItem(current.id)
        } else {
            downloadRepository.deleteById(current.id)
        }
        scheduleNextQueuedIfIdle()
    }

    suspend fun cancelQueuedItem(item: DownloadEntity) {
        workManager?.cancelUniqueWork(workNameFor(item.id))
        storageExporter.cleanupJobStagingDir(item.id)
        downloadRepository.cancelQueuedItem(item.id)
    }

    suspend fun deleteSavedItem(item: DownloadEntity) {
        storageExporter.deleteSavedFile(item.localFilePath, item.outputUri)
        downloadRepository.deleteById(item.id)
    }

    suspend fun scheduleNextQueuedIfIdle() {
        var nextToStart: DownloadEntity? = null
        var convertOnly = false

        queueMutex.withLock {
            val all = downloadRepository.downloadsFlow.first()
            if (all.any { it.downloadStatus.isActiveSlotItem }) {
                return
            }
            val queued = downloadRepository.getQueuedItems().firstOrNull() ?: return
            convertOnly = isConvertOnlyJob(queued)
            val nextStatus = if (convertOnly) {
                if (queued.parsedFfmpegMode == FfmpegMode.REMUX) DownloadStatus.REMUXING
                else DownloadStatus.TRANSCODING
            } else {
                DownloadStatus.DOWNLOADING
            }
            downloadRepository.clearErrorAndSetStatus(queued.id, nextStatus, 0)
            nextToStart = queued
        }

        val item = nextToStart ?: return
        enqueueWorkerForItem(
            downloadId = item.id,
            convertOnly = convertOnly
        )
    }

    @Deprecated("Best Network mode automatically prefers Wi-Fi without blocking mobile data")
    suspend fun onWifiOnlyPreferenceChanged(@Suppress("UNUSED_PARAMETER") wifiOnly: Boolean) = Unit

    suspend fun reconcileActiveWorkOnStartup() {
        val all = downloadRepository.downloadsFlow.first()
        val active = all.firstOrNull { it.downloadStatus.isActiveSlotItem }
        if (active == null) {
            scheduleNextQueuedIfIdle()
            return
        }
        val status = active.downloadStatus
        if (status == DownloadStatus.PAUSED || status == DownloadStatus.FAILED) return

        val convertOnly = isConvertOnlyJob(active)
        if (status == DownloadStatus.WAITING_FOR_WIFI) {
            val recoveredStage = if (convertOnly) {
                if (active.parsedFfmpegMode == FfmpegMode.REMUX) DownloadStatus.REMUXING
                else DownloadStatus.TRANSCODING
            } else {
                DownloadStatus.DOWNLOADING
            }
            downloadRepository.clearErrorAndSetStatus(active.id, recoveredStage, active.progress)
        }

        val infos = runCatching {
            workManager?.getWorkInfosForUniqueWork(workNameFor(active.id))?.get()
        }.getOrNull().orEmpty()

        val hasLiveWork = infos.any {
            it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED
        }
        if (!hasLiveWork || status == DownloadStatus.WAITING_FOR_WIFI) {
            enqueueWorkerForItem(
                downloadId = active.id,
                convertOnly = convertOnly
            )
        }
    }

    fun isConvertOnlyJob(item: DownloadEntity): Boolean {
        val isStageConvert = item.downloadStatus == DownloadStatus.REMUXING ||
            item.downloadStatus == DownloadStatus.TRANSCODING ||
            item.downloadStatus == DownloadStatus.CLEANING_UP
        val hasExistingSource = !item.localFilePath.isNullOrBlank() || !item.outputUri.isNullOrBlank()
        return hasExistingSource && (item.ffmpegEnabled || isStageConvert)
    }

    private fun enqueueWorkerForItem(
        downloadId: Long,
        convertOnly: Boolean
    ) {
        val networkType = if (convertOnly) {
            NetworkType.NOT_REQUIRED
        } else {
            NetworkType.CONNECTED
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(networkType)
            .build()

        val input = Data.Builder()
            .putLong(MediaPipelineWorker.KEY_DOWNLOAD_ID, downloadId)
            .putBoolean(MediaPipelineWorker.KEY_CONVERT_ONLY, convertOnly)
            .build()

        val request = OneTimeWorkRequestBuilder<MediaPipelineWorker>()
            .setConstraints(constraints)
            .setInputData(input)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .addTag(TAG_MEDIA_PIPELINE)
            .build()

        workManager?.enqueueUniqueWork(
            workNameFor(downloadId),
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    private fun registerConnectivityWatcher() {
        if (networkCallbackRegistered) return
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        runCatching {
            cm.registerNetworkCallback(
                request,
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        scope.launch { refreshActiveNetworkTelemetry() }
                    }

                    override fun onCapabilitiesChanged(
                        network: Network,
                        networkCapabilities: NetworkCapabilities
                    ) {
                        scope.launch { refreshActiveNetworkTelemetry() }
                    }

                    override fun onLost(network: Network) {
                        scope.launch { refreshActiveNetworkTelemetry() }
                    }
                }
            )
            networkCallbackRegistered = true
        }
    }

    private suspend fun refreshActiveNetworkTelemetry() {
        val all = downloadRepository.downloadsFlow.first()
        val active = all.firstOrNull { it.downloadStatus.isActiveSlotItem } ?: return
        if (isConvertOnlyJob(active)) return
        val label = detectNetworkTransportLabel(appContext)
        _telemetry.update { current ->
            val existing = current[active.id] ?: TransferTelemetry(downloadId = active.id)
            current + (active.id to existing.copy(networkLabel = label))
        }
    }

    companion object {
        const val TAG_MEDIA_PIPELINE = "savepocket_media_pipeline"
        const val ACTION_PAUSE_DOWNLOAD = "com.example.engine.ACTION_PAUSE_DOWNLOAD"
        const val ACTION_CANCEL_DOWNLOAD = "com.example.engine.ACTION_CANCEL_DOWNLOAD"
        const val EXTRA_DOWNLOAD_ID = "extra_download_id"

        @Volatile
        private var INSTANCE: DownloadOrchestrator? = null

        fun getInstance(context: Context): DownloadOrchestrator {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    val appContext = context.applicationContext
                    val db = SavePocketDatabase.getInstance(appContext)
                    val downloadRepo = DownloadRepository(db.downloadDao())
                    val prefsRepo = PreferencesRepository(appContext)
                    val exporter = StorageExporter(appContext)
                    DownloadOrchestrator(appContext, downloadRepo, prefsRepo, exporter)
                        .also { INSTANCE = it }
                }
            }
        }

        fun workNameFor(downloadId: Long): String = "savepocket_job_$downloadId"

        fun processIdFor(downloadId: Long): String = "ytdlp_proc_$downloadId"

        fun detectNetworkTransportLabel(context: Context): String {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return "Connected"
            val network = cm.activeNetwork ?: return "Offline"
            val caps = cm.getNetworkCapabilities(network) ?: return "Connected"
            return when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
                else -> "Connected"
            }
        }
    }
}

internal object EngineJsonCodec {
    fun encodeJobConfig(config: DownloadJobConfig): String {
        val opts = config.ytDlpOptions
        return JSONObject().apply {
            put("selectedFormat", config.selectedFormat.name)
            put("clipEnabled", config.clipEnabled)
            put("clipStart", config.clipStart)
            put("clipEnd", config.clipEnd)
            put("playlistItemsRange", config.playlistItemsRange)
            put("videoContainer", opts.videoContainer.name)
            put("videoCodec", opts.videoCodec.name)
            put("audioFormat", opts.audioFormat.name)
            put("audioBitrate", opts.audioBitrate.name)
            put("remuxOnly", opts.remuxOnly)
            put("includeSubtitles", opts.includeSubtitles)
            put("autoGeneratedSubs", opts.autoGeneratedSubs)
            put("embedSubtitles", opts.embedSubtitles)
            put("subtitleLanguage", opts.subtitleLanguage.name)
            put("subtitleFormat", opts.subtitleFormat.name)
            put("saveCoverPicture", opts.saveCoverPicture)
            put("embedMetadata", opts.embedMetadata)
            put("embedChapters", opts.embedChapters)
            put("splitChapters", opts.splitChapters)
            put("sponsorBlockMode", opts.sponsorBlockMode.name)
            put("sponsorBlockCategories", JSONArray(opts.sponsorBlockCategories.map { it.name }))
            put("downloadPlaylist", opts.downloadPlaylist)
            put("filenameTemplate", opts.filenameTemplate.name)
            put("restrictFilenames", opts.restrictFilenames)
            put("speedLimit", opts.speedLimit.name)
            put("concurrentFragments", opts.concurrentFragments)
            put("geoBypass", opts.geoBypass)
            put("useBrowserCookies", opts.useBrowserCookies)
            put("customFlags", opts.customFlags)
        }.toString()
    }

    fun decodeJobConfig(rawJson: String, fallbackItem: DownloadEntity, fallbackOpts: YtDlpOptions): DownloadJobConfig {
        val inferredFormat = if (fallbackItem.mediaCategory == MediaCategory.AUDIO) {
            DownloadFormat.AUDIO_MP3
        } else {
            DownloadFormat.entries.firstOrNull {
                fallbackItem.formatLabel.contains(it.shortLabel, ignoreCase = true)
            } ?: DownloadFormat.HD_1080P
        }

        if (rawJson.isBlank()) {
            return DownloadJobConfig(
                selectedFormat = inferredFormat,
                ytDlpOptions = fallbackOpts.copy(
                    includeSubtitles = fallbackItem.includeSubtitles,
                    saveCoverPicture = fallbackItem.saveCoverPicture
                )
            )
        }

        return runCatching {
            val json = JSONObject(rawJson)
            val catsArray = json.optJSONArray("sponsorBlockCategories")
            val cats = if (catsArray != null) {
                buildSet {
                    for (i in 0 until catsArray.length()) {
                        enumOrNull<SponsorBlockCategory>(catsArray.optString(i))?.let { add(it) }
                    }
                }
            } else {
                fallbackOpts.sponsorBlockCategories
            }

            DownloadJobConfig(
                selectedFormat = enumOrDefault(json.optString("selectedFormat"), inferredFormat),
                clipEnabled = json.optBoolean("clipEnabled", false),
                clipStart = json.optString("clipStart", "00:00"),
                clipEnd = json.optString("clipEnd", ""),
                playlistItemsRange = json.optString("playlistItemsRange", ""),
                ytDlpOptions = YtDlpOptions(
                    videoContainer = enumOrDefault(json.optString("videoContainer"), fallbackOpts.videoContainer),
                    videoCodec = enumOrDefault(json.optString("videoCodec"), fallbackOpts.videoCodec),
                    audioFormat = enumOrDefault(json.optString("audioFormat"), fallbackOpts.audioFormat),
                    audioBitrate = enumOrDefault(json.optString("audioBitrate"), fallbackOpts.audioBitrate),
                    remuxOnly = json.optBoolean("remuxOnly", fallbackOpts.remuxOnly),
                    includeSubtitles = json.optBoolean("includeSubtitles", fallbackItem.includeSubtitles),
                    autoGeneratedSubs = json.optBoolean("autoGeneratedSubs", fallbackOpts.autoGeneratedSubs),
                    embedSubtitles = json.optBoolean("embedSubtitles", fallbackOpts.embedSubtitles),
                    subtitleLanguage = enumOrDefault(json.optString("subtitleLanguage"), fallbackOpts.subtitleLanguage),
                    subtitleFormat = enumOrDefault(json.optString("subtitleFormat"), fallbackOpts.subtitleFormat),
                    saveCoverPicture = json.optBoolean("saveCoverPicture", fallbackItem.saveCoverPicture),
                    embedMetadata = json.optBoolean("embedMetadata", fallbackOpts.embedMetadata),
                    embedChapters = json.optBoolean("embedChapters", fallbackOpts.embedChapters),
                    splitChapters = json.optBoolean("splitChapters", fallbackOpts.splitChapters),
                    sponsorBlockMode = enumOrDefault(json.optString("sponsorBlockMode"), fallbackOpts.sponsorBlockMode),
                    sponsorBlockCategories = cats,
                    downloadPlaylist = json.optBoolean("downloadPlaylist", fallbackOpts.downloadPlaylist),
                    filenameTemplate = enumOrDefault(json.optString("filenameTemplate"), fallbackOpts.filenameTemplate),
                    restrictFilenames = json.optBoolean("restrictFilenames", fallbackOpts.restrictFilenames),
                    speedLimit = enumOrDefault(json.optString("speedLimit"), fallbackOpts.speedLimit),
                    concurrentFragments = json.optInt("concurrentFragments", fallbackOpts.concurrentFragments),
                    geoBypass = json.optBoolean("geoBypass", fallbackOpts.geoBypass),
                    useBrowserCookies = json.optBoolean("useBrowserCookies", fallbackOpts.useBrowserCookies),
                    customFlags = json.optString("customFlags", fallbackOpts.customFlags)
                )
            )
        }.getOrElse {
            DownloadJobConfig(selectedFormat = inferredFormat, ytDlpOptions = fallbackOpts)
        }
    }

    fun encodeFfmpegOptions(options: FfmpegOptions): String {
        val eff = options.coerced()
        return JSONObject().apply {
            put("enabled", options.enabled)
            put("preset", eff.preset.name)
            put("mode", eff.mode.name)
            put("outputContainer", eff.outputContainer.name)
            put("videoCodec", eff.videoCodec.name)
            put("qualityCrf", eff.qualityCrf.name)
            put("encodeSpeed", eff.encodeSpeed.name)
            put("resolutionCap", eff.resolutionCap.name)
            put("audioCodec", eff.audioCodec.name)
            put("audioBitrate", eff.audioBitrate.name)
            put("downmixStereo", eff.downmixStereo)
            put("fastStartMp4", eff.fastStartMp4)
            put("removeSourceAfterConvert", eff.removeSourceAfterConvert)
            put("customFlags", eff.customFlags)
        }.toString()
    }

    fun decodeFfmpegOptions(rawJson: String, fallbackItem: DownloadEntity, fallbackOpts: FfmpegOptions): FfmpegOptions {
        if (rawJson.isBlank()) {
            val container = FfmpegContainer.entries.firstOrNull {
                it.label.equals(fallbackItem.targetContainer, ignoreCase = true)
            } ?: fallbackOpts.outputContainer
            return fallbackOpts.copy(
                enabled = fallbackItem.ffmpegEnabled,
                mode = fallbackItem.parsedFfmpegMode,
                outputContainer = container,
                removeSourceAfterConvert = fallbackItem.removeOriginalAfterConvert
            ).coerced()
        }
        return runCatching {
            val json = JSONObject(rawJson)
            FfmpegOptions(
                enabled = json.optBoolean("enabled", fallbackItem.ffmpegEnabled),
                preset = enumOrDefault(json.optString("preset"), fallbackOpts.preset),
                mode = enumOrDefault(json.optString("mode"), fallbackItem.parsedFfmpegMode),
                outputContainer = enumOrDefault(json.optString("outputContainer"), fallbackOpts.outputContainer),
                videoCodec = enumOrDefault(json.optString("videoCodec"), fallbackOpts.videoCodec),
                qualityCrf = enumOrDefault(json.optString("qualityCrf"), fallbackOpts.qualityCrf),
                encodeSpeed = enumOrDefault(json.optString("encodeSpeed"), fallbackOpts.encodeSpeed),
                resolutionCap = enumOrDefault(json.optString("resolutionCap"), fallbackOpts.resolutionCap),
                audioCodec = enumOrDefault(json.optString("audioCodec"), fallbackOpts.audioCodec),
                audioBitrate = enumOrDefault(json.optString("audioBitrate"), fallbackOpts.audioBitrate),
                downmixStereo = json.optBoolean("downmixStereo", fallbackOpts.downmixStereo),
                fastStartMp4 = json.optBoolean("fastStartMp4", fallbackOpts.fastStartMp4),
                removeSourceAfterConvert = json.optBoolean(
                    "removeSourceAfterConvert",
                    fallbackItem.removeOriginalAfterConvert
                ),
                customFlags = json.optString("customFlags", fallbackOpts.customFlags)
            ).coerced()
        }.getOrElse { fallbackOpts.coerced() }
    }

    private inline fun <reified T : Enum<T>> enumOrNull(name: String?): T? {
        if (name.isNullOrBlank()) return null
        return runCatching { enumValueOf<T>(name) }.getOrNull()
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T {
        return enumOrNull<T>(name) ?: default
    }
}
