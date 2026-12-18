package com.example.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaMetadataRetriever
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.example.R
import com.example.SavePocketApplication
import com.example.data.DownloadEntity
import com.example.data.DownloadRepository
import com.example.data.DownloadStatus
import com.example.data.FfmpegContainer
import com.example.data.FfmpegMode
import com.example.data.FfmpegOptions
import com.example.data.FilenameTemplate
import com.example.data.MediaCatalog
import com.example.data.MediaCategory
import com.example.data.PreferencesRepository
import com.example.data.SavePocketDatabase
import com.example.data.UserPreferences
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStreamReader
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

class MediaPipelineWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    private val notificationManager =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val downloadId = inputData.getLong(KEY_DOWNLOAD_ID, -1L)
        if (downloadId <= 0L) return@withContext Result.failure()

        val convertOnly = inputData.getBoolean(KEY_CONVERT_ONLY, false)

        val app = applicationContext as? SavePocketApplication
        val downloadRepo = app?.downloadRepository
            ?: DownloadRepository(SavePocketDatabase.getInstance(applicationContext).downloadDao())
        val prefsRepo = app?.preferencesRepository ?: PreferencesRepository(applicationContext)
        val cookieSync = app?.cookieSyncManager ?: CookieSyncManager(applicationContext, prefsRepo)
        val exporter = app?.storageExporter ?: StorageExporter(applicationContext)
        val orchestrator = DownloadOrchestrator.getInstance(applicationContext)

        val item = downloadRepo.getById(downloadId) ?: return@withContext Result.success()
        val prefs = prefsRepo.preferencesFlow.first()

        ensureNotificationChannel()
        setForeground(
            createForegroundInfo(
                downloadId = downloadId,
                title = item.title,
                contentText = if (convertOnly) "Preparing FFmpeg…" else "Starting download…",
                progress = item.progress.coerceIn(0, 100),
                indeterminate = item.progress <= 0,
                canPause = true
            )
        )

        if (!EngineInitializer.ensureInitialized(applicationContext)) {
            handlePipelineFailure(
                item = item,
                convertOnly = convertOnly,
                message = "Download engine failed to initialize",
                downloadRepo = downloadRepo
            )
            orchestrator.clearTelemetry(downloadId)
            orchestrator.scheduleNextQueuedIfIdle()
            return@withContext Result.failure()
        }

        val jobConfig = EngineJsonCodec.decodeJobConfig(item.ytDlpOptionsJson, item, prefs.ytDlp)
        val ffmpegOptions = EngineJsonCodec.decodeFfmpegOptions(item.ffmpegOptionsJson, item, prefs.ffmpeg)
        val jobStagingDir = exporter.getJobStagingDir(downloadId)
        val tempConvertFiles = mutableListOf<File>()
        var shouldAdvanceQueue = true

        try {
            if (convertOnly) {
                runConversionOnlyPipeline(
                    item = item,
                    ffmpegOptions = ffmpegOptions,
                    prefs = prefs,
                    downloadRepo = downloadRepo,
                    exporter = exporter,
                    orchestrator = orchestrator,
                    tempFilesToClean = tempConvertFiles
                )
            } else {
                runDownloadAndOptionalFfmpegPipeline(
                    item = item,
                    jobConfig = jobConfig,
                    ffmpegOptions = ffmpegOptions,
                    prefs = prefs,
                    jobStagingDir = jobStagingDir,
                    downloadRepo = downloadRepo,
                    cookieSync = cookieSync,
                    exporter = exporter,
                    orchestrator = orchestrator,
                    tempFilesToClean = tempConvertFiles
                )
            }
            Result.success()
        } catch (t: Throwable) {
            val latest = downloadRepo.getById(downloadId)
            val isPaused = latest?.downloadStatus == DownloadStatus.PAUSED

            if (isPaused) {
                shouldAdvanceQueue = false
                Result.success()
            } else if (isStopped || t is YoutubeDL.CanceledException || t is InterruptedException || t is CancellationException) {
                if (convertOnly && shouldRestoreOriginalOnAbort(item)) {
                    downloadRepo.restoreSavedItem(downloadId)
                } else {
                    val existingNow = downloadRepo.getById(downloadId)
                    if (existingNow != null && existingNow.downloadStatus != DownloadStatus.SAVED) {
                        downloadRepo.markFailed(
                            downloadId,
                            "Download stopped",
                            existingNow.progress
                        )
                    }
                }
                Result.success()
            } else {
                val msg = t.message?.lineSequence()?.firstOrNull()?.take(180)
                    ?: "Download or conversion failed"
                handlePipelineFailure(
                    item = item,
                    convertOnly = convertOnly,
                    message = msg,
                    downloadRepo = downloadRepo
                )
                Result.failure()
            }
        } finally {
            tempConvertFiles.forEach { runCatching { if (it.exists()) it.delete() } }
            orchestrator.clearTelemetry(downloadId)
            if (shouldAdvanceQueue) {
                orchestrator.scheduleNextQueuedIfIdle()
            }
        }
    }

    private suspend fun runDownloadAndOptionalFfmpegPipeline(
        item: DownloadEntity,
        jobConfig: DownloadJobConfig,
        ffmpegOptions: FfmpegOptions,
        prefs: UserPreferences,
        jobStagingDir: File,
        downloadRepo: DownloadRepository,
        cookieSync: CookieSyncManager,
        exporter: StorageExporter,
        orchestrator: DownloadOrchestrator,
        tempFilesToClean: MutableList<File>
    ) {
        downloadRepo.clearErrorAndSetStatus(
            item.id,
            DownloadStatus.DOWNLOADING,
            item.progress.coerceAtLeast(1)
        )
        orchestrator.updateTelemetry(
            downloadId = item.id,
            speedText = "",
            etaText = "",
            detailText = "Downloading",
            networkLabel = DownloadOrchestrator.detectNetworkTransportLabel(applicationContext)
        )

        val downloadedFiles = executeYtDlpDownload(
            item = item,
            jobConfig = jobConfig,
            jobStagingDir = jobStagingDir,
            downloadRepo = downloadRepo,
            cookieSync = cookieSync,
            orchestrator = orchestrator
        )

        val primaryFile = downloadedFiles.firstOrNull()
            ?: throw IllegalStateException("No output media file produced by yt-dlp")
        val extraFiles = downloadedFiles.drop(1)

        val probedDurationSec = probeDurationSeconds(primaryFile).takeIf { it > 0 } ?: item.durationSeconds
        val durationFormatted = if (probedDurationSec > 0) {
            MediaMetadataExtractor.formatDuration(probedDurationSec)
        } else {
            item.duration
        }

        if (item.ffmpegEnabled) {
            val effectiveFfmpeg = ffmpegOptions.coerced()
            val ffmpegStage = if (effectiveFfmpeg.mode == FfmpegMode.REMUX && !effectiveFfmpeg.outputContainer.isAudioOnly) {
                DownloadStatus.REMUXING
            } else {
                DownloadStatus.TRANSCODING
            }

            downloadRepo.markStatus(item.id, ffmpegStage, 1)
            val convertTempDir = exporter.getConvertTempDir()
            val baseName = StorageExporter.sanitizeFileName(
                primaryFile.nameWithoutExtension.ifBlank { item.title }
            )
            val tempOutFile = File(
                convertTempDir,
                "${baseName}_${item.id}_${System.currentTimeMillis()}.${effectiveFfmpeg.outputContainer.extension}"
            )
            tempFilesToClean += tempOutFile

            executeFfmpegProcess(
                downloadId = item.id,
                title = item.title,
                stage = ffmpegStage,
                inputFile = primaryFile,
                outputFile = tempOutFile,
                ffmpegOptions = effectiveFfmpeg,
                durationSecondsHint = probedDurationSec,
                downloadRepo = downloadRepo,
                orchestrator = orchestrator
            )

            downloadRepo.markStatus(item.id, DownloadStatus.CLEANING_UP, 94)
            setForeground(
                createForegroundInfo(
                    downloadId = item.id,
                    title = item.title,
                    contentText = "Saving to ${prefs.downloadFolder}…",
                    progress = 96,
                    indeterminate = false,
                    canPause = false
                )
            )

            val isAudioResult = effectiveFfmpeg.outputContainer.isAudioOnly
            val convertedExport = exporter.exportFile(
                sourceFile = tempOutFile,
                displayTitle = item.title,
                isAudio = isAudioResult,
                downloadFolder = prefs.downloadFolder,
                downloadFolderUri = prefs.downloadFolderUri,
                preferredFileName = "$baseName.${effectiveFfmpeg.outputContainer.extension}"
            )

            if (!item.removeOriginalAfterConvert) {
                exporter.exportFile(
                    sourceFile = primaryFile,
                    displayTitle = item.title,
                    isAudio = jobConfig.selectedFormat.isAudio,
                    downloadFolder = prefs.downloadFolder,
                    downloadFolderUri = prefs.downloadFolderUri,
                    preferredFileName = primaryFile.name
                )
            }

            extraFiles.forEach { extra ->
                exporter.exportFile(
                    sourceFile = extra,
                    displayTitle = extra.nameWithoutExtension,
                    isAudio = jobConfig.selectedFormat.isAudio,
                    downloadFolder = prefs.downloadFolder,
                    downloadFolderUri = prefs.downloadFolderUri,
                    preferredFileName = extra.name
                )
            }

            exporter.cleanupJobStagingDir(item.id)

            val finalCategory = if (isAudioResult || jobConfig.selectedFormat.isAudio && effectiveFfmpeg.outputContainer.isAudioOnly) {
                MediaCategory.AUDIO
            } else {
                MediaCategory.VIDEO
            }
            val finalSizeLabel = MediaCatalog.formatBytes(convertedExport.actualSizeBytes)
            val finalFormatLabel = effectiveFfmpeg.buildBadgeLabel()

            downloadRepo.finalizeConvertedItemWithOutput(
                id = item.id,
                formatLabel = finalFormatLabel,
                sizeLabel = finalSizeLabel,
                category = finalCategory,
                localFilePath = convertedExport.localFilePath,
                outputUri = convertedExport.outputUri,
                savedFolderLabel = convertedExport.savedFolderLabel,
                mimeType = convertedExport.mimeType,
                actualSizeBytes = convertedExport.actualSizeBytes,
                ffmpegEnabled = false
            )
            // Also update duration if freshly probed
            if (probedDurationSec > 0 && probedDurationSec != item.durationSeconds) {
                downloadRepo.markSavedOutput(
                    id = item.id,
                    localFilePath = convertedExport.localFilePath,
                    outputUri = convertedExport.outputUri,
                    savedFolderLabel = convertedExport.savedFolderLabel,
                    mimeType = convertedExport.mimeType,
                    actualSizeBytes = convertedExport.actualSizeBytes,
                    sizeLabel = finalSizeLabel,
                    duration = durationFormatted,
                    durationSeconds = probedDurationSec
                )
            }
        } else {
            downloadRepo.markStatus(item.id, DownloadStatus.CLEANING_UP, 96)
            setForeground(
                createForegroundInfo(
                    downloadId = item.id,
                    title = item.title,
                    contentText = "Saving to ${prefs.downloadFolder}…",
                    progress = 96,
                    indeterminate = false,
                    canPause = false
                )
            )

            val primaryExport = exporter.exportFile(
                sourceFile = primaryFile,
                displayTitle = item.title,
                isAudio = jobConfig.selectedFormat.isAudio,
                downloadFolder = prefs.downloadFolder,
                downloadFolderUri = prefs.downloadFolderUri,
                preferredFileName = primaryFile.name
            )

            extraFiles.forEach { extra ->
                exporter.exportFile(
                    sourceFile = extra,
                    displayTitle = extra.nameWithoutExtension,
                    isAudio = jobConfig.selectedFormat.isAudio,
                    downloadFolder = prefs.downloadFolder,
                    downloadFolderUri = prefs.downloadFolderUri,
                    preferredFileName = extra.name
                )
            }

            exporter.cleanupJobStagingDir(item.id)

            downloadRepo.markSavedOutput(
                id = item.id,
                localFilePath = primaryExport.localFilePath,
                outputUri = primaryExport.outputUri,
                savedFolderLabel = primaryExport.savedFolderLabel,
                mimeType = primaryExport.mimeType,
                actualSizeBytes = primaryExport.actualSizeBytes,
                sizeLabel = MediaCatalog.formatBytes(primaryExport.actualSizeBytes),
                duration = durationFormatted,
                durationSeconds = probedDurationSec
            )
        }
    }

    private suspend fun runConversionOnlyPipeline(
        item: DownloadEntity,
        ffmpegOptions: FfmpegOptions,
        prefs: UserPreferences,
        downloadRepo: DownloadRepository,
        exporter: StorageExporter,
        orchestrator: DownloadOrchestrator,
        tempFilesToClean: MutableList<File>
    ) {
        val effectiveFfmpeg = ffmpegOptions.coerced()
        val ffmpegStage = if (effectiveFfmpeg.mode == FfmpegMode.REMUX && !effectiveFfmpeg.outputContainer.isAudioOnly) {
            DownloadStatus.REMUXING
        } else {
            DownloadStatus.TRANSCODING
        }

        downloadRepo.markStatus(item.id, ffmpegStage, 1)

        val convertTempDir = exporter.getConvertTempDir()
        val resolvedInput = exporter.resolveInputFileForConversion(
            context = applicationContext,
            item = item,
            tempDir = convertTempDir
        ) ?: throw IllegalStateException("Original media file is no longer accessible")

        if (resolvedInput.parentFile == convertTempDir) {
            tempFilesToClean += resolvedInput
        }

        val probedDurationSec = probeDurationSeconds(resolvedInput).takeIf { it > 0 } ?: item.durationSeconds
        val baseName = StorageExporter.sanitizeFileName(
            item.title.ifBlank { resolvedInput.nameWithoutExtension }
        )
        val tempOutFile = File(
            convertTempDir,
            "${baseName}_conv_${item.id}_${System.currentTimeMillis()}.${effectiveFfmpeg.outputContainer.extension}"
        )
        tempFilesToClean += tempOutFile

        executeFfmpegProcess(
            downloadId = item.id,
            title = item.title,
            stage = ffmpegStage,
            inputFile = resolvedInput,
            outputFile = tempOutFile,
            ffmpegOptions = effectiveFfmpeg,
            durationSecondsHint = probedDurationSec,
            downloadRepo = downloadRepo,
            orchestrator = orchestrator
        )

        downloadRepo.markStatus(item.id, DownloadStatus.CLEANING_UP, 94)
        setForeground(
            createForegroundInfo(
                downloadId = item.id,
                title = item.title,
                contentText = "Saving converted file…",
                progress = 96,
                indeterminate = false,
                canPause = false
            )
        )

        val isAudioResult = effectiveFfmpeg.outputContainer.isAudioOnly
        val exportResult = exporter.exportFile(
            sourceFile = tempOutFile,
            displayTitle = item.title,
            isAudio = isAudioResult,
            downloadFolder = prefs.downloadFolder,
            downloadFolderUri = prefs.downloadFolderUri,
            preferredFileName = "$baseName.${effectiveFfmpeg.outputContainer.extension}"
        )

        if (item.removeOriginalAfterConvert) {
            exporter.deleteSavedFile(item.localFilePath, item.outputUri)
        }

        val finalCategory = if (isAudioResult) MediaCategory.AUDIO else MediaCategory.VIDEO
        val finalSizeLabel = MediaCatalog.formatBytes(exportResult.actualSizeBytes)
        val finalFormatLabel = effectiveFfmpeg.buildBadgeLabel()

        downloadRepo.finalizeConvertedItemWithOutput(
            id = item.id,
            formatLabel = finalFormatLabel,
            sizeLabel = finalSizeLabel,
            category = finalCategory,
            localFilePath = exportResult.localFilePath,
            outputUri = exportResult.outputUri,
            savedFolderLabel = exportResult.savedFolderLabel,
            mimeType = exportResult.mimeType,
            actualSizeBytes = exportResult.actualSizeBytes,
            ffmpegEnabled = false
        )
    }

    private fun executeYtDlpDownload(
        item: DownloadEntity,
        jobConfig: DownloadJobConfig,
        jobStagingDir: File,
        downloadRepo: DownloadRepository,
        cookieSync: CookieSyncManager,
        orchestrator: DownloadOrchestrator
    ): List<File> {
        val processId = DownloadOrchestrator.processIdFor(item.id)
        val opts = jobConfig.ytDlpOptions
        val useAria2cInitially = EngineInitializer.isAria2cAvailable(applicationContext) &&
            opts.concurrentFragments >= 8 &&
            !jobConfig.clipEnabled &&
            !opts.splitChapters &&
            !opts.customFlags.contains("--downloader")

        var cookiesPath = if (opts.useBrowserCookies) {
            cookieSync.getCookiesFilePathIfValid(item.sourceUrl)
        } else {
            null
        }

        fun buildRequest(enableAria2c: Boolean, cookieFile: String?, youtubeClientFallback: Boolean): YoutubeDLRequest {
            val templatePattern = if (opts.filenameTemplate != FilenameTemplate.TITLE) {
                opts.filenameTemplate.pattern
            } else {
                "%(title)s.%(ext)s"
            }
            val outputTemplate = File(jobStagingDir, templatePattern).absolutePath
            val rawArgs = opts.buildYtDlpArgs(
                url = item.sourceUrl,
                selectedFormat = jobConfig.selectedFormat,
                clipEnabled = jobConfig.clipEnabled,
                clipStart = jobConfig.clipStart,
                clipEnd = jobConfig.clipEnd,
                playlistItemsRange = jobConfig.playlistItemsRange,
                cookiesFilePath = cookieFile,
                outputTemplateOverride = outputTemplate
            ).dropLast(1) // YoutubeDLRequest(url) holds the URL

            return YoutubeDLRequest(item.sourceUrl).apply {
                addOption("--continue")
                addOption("--newline")
                addCommands(rawArgs)
                if (enableAria2c) {
                    addOption("--downloader", "libaria2c.so")
                }
                if (youtubeClientFallback) {
                    addOption("--extractor-args", "youtube:player_client=android,web")
                }
            }
        }

        val tracker = YtDlpProgressTracker(isAudioOnly = jobConfig.selectedFormat.isAudio)
        var lastRoomUpdateMs = 0L
        var lastRoomPct = item.progress.coerceAtLeast(1)
        var lastNotifUpdateMs = 0L
        var lastNotifPct = lastRoomPct
        var lastTelemetryUpdateMs = 0L

        val progressCallback: (Float, Long, String) -> Unit = { progress, etaInSeconds, line ->
            if (isStopped) {
                YoutubeDL.getInstance().destroyProcessById(processId)
            } else {
                val now = System.currentTimeMillis()
                val speed = parseSpeedFromLine(line)
                val eta = if (etaInSeconds > 0) formatEta(etaInSeconds) else parseEtaFromLine(line)
                val nextPct = tracker.onUpdate(progress, line)

                if ((speed.isNotEmpty() || eta.isNotEmpty()) && now - lastTelemetryUpdateMs >= 450L) {
                    lastTelemetryUpdateMs = now
                    orchestrator.updateTelemetry(
                        downloadId = item.id,
                        speedText = speed,
                        etaText = eta,
                        detailText = tracker.currentStageLabel,
                        networkLabel = DownloadOrchestrator.detectNetworkTransportLabel(applicationContext)
                    )
                }

                if (nextPct != null && nextPct > lastRoomPct && (now - lastRoomUpdateMs >= 400L || nextPct - lastRoomPct >= 2)) {
                    lastRoomUpdateMs = now
                    lastRoomPct = nextPct
                    kotlinx.coroutines.runBlocking {
                        downloadRepo.updateProgress(item.id, nextPct)
                    }
                    if (nextPct > lastNotifPct && (now - lastNotifUpdateMs >= 1_000L || nextPct >= 96)) {
                        lastNotifUpdateMs = now
                        lastNotifPct = nextPct
                        val statusLine = buildString {
                            append(tracker.currentStageLabel).append(" · ").append(nextPct).append('%')
                            if (speed.isNotEmpty()) append(" · ").append(speed)
                            if (eta.isNotEmpty()) append(" · ETA ").append(eta)
                        }
                        setForegroundAsync(
                            createForegroundInfo(
                                downloadId = item.id,
                                title = item.title,
                                contentText = statusLine,
                                progress = nextPct,
                                indeterminate = false,
                                canPause = true
                            )
                        )
                    }
                }
            }
        }

        var lastError: Throwable? = null
        val attempts = mutableListOf(
            Triple(useAria2cInitially, cookiesPath, false)
        )
        if (useAria2cInitially) {
            attempts += Triple(false, cookiesPath, false)
        }
        val availableCookies = cookiesPath ?: cookieSync.getCookiesFilePathIfValid(item.sourceUrl)
        val isYoutube = item.sourceUrl.contains("youtube.com", ignoreCase = true) ||
            item.sourceUrl.contains("youtu.be", ignoreCase = true)
        if (isYoutube || availableCookies != null) {
            attempts += Triple(false, availableCookies, isYoutube)
        }

        for ((aria, cookie, ytFallback) in attempts) {
            if (isStopped) throw InterruptedException("Worker stopped")
            try {
                val request = buildRequest(enableAria2c = aria, cookieFile = cookie, youtubeClientFallback = ytFallback)
                val response = YoutubeDL.getInstance().execute(request, processId, progressCallback)
                if (response.exitCode == 0) {
                    val files = findOutputMediaFiles(jobStagingDir)
                    if (files.isNotEmpty()) return files
                }
            } catch (t: Throwable) {
                lastError = t
                if (isStopped || t is YoutubeDL.CanceledException || t is InterruptedException) {
                    throw t
                }
                val latest = kotlinx.coroutines.runBlocking { downloadRepo.getById(item.id) }
                if (latest?.downloadStatus == DownloadStatus.PAUSED) {
                    throw YoutubeDL.CanceledException()
                }
            }
        }

        val fallbackFiles = findOutputMediaFiles(jobStagingDir)
        if (fallbackFiles.isNotEmpty()) return fallbackFiles
        throw lastError ?: IllegalStateException("yt-dlp failed to download media")
    }

    private fun executeFfmpegProcess(
        downloadId: Long,
        title: String,
        stage: DownloadStatus,
        inputFile: File,
        outputFile: File,
        ffmpegOptions: FfmpegOptions,
        durationSecondsHint: Int,
        downloadRepo: DownloadRepository,
        orchestrator: DownloadOrchestrator
    ) {
        val ffmpegBinary = EngineInitializer.getFfmpegBinary(applicationContext)
            ?: throw IllegalStateException("Bundled FFmpeg binary not found")

        val args = ffmpegOptions.buildFfmpegArgs(
            inputPath = inputFile.absolutePath,
            outputPath = outputFile.absolutePath
        )

        val pb = ProcessBuilder(listOf(ffmpegBinary.absolutePath) + args)
            .redirectErrorStream(true)
        pb.environment().putAll(EngineInitializer.buildFfmpegEnvironment(applicationContext))

        val process = pb.start()
        val cancelled = AtomicBoolean(false)
        var detectedDurationSec = durationSecondsHint.toDouble()
        var lastUpdateMs = 0L
        var lastNotifMs = 0L
        var lastReportedPct = 1
        var lastNotifPct = 0
        val errorTail = ArrayDeque<String>(12)

        try {
            InputStreamReader(process.inputStream, Charsets.UTF_8).use { reader ->
                val buffer = StringBuilder()
                var chInt = reader.read()
                while (chInt != -1) {
                    if (isStopped) {
                        cancelled.set(true)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            process.destroyForcibly()
                        } else {
                            process.destroy()
                        }
                        break
                    }
                    val ch = chInt.toChar()
                    if (ch == '\r' || ch == '\n') {
                        val line = buffer.toString().trim()
                        buffer.clear()
                        if (line.isNotEmpty()) {
                            if (errorTail.size >= 12) errorTail.removeFirst()
                            errorTail.addLast(line)

                            if (detectedDurationSec <= 0.0) {
                                parseFfmpegDurationSeconds(line)?.let { detectedDurationSec = it }
                            }
                            val currentSec = parseFfmpegTimeSeconds(line)
                            if (currentSec != null && detectedDurationSec > 0.0) {
                                val rawPct = ((currentSec / detectedDurationSec) * 100.0)
                                    .toInt()
                                    .coerceIn(1, 93)
                                val pct = maxOf(lastReportedPct, rawPct)
                                val now = System.currentTimeMillis()
                                if (pct > lastReportedPct && (now - lastUpdateMs >= 500L || pct - lastReportedPct >= 2)) {
                                    lastUpdateMs = now
                                    lastReportedPct = pct
                                    val stageLabel = if (stage == DownloadStatus.REMUXING) {
                                        "FFmpeg Remuxing"
                                    } else {
                                        "FFmpeg Transcoding"
                                    }
                                    orchestrator.updateTelemetry(
                                        downloadId = downloadId,
                                        speedText = "",
                                        etaText = "",
                                        detailText = "$stageLabel · $pct%",
                                        networkLabel = "Local"
                                    )
                                    kotlinx.coroutines.runBlocking {
                                        downloadRepo.updateProgress(downloadId, pct)
                                    }
                                    if (pct > lastNotifPct && now - lastNotifMs >= 1_000L) {
                                        lastNotifMs = now
                                        lastNotifPct = pct
                                        setForegroundAsync(
                                            createForegroundInfo(
                                                downloadId = downloadId,
                                                title = title,
                                                contentText = "$stageLabel to ${ffmpegOptions.outputContainer.label} · $pct%",
                                                progress = pct,
                                                indeterminate = false,
                                                canPause = false
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        buffer.append(ch)
                    }
                    chInt = reader.read()
                }
            }

            if (cancelled.get() || isStopped) {
                throw InterruptedException("FFmpeg stopped")
            }

            val exitCode = process.waitFor()
            if (exitCode != 0 || !outputFile.exists() || outputFile.length() == 0L) {
                val detail = errorTail.lastOrNull()?.take(160) ?: "Exit code $exitCode"
                throw IllegalStateException("FFmpeg failed: $detail")
            }
        } finally {
            runCatching { process.destroy() }
        }
    }

    private suspend fun handlePipelineFailure(
        item: DownloadEntity,
        convertOnly: Boolean,
        message: String,
        downloadRepo: DownloadRepository
    ) {
        if (convertOnly && shouldRestoreOriginalOnAbort(item)) {
            downloadRepo.restoreSavedItem(item.id)
        } else {
            downloadRepo.markFailed(item.id, message, item.progress)
        }
    }

    private fun shouldRestoreOriginalOnAbort(item: DownloadEntity): Boolean {
        return item.removeOriginalAfterConvert &&
            (!item.localFilePath.isNullOrBlank() || !item.outputUri.isNullOrBlank())
    }

    private fun findOutputMediaFiles(dir: File): List<File> {
        val ignoredExtensions = setOf(
            "part", "ytdl", "tmp", "temp", "srt", "vtt", "ass", "ttml", "lrc",
            "srv1", "srv2", "srv3", "jpg", "jpeg", "png", "webp", "json", "description"
        )
        return dir.walkTopDown()
            .filter { file ->
                file.isFile &&
                    file.length() > 0L &&
                    file.extension.lowercase(Locale.US) !in ignoredExtensions &&
                    !file.name.endsWith(".part", ignoreCase = true)
            }
            .sortedByDescending { it.length() }
            .toList()
    }

    private fun probeDurationSeconds(file: File): Int {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?: 0L
            (ms / 1000L).toInt().coerceAtLeast(0)
        } catch (_: Exception) {
            0
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Downloads & Conversions",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active media downloads and FFmpeg conversions"
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun createForegroundInfo(
        downloadId: Long,
        title: String,
        contentText: String,
        progress: Int,
        indeterminate: Boolean,
        canPause: Boolean
    ): ForegroundInfo {
        val notificationId = NOTIFICATION_ID_BASE + (downloadId % 10_000L).toInt()
        val notification = buildNotification(
            downloadId = downloadId,
            title = title,
            contentText = contentText,
            progress = progress,
            indeterminate = indeterminate,
            canPause = canPause
        )
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                notificationId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    private fun buildNotification(
        downloadId: Long,
        title: String,
        contentText: String,
        progress: Int,
        indeterminate: Boolean,
        canPause: Boolean
    ): Notification {
        val launchIntent = applicationContext.packageManager
            .getLaunchIntentForPackage(applicationContext.packageName)
            ?.apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP }
        val contentPendingIntent = launchIntent?.let {
            PendingIntent.getActivity(
                applicationContext,
                downloadId.toInt(),
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val cancelIntent = Intent(DownloadOrchestrator.ACTION_CANCEL_DOWNLOAD).apply {
            setPackage(applicationContext.packageName)
            putExtra(DownloadOrchestrator.EXTRA_DOWNLOAD_ID, downloadId)
        }
        val cancelPendingIntent = PendingIntent.getBroadcast(
            applicationContext,
            (downloadId * 10 + 1).toInt(),
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title.ifBlank { "SavePocket" })
            .setContentText(contentText)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setProgress(100, progress.coerceIn(0, 100), indeterminate)
            .setContentIntent(contentPendingIntent)

        if (canPause) {
            val pauseIntent = Intent(DownloadOrchestrator.ACTION_PAUSE_DOWNLOAD).apply {
                setPackage(applicationContext.packageName)
                putExtra(DownloadOrchestrator.EXTRA_DOWNLOAD_ID, downloadId)
            }
            val pausePendingIntent = PendingIntent.getBroadcast(
                applicationContext,
                (downloadId * 10 + 2).toInt(),
                pauseIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Pause", pausePendingIntent)
        }
        builder.addAction(0, "Cancel", cancelPendingIntent)

        return builder.build()
    }

    private fun parseSpeedFromLine(line: String): String {
        return SPEED_REGEX.find(line)?.groupValues?.getOrNull(1).orEmpty()
    }

    private fun parseEtaFromLine(line: String): String {
        return ETA_REGEX.find(line)?.groupValues?.getOrNull(1).orEmpty()
    }

    private fun formatEta(seconds: Long): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%02d:%02d", m, s)
        }
    }

    private fun parseFfmpegDurationSeconds(line: String): Double? {
        val match = FFMPEG_DURATION_REGEX.find(line) ?: return null
        return hmsToSeconds(
            match.groupValues[1].toIntOrNull() ?: 0,
            match.groupValues[2].toIntOrNull() ?: 0,
            match.groupValues[3].toDoubleOrNull() ?: 0.0
        )
    }

    private fun parseFfmpegTimeSeconds(line: String): Double? {
        val match = FFMPEG_TIME_REGEX.find(line) ?: return null
        return hmsToSeconds(
            match.groupValues[1].toIntOrNull() ?: 0,
            match.groupValues[2].toIntOrNull() ?: 0,
            match.groupValues[3].toDoubleOrNull() ?: 0.0
        )
    }

    private fun hmsToSeconds(h: Int, m: Int, s: Double): Double {
        return (h * 3600.0) + (m * 60.0) + s
    }

    companion object {
        const val KEY_DOWNLOAD_ID = "download_id"
        const val KEY_CONVERT_ONLY = "convert_only"

        private const val CHANNEL_ID = "savepocket_downloads"
        private const val NOTIFICATION_ID_BASE = 4100

        private val SPEED_REGEX = Regex("""\bat\s+([^\s]+/s)""", RegexOption.IGNORE_CASE)
        private val ETA_REGEX = Regex("""\bETA\s+([0-9:]+)""", RegexOption.IGNORE_CASE)
        private val FFMPEG_DURATION_REGEX = Regex("""Duration:\s*(\d{2}):(\d{2}):(\d{2}(?:\.\d+)?)""")
        private val FFMPEG_TIME_REGEX = Regex("""time=(\d{2}):(\d{2}):(\d{2}(?:\.\d+)?)""")
    }
}

/**
 * Normalizes yt-dlp progress callbacks into strictly monotonic 1..98% progress across
 * auxiliary downloads (subtitles/thumbnails), dual video+audio streams, playlists, and merging.
 */
internal class YtDlpProgressTracker(
    private val isAudioOnly: Boolean
) {
    var highestReportedPct: Int = 1
        private set
    var currentStageLabel: String = "Downloading"
        private set

    private var currentDestinationIsAuxiliary: Boolean = false
    private var mediaStreamIndex: Int = 0
    private var currentStreamMaxRaw: Float = 0f
    private var playlistItemIndex: Int = 0
    private var playlistItemCount: Int = 0

    fun onUpdate(rawProgress: Float, line: String): Int? {
        val trimmedLine = line.trim()
        if (trimmedLine.isNotEmpty()) {
            PLAYLIST_ITEM_REGEX.find(trimmedLine)?.let { match ->
                playlistItemIndex = match.groupValues[1].toIntOrNull() ?: 0
                playlistItemCount = match.groupValues[2].toIntOrNull() ?: 0
                mediaStreamIndex = 0
                currentStreamMaxRaw = 0f
                currentDestinationIsAuxiliary = false
                currentStageLabel = if (playlistItemCount > 1) {
                    "Downloading $playlistItemIndex/$playlistItemCount"
                } else {
                    "Downloading"
                }
            }

            DESTINATION_REGEX.find(trimmedLine)?.let { match ->
                val destPath = match.groupValues[1].trim()
                val ext = destPath.substringAfterLast('.', "").lowercase(Locale.US)
                if (ext in AUXILIARY_EXTENSIONS) {
                    currentDestinationIsAuxiliary = true
                    return null
                } else {
                    if (!currentDestinationIsAuxiliary && currentStreamMaxRaw >= 85f) {
                        mediaStreamIndex++
                        currentStreamMaxRaw = 0f
                    }
                    currentDestinationIsAuxiliary = false
                    currentStageLabel = if (playlistItemCount > 1) {
                        "Downloading $playlistItemIndex/$playlistItemCount"
                    } else if (!isAudioOnly && mediaStreamIndex >= 1) {
                        "Downloading audio"
                    } else {
                        "Downloading"
                    }
                }
            }

            if (POST_PROCESS_PREFIXES.any { trimmedLine.contains(it, ignoreCase = true) }) {
                currentStageLabel = "Finalizing media"
                val postPct = maxOf(highestReportedPct, 96)
                return if (postPct > highestReportedPct) {
                    highestReportedPct = postPct
                    postPct
                } else {
                    null
                }
            }
        }

        val parsedPct = when {
            rawProgress in 0f..100f -> rawProgress
            else -> PERCENT_REGEX.find(trimmedLine)?.groupValues?.getOrNull(1)?.toFloatOrNull()
        } ?: return null

        if (currentDestinationIsAuxiliary) {
            return null
        }

        if (currentStreamMaxRaw >= 90f && parsedPct < 20f) {
            mediaStreamIndex++
            currentStreamMaxRaw = parsedPct
        } else if (parsedPct > currentStreamMaxRaw) {
            currentStreamMaxRaw = parsedPct
        }

        val mapped = when {
            playlistItemCount > 1 && playlistItemIndex in 1..playlistItemCount -> {
                val fraction = ((playlistItemIndex - 1) + (parsedPct / 100f)) / playlistItemCount.toFloat()
                (2f + fraction * 94f).toInt()
            }
            isAudioOnly -> {
                (2f + (parsedPct / 100f) * 90f).toInt()
            }
            mediaStreamIndex == 0 -> {
                (2f + (parsedPct / 100f) * 74f).toInt()
            }
            else -> {
                (76f + (parsedPct / 100f) * 19f).toInt()
            }
        }.coerceIn(1, 98)

        return if (mapped > highestReportedPct) {
            highestReportedPct = mapped
            mapped
        } else {
            null
        }
    }

    companion object {
        private val PLAYLIST_ITEM_REGEX = Regex("""Downloading item (\d+) of (\d+)""", RegexOption.IGNORE_CASE)
        private val DESTINATION_REGEX = Regex("""^\[download\]\s+Destination:\s+(.+)$""", RegexOption.IGNORE_CASE)
        private val PERCENT_REGEX = Regex("""\[download\]\s+(\d+(?:\.\d+)?)%""", RegexOption.IGNORE_CASE)
        private val AUXILIARY_EXTENSIONS = setOf(
            "srt", "vtt", "ass", "ttml", "lrc", "srv1", "srv2", "srv3",
            "jpg", "jpeg", "png", "webp", "json", "description"
        )
        private val POST_PROCESS_PREFIXES = listOf(
            "[Merger]", "[EmbedSubtitle]", "[Metadata]", "[ExtractAudio]", "[SponsorBlock]", "[ModifyChapters]"
        )
    }
}
