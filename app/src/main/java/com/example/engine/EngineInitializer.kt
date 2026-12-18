package com.example.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import com.example.BuildConfig
import com.yausername.aria2c.Aria2c
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

sealed interface EngineInitState {
    data object NotStarted : EngineInitState
    data object Initializing : EngineInitState
    data class Ready(
        val ytdlpVersion: String? = null,
        val ffmpegAvailable: Boolean = false,
        val aria2cAvailable: Boolean = false
    ) : EngineInitState

    data class Failed(val message: String) : EngineInitState
}

sealed interface EngineUpdateResult {
    data class Updated(val dateLabel: String, val version: String?) : EngineUpdateResult
    data class AlreadyUpToDate(val dateLabel: String, val version: String?) : EngineUpdateResult
    data class Error(val message: String) : EngineUpdateResult
}

sealed interface AppUpdateResult {
    data class UpToDate(val currentVersion: String) : AppUpdateResult
    data class UpdateAvailable(
        val currentVersion: String,
        val latestVersion: String,
        val releaseUrl: String?
    ) : AppUpdateResult

    data class OfflineOrError(val currentVersion: String, val message: String) : AppUpdateResult
}

object EngineInitializer {
    private val initMutex = Mutex()
    private val _initState = MutableStateFlow<EngineInitState>(EngineInitState.NotStarted)
    val initState: StateFlow<EngineInitState> = _initState.asStateFlow()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    suspend fun ensureInitialized(context: Context): Boolean = withContext(Dispatchers.IO) {
        val current = _initState.value
        if (current is EngineInitState.Ready) return@withContext true

        initMutex.withLock {
            if (_initState.value is EngineInitState.Ready) return@withLock true
            _initState.value = EngineInitState.Initializing
            val appContext = context.applicationContext

            try {
                YoutubeDL.getInstance().init(appContext)
                FFmpeg.getInstance().init(appContext)
                runCatching { Aria2c.getInstance().init(appContext) }

                val ffmpegAvailable = getFfmpegBinary(appContext) != null
                val aria2cAvailable = getAria2cBinary(appContext) != null
                val version = runCatching { YoutubeDL.getInstance().version(appContext) }.getOrNull()

                _initState.value = EngineInitState.Ready(
                    ytdlpVersion = version,
                    ffmpegAvailable = ffmpegAvailable,
                    aria2cAvailable = aria2cAvailable
                )
                true
            } catch (t: Throwable) {
                _initState.value = EngineInitState.Failed(
                    t.message?.takeIf { it.isNotBlank() } ?: "Failed to initialize download engine"
                )
                false
            }
        }
    }

    fun getFfmpegBinary(context: Context): File? {
        val nativeDir = File(context.applicationContext.applicationInfo.nativeLibraryDir)
        return File(nativeDir, "libffmpeg.so").takeIf { it.exists() }
    }

    fun getAria2cBinary(context: Context): File? {
        val nativeDir = File(context.applicationContext.applicationInfo.nativeLibraryDir)
        return File(nativeDir, "libaria2c.so").takeIf { it.exists() }
    }

    fun isAria2cAvailable(context: Context): Boolean = getAria2cBinary(context) != null

    /**
     * Replicates the library environment used by youtubedl-android so direct FFmpeg
     * invocations resolve bundled shared libraries cleanly on Android.
     */
    fun buildFfmpegEnvironment(context: Context): Map<String, String> {
        val appContext = context.applicationContext
        val packagesRoot = File(appContext.noBackupFilesDir, "youtubedl-android/packages")
        val pythonLib = File(packagesRoot, "python/usr/lib").absolutePath
        val ffmpegLib = File(packagesRoot, "ffmpeg/usr/lib").absolutePath
        val aria2cLib = File(packagesRoot, "aria2c/usr/lib").absolutePath
        val existingLd = System.getenv("LD_LIBRARY_PATH")
        val ldPath = buildString {
            append("$pythonLib:$ffmpegLib:$aria2cLib")
            if (!existingLd.isNullOrBlank()) {
                append(':').append(existingLd)
            }
        }
        val existingPath = System.getenv("PATH").orEmpty()
        val nativeDir = appContext.applicationInfo.nativeLibraryDir
        val combinedPath = if (existingPath.isNotBlank()) "$existingPath:$nativeDir" else nativeDir

        return mapOf(
            "LD_LIBRARY_PATH" to ldPath,
            "TMPDIR" to appContext.cacheDir.absolutePath,
            "PATH" to combinedPath
        )
    }

