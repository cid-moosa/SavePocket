package com.example.engine

import android.content.Context
import android.webkit.CookieManager
import com.example.data.PreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.File
import java.util.Locale

/**
 * Automatically bridges Android WebView session cookies into an app-private
 * Netscape `cookies.txt` file at `filesDir/ytdlp/cookies.txt` for yt-dlp.
 */
class CookieSyncManager(
    private val context: Context,
    private val preferencesRepository: PreferencesRepository? = null
) {
    private val appContext = context.applicationContext
    private val syncMutex = Mutex()

    val cookiesDir: File
        get() = File(appContext.filesDir, "ytdlp")

    val cookiesFile: File
        get() = File(cookiesDir, "cookies.txt")

    private data class CookieEntry(
        val domain: String,
        val includeSubdomains: Boolean,
        val path: String,
        val secure: Boolean,
        val expiryEpochSeconds: Long,
        val name: String,
        val value: String
    )

    suspend fun syncFromWebView(url: String? = null): Boolean = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            syncInternal(url)
        }
    }

    fun getCookiesFilePathIfValid(url: String? = null): String? {
        val file = cookiesFile
        val needsRefresh = !file.exists() ||
            file.length() == 0L ||
            (url != null && !hasValidCookieEntriesForUrl(file, url))

        if (needsRefresh) {
            runBlocking(Dispatchers.IO) {
                syncMutex.withLock {
                    syncInternal(url)
                }
            }
        }

        return if (hasAnyCookieEntries(file)) file.absolutePath else null
    }

    fun hasAnyCookies(): Boolean = hasAnyCookieEntries(cookiesFile)

    suspend fun clearCookies() = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            runCatching {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
            }
            if (cookiesFile.exists()) {
                cookiesFile.delete()
            }
            preferencesRepository?.clearCookiesLastSyncedAt()
        }
    }

    private suspend fun syncInternal(url: String?): Boolean {
        val cookieManager = runCatching { CookieManager.getInstance() }.getOrNull() ?: return false
        runCatching { cookieManager.flush() }

        val targetUrls = buildTargetUrls(url)
        val expiryEpoch = (System.currentTimeMillis() / 1000L) + COOKIE_TTL_SECONDS
        val deduped = LinkedHashMap<String, CookieEntry>()

        for (target in targetUrls) {
            val rawCookieHeader = runCatching { cookieManager.getCookie(target) }.getOrNull()
            if (rawCookieHeader.isNullOrBlank()) continue

            val parsedUrl = target.toHttpUrlOrNull() ?: continue
            val host = parsedUrl.host.lowercase(Locale.US)
            val isSecure = parsedUrl.isHttps
            val registrableDomain = extractRegistrableDomain(host)
            val cookieDomain = ".$registrableDomain"

            rawCookieHeader.split(';').forEach { pair ->
                val trimmed = pair.trim()
                val eqIdx = trimmed.indexOf('=')
                if (eqIdx <= 0) return@forEach

                val name = sanitizeToken(trimmed.substring(0, eqIdx))
                val value = sanitizeValue(trimmed.substring(eqIdx + 1))
                if (name.isEmpty()) return@forEach

                // Add wildcard-subdomain entry (.example.com) so subdomains share auth cookies
                val wildcardKey = "$cookieDomain|/|$name"
                deduped[wildcardKey] = CookieEntry(
                    domain = cookieDomain,
                    includeSubdomains = true,
                    path = "/",
                    secure = isSecure,
                    expiryEpochSeconds = expiryEpoch,
                    name = name,
                    value = value
                )

                // Also add exact host entry when host differs from registrable domain
                if (host != registrableDomain) {
                    val exactKey = "$host|/|$name"
                    deduped[exactKey] = CookieEntry(
                        domain = host,
                        includeSubdomains = false,
                        path = "/",
                        secure = isSecure,
                        expiryEpochSeconds = expiryEpoch,
                        name = name,
                        value = value
                    )
                }
            }
        }

        if (deduped.isEmpty()) {
            return hasAnyCookieEntries(cookiesFile)
        }

        cookiesDir.mkdirs()
        val tempFile = File(cookiesDir, "cookies.txt.tmp")
        tempFile.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.appendLine("# Netscape HTTP Cookie File")
            writer.appendLine("# https://curl.haxx.se/rfc/cookie_spec.html")
            writer.appendLine("# Managed automatically by SavePocket")
            deduped.values.forEach { entry ->
                writer.append(entry.domain)
                writer.append('\t')
                writer.append(if (entry.includeSubdomains) "TRUE" else "FALSE")
                writer.append('\t')
                writer.append(entry.path)
                writer.append('\t')
                writer.append(if (entry.secure) "TRUE" else "FALSE")
                writer.append('\t')
                writer.append(entry.expiryEpochSeconds.toString())
                writer.append('\t')
                writer.append(entry.name)
                writer.append('\t')
                writer.appendLine(entry.value)
            }
        }

        if (cookiesFile.exists()) {
            cookiesFile.delete()
        }
        val renamed = tempFile.renameTo(cookiesFile)
        if (!renamed) {
            tempFile.copyTo(cookiesFile, overwrite = true)
            tempFile.delete()
        }

        preferencesRepository?.setCookiesLastSyncedAt(System.currentTimeMillis())
        return true
    }

    private fun buildTargetUrls(url: String?): List<String> {
        val targets = LinkedHashSet<String>()
        if (!url.isNullOrBlank()) {
            url.toHttpUrlOrNull()?.let { httpUrl ->
                val host = httpUrl.host.lowercase(Locale.US)
                val scheme = httpUrl.scheme
                targets += "$scheme://$host/"
                val bareHost = host.removePrefix("www.").removePrefix("m.").removePrefix("mobile.")
                targets += "$scheme://$bareHost/"
                targets += "$scheme://www.$bareHost/"
                val reg = extractRegistrableDomain(host)
                targets += "$scheme://$reg/"
                if (reg == "youtube.com" || reg == "youtu.be") {
                    targets += "https://accounts.google.com/"
                    targets += "https://www.google.com/"
                    targets += "https://studio.youtube.com/"
                }
            }
        }
        targets.addAll(DEFAULT_TARGET_URLS)
        return targets.toList()
    }

    private fun extractRegistrableDomain(host: String): String {
        val parts = host.split('.').filter { it.isNotBlank() }
        if (parts.size <= 2) return host
        val secondLevelTlds = setOf("co", "com", "org", "net", "edu", "gov", "ac")
        return if (parts.size >= 3 && parts[parts.size - 2] in secondLevelTlds && parts.last().length == 2) {
            parts.takeLast(3).joinToString(".")
        } else {
            parts.takeLast(2).joinToString(".")
        }
    }

    private fun hasAnyCookieEntries(file: File): Boolean {
        if (!file.exists() || !file.canRead() || file.length() == 0L) return false
        return runCatching {
            file.useLines { lines ->
                lines.any { line ->
                    val trimmed = line.trim()
                    trimmed.isNotEmpty() && !trimmed.startsWith("#") && trimmed.count { it == '\t' } >= 6
                }
            }
        }.getOrDefault(false)
    }

    private fun hasValidCookieEntriesForUrl(file: File, url: String): Boolean {
        if (!hasAnyCookieEntries(file)) return false
        val host = url.toHttpUrlOrNull()?.host?.lowercase(Locale.US) ?: return true
        val regDomain = extractRegistrableDomain(host)
        return runCatching {
            file.useLines { lines ->
                lines.any { line ->
                    val trimmed = line.trim()
                    if (trimmed.isEmpty() || trimmed.startsWith("#")) return@any false
                    val domain = trimmed.substringBefore('\t').lowercase(Locale.US).removePrefix(".")
                    host == domain || host.endsWith(".$domain") || regDomain == domain
                }
            }
        }.getOrDefault(false)
    }

    private fun sanitizeToken(raw: String): String {
        return raw.trim().replace("\t", "").replace("\r", "").replace("\n", "")
    }

    private fun sanitizeValue(raw: String): String {
        return raw.trim().replace("\r", "").replace("\n", "")
    }

    companion object {
        private const val COOKIE_TTL_SECONDS = 30L * 24L * 3600L

        private val DEFAULT_TARGET_URLS = listOf(
            "https://www.youtube.com/",
            "https://m.youtube.com/",
            "https://music.youtube.com/",
            "https://accounts.google.com/",
            "https://www.google.com/",
            "https://www.instagram.com/",
            "https://www.tiktok.com/",
            "https://x.com/",
            "https://twitter.com/",
            "https://www.facebook.com/",
            "https://www.reddit.com/",
            "https://vimeo.com/",
            "https://soundcloud.com/",
            "https://www.twitch.tv/",
            "https://www.bilibili.com/"
        )
    }
}
