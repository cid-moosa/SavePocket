package com.example.engine

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.example.data.DownloadEntity
import com.example.data.MediaCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.Locale

data class ExportResult(
    val localFilePath: String?,
    val outputUri: String?,
    val savedFolderLabel: String,
    val mimeType: String,
    val actualSizeBytes: Long
)

class StorageExporter(private val context: Context) {
    private val appContext = context.applicationContext

    fun getStagingDir(): File = File(appContext.filesDir, "ytdlp/staging").apply { mkdirs() }

    fun getJobStagingDir(downloadId: Long): File =
        File(getStagingDir(), "job_$downloadId").apply { mkdirs() }

    fun getConvertTempDir(): File = File(appContext.filesDir, "ytdlp/convert_tmp").apply { mkdirs() }

    fun cleanupJobStagingDir(downloadId: Long) {
        val dir = File(getStagingDir(), "job_$downloadId")
        if (dir.exists()) {
            dir.deleteRecursively()
        }
    }

    suspend fun exportFile(
        sourceFile: File,
        displayTitle: String,
        isAudio: Boolean,
        downloadFolder: String,
        downloadFolderUri: String?,
        preferredFileName: String? = null
    ): ExportResult = withContext(Dispatchers.IO) {
        require(sourceFile.exists() && sourceFile.length() > 0L) {
            "Source media file does not exist or is empty: ${sourceFile.name}"
        }

        val ext = sourceFile.extension.lowercase(Locale.US).ifBlank {
            if (isAudio) "mp3" else "mp4"
        }
        val mimeType = resolveMimeType(ext, isAudio)
        val rawName = preferredFileName?.takeIf { it.isNotBlank() }
            ?: "${sanitizeFileName(displayTitle)}.$ext"
        val fileName = if (rawName.contains('.')) rawName else "$rawName.$ext"
        val fileSize = sourceFile.length()

        // 1. Try persisted SAF tree URI when configured and still granted
        val safResult = tryExportViaSaf(
            sourceFile = sourceFile,
            fileName = fileName,
            mimeType = mimeType,
            downloadFolder = downloadFolder,
            downloadFolderUri = downloadFolderUri,
            fileSize = fileSize
        )
        if (safResult != null) return@withContext safResult

        // 2. Fall back to MediaStore (API 29+) or public/app-external directory (API 24-28)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            exportViaMediaStoreQ(
                sourceFile = sourceFile,
                fileName = fileName,
                mimeType = mimeType,
                isAudio = isAudio,
                downloadFolder = downloadFolder,
                fileSize = fileSize
            )
        } else {
            exportLegacyExternal(
                sourceFile = sourceFile,
                fileName = fileName,
                mimeType = mimeType,
                isAudio = isAudio,
                downloadFolder = downloadFolder,
                fileSize = fileSize
            )
        }
    }

    private fun tryExportViaSaf(
        sourceFile: File,
        fileName: String,
        mimeType: String,
        downloadFolder: String,
        downloadFolderUri: String?,
        fileSize: Long
    ): ExportResult? {
        val rawUri = downloadFolderUri?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val treeUri = runCatching { Uri.parse(rawUri) }.getOrNull() ?: return null
        val hasPersistedPermission = appContext.contentResolver.persistedUriPermissions.any { perm ->
            perm.uri == treeUri && perm.isWritePermission
        }
        if (!hasPersistedPermission) return null

        val treeDoc = DocumentFile.fromTreeUri(appContext, treeUri) ?: return null
        if (!treeDoc.exists() || !treeDoc.canWrite()) return null

        val uniqueName = resolveUniqueSafName(treeDoc, fileName)
        val targetDoc = treeDoc.createFile(mimeType, uniqueName)
            ?: treeDoc.createFile("application/octet-stream", uniqueName)
            ?: return null

        return try {
            appContext.contentResolver.openOutputStream(targetDoc.uri)?.use { out ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(out, DEFAULT_BUFFER_SIZE)
                }
            } ?: return null

            val label = downloadFolder.ifBlank { treeDoc.name ?: "Custom Folder" }
            ExportResult(
                localFilePath = null,
                outputUri = targetDoc.uri.toString(),
                savedFolderLabel = label,
                mimeType = mimeType,
                actualSizeBytes = fileSize
            )
        } catch (_: Exception) {
            runCatching { targetDoc.delete() }
            null
        }
    }

    private fun resolveUniqueSafName(parent: DocumentFile, desiredName: String): String {
        if (parent.findFile(desiredName) == null) return desiredName
        val dot = desiredName.lastIndexOf('.')
        val base = if (dot > 0) desiredName.substring(0, dot) else desiredName
        val ext = if (dot > 0) desiredName.substring(dot) else ""
        for (idx in 2..99) {
            val candidate = "$base ($idx)$ext"
            if (parent.findFile(candidate) == null) return candidate
        }
        return "${base}_${System.currentTimeMillis()}$ext"
    }

    private fun exportViaMediaStoreQ(
        sourceFile: File,
        fileName: String,
        mimeType: String,
        isAudio: Boolean,
        downloadFolder: String,
        fileSize: Long
    ): ExportResult {
        val (collectionUri, relativePath) = resolveMediaStoreTarget(downloadFolder, isAudio)
        val resolver = appContext.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val itemUri = resolver.insert(collectionUri, values)
            ?: throw IOException("Unable to create MediaStore entry in $relativePath")

        try {
            resolver.openOutputStream(itemUri)?.use { out ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(out, DEFAULT_BUFFER_SIZE)
                }
            } ?: throw IOException("Unable to open output stream for $itemUri")

            val publishValues = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            resolver.update(itemUri, publishValues, null, null)

            return ExportResult(
                localFilePath = queryMediaStorePath(itemUri),
                outputUri = itemUri.toString(),
                savedFolderLabel = relativePath.trimEnd('/'),
                mimeType = mimeType,
                actualSizeBytes = fileSize
            )
        } catch (t: Throwable) {
            runCatching { resolver.delete(itemUri, null, null) }
            throw t
        }
    }

    @Suppress("DEPRECATION")
    private fun exportLegacyExternal(
        sourceFile: File,
        fileName: String,
        mimeType: String,
        isAudio: Boolean,
        downloadFolder: String,
        fileSize: Long
    ): ExportResult {
        val normalizedFolder = normalizePresetFolder(downloadFolder, isAudio)
        val topSegment = normalizedFolder.substringBefore('/')
        val subSegment = normalizedFolder.substringAfter('/', "")

        val rootType = when (topSegment.lowercase(Locale.US)) {
            "music" -> Environment.DIRECTORY_MUSIC
            "dcim" -> Environment.DIRECTORY_DCIM
            "download", "downloads" -> Environment.DIRECTORY_DOWNLOADS
            else -> Environment.DIRECTORY_MOVIES
        }

        val publicBase = Environment.getExternalStoragePublicDirectory(rootType)
        val candidateDir = if (subSegment.isNotBlank()) File(publicBase, subSegment) else publicBase
        val targetDir = if (candidateDir.exists() || candidateDir.mkdirs()) {
            candidateDir
        } else {
            val appFallback = appContext.getExternalFilesDir(rootType) ?: appContext.filesDir
            File(appFallback, subSegment.ifBlank { "SavePocket" }).apply { mkdirs() }
        }

        val destFile = resolveUniqueLocalFile(targetDir, fileName)
        sourceFile.inputStream().use { input ->
            destFile.outputStream().use { out ->
                input.copyTo(out, DEFAULT_BUFFER_SIZE)
            }
        }

        MediaScannerConnection.scanFile(
            appContext,
            arrayOf(destFile.absolutePath),
            arrayOf(mimeType),
            null
        )

        val contentUri = runCatching {
            FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", destFile)
        }.getOrElse { Uri.fromFile(destFile) }

        return ExportResult(
            localFilePath = destFile.absolutePath,
            outputUri = contentUri.toString(),
            savedFolderLabel = normalizedFolder,
            mimeType = mimeType,
            actualSizeBytes = fileSize
        )
    }

    private fun resolveUniqueLocalFile(dir: File, desiredName: String): File {
        var candidate = File(dir, desiredName)
        if (!candidate.exists()) return candidate
        val base = candidate.nameWithoutExtension
        val ext = candidate.extension.let { if (it.isNotEmpty()) ".$it" else "" }
        for (idx in 2..99) {
            candidate = File(dir, "$base ($idx)$ext")
            if (!candidate.exists()) return candidate
        }
        return File(dir, "${base}_${System.currentTimeMillis()}$ext")
    }

    private fun resolveMediaStoreTarget(
        downloadFolder: String,
        isAudio: Boolean
    ): Pair<Uri, String> {
        val normalized = normalizePresetFolder(downloadFolder, isAudio)
        val root = normalized.substringBefore('/').lowercase(Locale.US)
        val sub = normalized.substringAfter('/', "SavePocket").ifBlank { "SavePocket" }

        return when {
            root == "download" || root == "downloads" -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Files.getContentUri("external")
                }
                uri to "Download/$sub"
            }
            isAudio -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                }
                val folder = if (root == "music") "Music/$sub" else "Music/SavePocket"
                uri to folder
            }
            root == "dcim" -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                }
                uri to "DCIM/$sub"
            }
            else -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                }
                val folder = if (root == "movies") "Movies/$sub" else "Movies/VideoSaver"
                uri to folder
            }
        }
    }

    private fun normalizePresetFolder(rawFolder: String, isAudio: Boolean): String {
        val trimmed = rawFolder.trim().trim('/').replace('\\', '/')
        if (trimmed.isNotEmpty()) return trimmed
        return if (isAudio) "Music/SavePocket" else "Movies/VideoSaver"
    }

    @Suppress("DEPRECATION")
    private fun queryMediaStorePath(uri: Uri): String? {
        return runCatching {
            appContext.contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns.DATA),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                    if (idx >= 0) cursor.getString(idx)?.takeIf { it.isNotBlank() } else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    suspend fun deleteSavedFile(localFilePath: String?, outputUri: String?): Boolean =
        withContext(Dispatchers.IO) {
            var deleted = false
            if (!outputUri.isNullOrBlank()) {
                val uri = runCatching { Uri.parse(outputUri) }.getOrNull()
                if (uri != null) {
                    if (uri.scheme == "file") {
                        uri.path?.let { path ->
                            val f = File(path)
                            if (f.exists() && f.delete()) deleted = true
                        }
                    } else {
                        val docDeleted = runCatching {
                            DocumentFile.fromSingleUri(appContext, uri)?.delete() == true
                        }.getOrDefault(false)
                        if (docDeleted) {
                            deleted = true
                        } else {
                            val rows = runCatching {
                                appContext.contentResolver.delete(uri, null, null)
                            }.getOrDefault(0)
                            if (rows > 0) deleted = true
                        }
                    }
                }
            }
            if (!localFilePath.isNullOrBlank()) {
                val file = File(localFilePath)
                if (file.exists() && file.delete()) {
                    deleted = true
                }
            }
            deleted
        }

    fun createPlayableUri(context: Context, item: DownloadEntity): Uri? {
        val ctx = context.applicationContext
        val rawOutput = item.outputUri?.trim()?.takeIf { it.isNotEmpty() }
        if (rawOutput != null) {
            val uri = runCatching { Uri.parse(rawOutput) }.getOrNull()
            if (uri != null) {
                when (uri.scheme?.lowercase(Locale.US)) {
                    "content" -> {
                        val readable = runCatching {
                            ctx.contentResolver.openFileDescriptor(uri, "r")?.use { true }
                                ?: ctx.contentResolver.openInputStream(uri)?.use { true }
                                ?: false
                        }.getOrDefault(false)
                        if (readable) return uri
                    }
                    "file" -> {
                        val path = uri.path
                        if (!path.isNullOrBlank()) {
                            val file = File(path)
                            if (file.exists() && file.canRead()) {
                                return runCatching {
                                    FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
                                }.getOrElse { uri }
                            }
                        }
                    }
                }
            }
        }

        val localPath = item.localFilePath?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val file = File(localPath)
        if (!file.exists() || !file.canRead()) return null
        return runCatching {
            FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        }.getOrElse { Uri.fromFile(file) }
    }

    fun resolveMimeTypeForItem(item: DownloadEntity): String {
        val explicit = item.mimeType.trim().takeIf { it.isNotEmpty() }
        if (explicit != null) return explicit
        val isAudio = item.mediaCategory == MediaCategory.AUDIO
        val fromPath = item.localFilePath?.takeIf { it.isNotBlank() }
            ?: item.outputUri?.takeIf { it.isNotBlank() }
            ?: item.targetContainer
        return resolveMimeType(fromPath, isAudio)
    }

    fun openInExternalPlayer(context: Context, item: DownloadEntity): Result<Unit> {
        val uri = createPlayableUri(context, item)
            ?: return Result.failure(IllegalStateException("Saved media file is missing or unreadable"))

        val exactMime = resolveMimeTypeForItem(item)
        val broadMime = if (item.mediaCategory == MediaCategory.AUDIO) "audio/*" else "video/*"

        fun buildViewIntent(mime: String): Intent {
            return Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                clipData = ClipData.newRawUri("", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
        }

        val pm = context.packageManager
        var viewIntent = buildViewIntent(exactMime)
        val exactMatches = pm.queryIntentActivities(viewIntent, PackageManager.MATCH_DEFAULT_ONLY)
        if (exactMatches.isEmpty()) {
            val broadMatches = if (exactMime != broadMime) {
                val broadIntent = buildViewIntent(broadMime)
                val matches = pm.queryIntentActivities(broadIntent, PackageManager.MATCH_DEFAULT_ONLY)
                if (matches.isNotEmpty()) viewIntent = broadIntent
                matches
            } else {
                emptyList()
            }
            if (broadMatches.isEmpty()) {
                return Result.failure(
                    IllegalStateException("No external player app installed for this media type")
                )
            }
        }

        val chooser = Intent.createChooser(viewIntent, item.title.ifBlank { "Open with" }).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        return try {
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: ActivityNotFoundException) {
            Result.failure(IllegalStateException("No external player app installed", e))
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun shareMediaFile(context: Context, item: DownloadEntity): Result<Unit> {
        val uri = createPlayableUri(context, item)
            ?: return Result.failure(IllegalStateException("Saved media file is missing or unreadable"))

        val mime = resolveMimeTypeForItem(item)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, item.title)
            clipData = ClipData.newRawUri("", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        val chooser = Intent.createChooser(shareIntent, "Share media").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        return try {
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun resolveInputFileForConversion(
        context: Context,
        item: DownloadEntity,
        tempDir: File
    ): File? = withContext(Dispatchers.IO) {
        val localPath = item.localFilePath?.trim()?.takeIf { it.isNotEmpty() }
        if (localPath != null) {
            val file = File(localPath)
            if (file.exists() && file.canRead() && file.length() > 0L) {
                return@withContext file
            }
        }

        val uriStr = item.outputUri?.trim()?.takeIf { it.isNotEmpty() } ?: return@withContext null
        val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return@withContext null
        val ctx = context.applicationContext

        val docName = runCatching { DocumentFile.fromSingleUri(ctx, uri)?.name }.getOrNull()
        val extFromDoc = docName?.substringAfterLast('.', "")?.takeIf { it.isNotBlank() }
        val extFromMime = extensionFromMimeType(item.mimeType)
        val ext = (extFromDoc ?: extFromMime ?: "mkv").lowercase(Locale.US)
        val base = sanitizeFileName(item.title.ifBlank { "media_${item.id}" })

        tempDir.mkdirs()
        val stagedCopy = File(tempDir, "${base}_src_${item.id}.$ext")
        return@withContext try {
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                stagedCopy.outputStream().use { out ->
                    input.copyTo(out, DEFAULT_BUFFER_SIZE)
                }
            } ?: return@withContext null
            stagedCopy.takeIf { it.exists() && it.length() > 0L }
        } catch (_: Exception) {
            stagedCopy.delete()
            null
        }
    }

    fun resolveMimeType(extensionOrPath: String, isAudio: Boolean): String {
        val ext = extensionOrPath.substringAfterLast('.').lowercase(Locale.US)
        return when (ext) {
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> if (isAudio) "audio/webm" else "video/webm"
            "mov" -> "video/quicktime"
            "avi" -> "video/x-msvideo"
            "ts" -> "video/mp2t"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "opus" -> "audio/opus"
            "ogg" -> "audio/ogg"
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            "aac" -> "audio/aac"
            else -> if (isAudio) "audio/*" else "video/*"
        }
    }

    private fun extensionFromMimeType(mimeType: String): String? {
        return when (mimeType.lowercase(Locale.US)) {
            "video/mp4" -> "mp4"
            "video/x-matroska" -> "mkv"
            "video/webm", "audio/webm" -> "webm"
            "video/quicktime" -> "mov"
            "audio/mpeg" -> "mp3"
            "audio/mp4" -> "m4a"
            "audio/opus" -> "opus"
            "audio/ogg" -> "ogg"
            "audio/flac" -> "flac"
            "audio/wav" -> "wav"
            "audio/aac" -> "aac"
            else -> null
        }
    }

    fun sanitizeFileName(raw: String): String = Companion.sanitizeFileName(raw)

    companion object {
        private val INVALID_FILENAME_CHARS = Regex("""[\\/:*?"<>|\u0000-\u001F]""")

        fun sanitizeFileName(raw: String): String {
            val cleaned = raw.trim()
                .replace(INVALID_FILENAME_CHARS, "_")
                .replace(Regex("\\s+"), " ")
                .trim('.', ' ')
            return cleaned.take(96).ifBlank { "SavePocket_${System.currentTimeMillis()}" }
        }
    }
}