    suspend fun updateEngine(context: Context): EngineUpdateResult = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        if (!ensureInitialized(appContext)) {
            val failedMessage = (_initState.value as? EngineInitState.Failed)?.message
                ?: "Download engine could not be initialized"
            return@withContext EngineUpdateResult.Error(failedMessage)
        }

        if (!isNetworkAvailable(appContext)) {
            return@withContext EngineUpdateResult.Error("No active internet connection")
        }

        val dateLabel = formatCurrentDate()
        try {
            val status = YoutubeDL.getInstance().updateYoutubeDL(
                appContext,
                YoutubeDL.UpdateChannel.STABLE
            )
            val version = runCatching { YoutubeDL.getInstance().version(appContext) }.getOrNull()
            (_initState.value as? EngineInitState.Ready)?.let { ready ->
                _initState.value = ready.copy(ytdlpVersion = version ?: ready.ytdlpVersion)
            }

            when (status) {
                YoutubeDL.UpdateStatus.DONE -> EngineUpdateResult.Updated(dateLabel, version)
                YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE -> EngineUpdateResult.AlreadyUpToDate(dateLabel, version)
                null -> EngineUpdateResult.Error("Update status unavailable")
            }
        } catch (t: Throwable) {
            EngineUpdateResult.Error(
                t.message?.takeIf { it.isNotBlank() } ?: "Failed to update yt-dlp engine"
            )
        }
    }

    suspend fun checkAppUpdate(
        currentVersionName: String = BuildConfig.VERSION_NAME,
        releaseUrl: String? = null,
        context: Context? = null
    ): AppUpdateResult = withContext(Dispatchers.IO) {
        val cleanCurrent = currentVersionName.trim().ifEmpty { BuildConfig.VERSION_NAME }
        if (context != null && !isNetworkAvailable(context.applicationContext)) {
            return@withContext AppUpdateResult.OfflineOrError(
                currentVersion = cleanCurrent,
                message = "No active internet connection"
            )
        }

        val configuredUrl = releaseUrl?.trim()?.takeIf { it.isNotEmpty() }
            ?: return@withContext AppUpdateResult.UpToDate(cleanCurrent)

        val request = Request.Builder()
            .url(configuredUrl)
            .header("Accept", "application/json")
            .header("User-Agent", "SavePocket/$cleanCurrent Android")
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext AppUpdateResult.OfflineOrError(
                        currentVersion = cleanCurrent,
                        message = "Release check returned HTTP ${response.code}"
                    )
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext AppUpdateResult.UpToDate(cleanCurrent)
                }
                val json = JSONObject(body)
                val rawTag = json.optString("tag_name").ifBlank {
                    json.optString("version")
                }.trim()
                val latestVersion = rawTag.removePrefix("v").removePrefix("V")
                if (latestVersion.isBlank()) {
                    return@withContext AppUpdateResult.UpToDate(cleanCurrent)
                }

                if (compareSemanticVersions(latestVersion, cleanCurrent.removePrefix("v").removePrefix("V")) > 0) {
                    val htmlUrl = json.optString("html_url").takeIf { it.isNotBlank() } ?: configuredUrl
                    AppUpdateResult.UpdateAvailable(
                        currentVersion = cleanCurrent,
                        latestVersion = latestVersion,
                        releaseUrl = htmlUrl
                    )
                } else {
                    AppUpdateResult.UpToDate(cleanCurrent)
                }
            }
        } catch (e: IOException) {
            AppUpdateResult.OfflineOrError(
                currentVersion = cleanCurrent,
                message = e.message ?: "Network error while checking updates"
            )
        } catch (e: Exception) {
            AppUpdateResult.OfflineOrError(
                currentVersion = cleanCurrent,
                message = e.message ?: "Unable to parse release information"
            )
        }
    }

    fun isNetworkAvailable(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun isUnmeteredNetworkAvailable(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val notMetered = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_TEMPORARILY_NOT_METERED)) ||
            !cm.isActiveNetworkMetered
        return hasInternet && notMetered
    }

    fun formatCurrentDate(): String {
        return SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date())
    }

    internal fun compareSemanticVersions(a: String, b: String): Int {
        val partsA = a.split('.', '-', '_').mapNotNull { it.toIntOrNull() }
        val partsB = b.split('.', '-', '_').mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val va = partsA.getOrElse(i) { 0 }
            val vb = partsB.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}
