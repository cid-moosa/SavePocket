package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.LocalSavePocketColors
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InAppAuthSheet(
    targetUrl: String,
    onCookiesCaptured: (capturedUrl: String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val resolvedStartUrl = remember(targetUrl) {
        val trimmed = targetUrl.trim()
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://www.youtube.com"
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var currentUrl by remember(resolvedStartUrl) { mutableStateOf(resolvedStartUrl) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var isPageLoading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var sessionDetected by remember { mutableStateOf(false) }
    var hasDispatchedCapture by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val initialCookieSnapshot = remember(resolvedStartUrl) {
        snapshotRelevantAuthCookies(resolvedStartUrl)
    }

    val dispatchCapture: (String) -> Unit = { capturedUrl ->
        if (!hasDispatchedCapture) {
            hasDispatchedCapture = true
            runCatching { CookieManager.getInstance().flush() }
            onCookiesCaptured(capturedUrl.ifBlank { resolvedStartUrl })
        }
    }

    LaunchedEffect(sessionDetected) {
        if (sessionDetected && !hasDispatchedCapture) {
            delay(650L)
            dispatchCapture(currentUrl)
        }
    }

    BackHandler(enabled = canGoBack) {
        webViewRef?.goBack()
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.let { webView ->
                runCatching {
                    webView.stopLoading()
                    webView.destroy()
                }
            }
            webViewRef = null
        }
    }

    val currentDomain = remember(currentUrl) {
        extractHostLabel(currentUrl)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.94f)
                .imePadding()
                .navigationBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Sign in to unlock protected video",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = LocalSavePocketColors.current.success,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = currentDomain,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("in_app_auth_domain")
                        )
                    }
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("in_app_auth_cancel_button")
                ) {
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    onClick = { dispatchCapture(currentUrl) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .testTag("in_app_auth_done_button")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Done · Sync",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            // Secondary Browser Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { webViewRef?.goBack() },
                    enabled = canGoBack,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = if (canGoBack) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = { webViewRef?.reload() },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Reload",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Text(
                    text = "Sign in normally, then tap Done · Sync (auto-syncs on completion)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            AnimatedVisibility(
                visible = sessionDetected,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                val extendedColors = LocalSavePocketColors.current
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(extendedColors.successContainer)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = extendedColors.onSuccessContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Sign-in detected — syncing session…",
                        style = MaterialTheme.typography.labelMedium,
                        color = extendedColors.onSuccessContainer
                    )
                }
            }

            if (isPageLoading && loadProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { loadProgress / 100f },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
            } else {
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            }

            // Embedded Android WebView
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                InAppAuthWebView(
                    initialUrl = resolvedStartUrl,
                    onWebViewCreated = { webViewRef = it },
                    onUrlChanged = { updatedUrl, backAvailable ->
                        currentUrl = updatedUrl
                        canGoBack = backAvailable
                        if (!sessionDetected &&
                            hasNewAuthSession(resolvedStartUrl, updatedUrl, initialCookieSnapshot)
                        ) {
                            sessionDetected = true
                        }
                    },
                    onProgressChanged = { progress, loading ->
                        loadProgress = progress
                        isPageLoading = loading
                    },
                    onPageCompleted = { finishedUrl, backAvailable ->
                        currentUrl = finishedUrl
                        canGoBack = backAvailable
                        runCatching { CookieManager.getInstance().flush() }
                        if (!sessionDetected &&
                            hasNewAuthSession(resolvedStartUrl, finishedUrl, initialCookieSnapshot)
                        ) {
                            sessionDetected = true
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("in_app_auth_webview")
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
private fun InAppAuthWebView(
    initialUrl: String,
    onWebViewCreated: (WebView) -> Unit,
    onUrlChanged: (url: String, canGoBack: Boolean) -> Unit,
    onProgressChanged: (progress: Int, isLoading: Boolean) -> Unit,
    onPageCompleted: (url: String, canGoBack: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )

                // Prevent ModalBottomSheet from intercepting vertical WebView scrolls
                setOnTouchListener { view, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN,
                        MotionEvent.ACTION_MOVE -> {
                            view.parent?.requestDisallowInterceptTouchEvent(true)
                        }
                        MotionEvent.ACTION_UP,
                        MotionEvent.ACTION_CANCEL -> {
                            view.parent?.requestDisallowInterceptTouchEvent(false)
                        }
                    }
                    false
                }

                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    javaScriptCanOpenWindowsAutomatically = true
                    setSupportMultipleWindows(false)
                    builtInZoomControls = true
                    displayZoomControls = false
                    userAgentString = userAgentString
                        .replace("; wv)", ")")
                        .replace("; wv;", ";")
                }

                val cookieManager = CookieManager.getInstance()
                cookieManager.setAcceptCookie(true)
                cookieManager.setAcceptThirdPartyCookies(this, true)

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        onProgressChanged(newProgress, newProgress in 1..99)
                    }
                }

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val url = request?.url?.toString().orEmpty()
                        return !(url.startsWith("http://", ignoreCase = true) ||
                            url.startsWith("https://", ignoreCase = true))
                    }

                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        if (!url.isNullOrBlank()) {
                            onUrlChanged(url, view?.canGoBack() == true)
                        }
                        onProgressChanged(10, true)
                    }

                    override fun doUpdateVisitedHistory(
                        view: WebView?,
                        url: String?,
                        isReload: Boolean
                    ) {
                        if (!url.isNullOrBlank()) {
                            onUrlChanged(url, view?.canGoBack() == true)
                        }
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        onProgressChanged(100, false)
                        if (!url.isNullOrBlank()) {
                            onPageCompleted(url, view?.canGoBack() == true)
                        }
                    }
                }

                onWebViewCreated(this)
                loadUrl(initialUrl)
            }
        }
    )
}

private fun extractHostLabel(url: String): String {
    return runCatching { Uri.parse(url).host?.lowercase(Locale.US) }
        .getOrNull()
        ?.takeIf { it.isNotBlank() }
        ?: "browser"
}

private fun snapshotRelevantAuthCookies(targetUrl: String): Map<String, String> {
    val cookieManager = runCatching { CookieManager.getInstance() }.getOrNull() ?: return emptyMap()
    val origins = buildList {
        add(targetUrl)
        val host = extractHostLabel(targetUrl)
        when {
            host.contains("youtube.com") || host.contains("youtu.be") || host.contains("google.com") -> {
                add("https://www.youtube.com")
                add("https://accounts.google.com")
            }
            host.contains("instagram.com") -> add("https://www.instagram.com")
            host.contains("tiktok.com") -> add("https://www.tiktok.com")
            host.contains("x.com") || host.contains("twitter.com") -> {
                add("https://x.com")
                add("https://twitter.com")
            }
            host.contains("reddit.com") -> add("https://www.reddit.com")
            host.contains("facebook.com") -> add("https://www.facebook.com")
        }
    }.distinct()

    val result = mutableMapOf<String, String>()
    for (origin in origins) {
        val rawCookieHeader = cookieManager.getCookie(origin).orEmpty()
        parseCookiePairs(rawCookieHeader).forEach { (name, value) ->
            result[name] = value
        }
    }
    return result
}

private fun hasNewAuthSession(
    initialUrl: String,
    currentUrl: String,
    initialSnapshot: Map<String, String>
): Boolean {
    if (isActiveLoginOrChallengeUrl(currentUrl)) return false

    val cookieManager = runCatching { CookieManager.getInstance() }.getOrNull() ?: return false
    val currentCookies = buildMap {
        putAll(parseCookiePairs(cookieManager.getCookie(currentUrl).orEmpty()))
        putAll(parseCookiePairs(cookieManager.getCookie(initialUrl).orEmpty()))
    }
    if (currentCookies.isEmpty()) return false

    val host = extractHostLabel(currentUrl)
    val expectedSessionNames = when {
        host.contains("youtube.com") || host.contains("google.com") ->
            setOf("SAPISID", "SID", "HSID", "__Secure-3PAPISID", "LOGIN_INFO")
        host.contains("instagram.com") ->
            setOf("sessionid", "ds_user_id")
        host.contains("tiktok.com") ->
            setOf("sessionid", "sid_tt", "uid_tt")
        host.contains("x.com") || host.contains("twitter.com") ->
            setOf("auth_token", "ct0")
        host.contains("reddit.com") ->
            setOf("reddit_session", "token_v2")
        host.contains("facebook.com") ->
            setOf("c_user", "xs")
        else -> emptySet()
    }

    if (expectedSessionNames.isEmpty()) return false

    return expectedSessionNames.any { key ->
        val newValue = currentCookies[key]
        !newValue.isNullOrBlank() && initialSnapshot[key] != newValue
    }
}

private fun isActiveLoginOrChallengeUrl(url: String): Boolean {
    val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return false
    val host = parsed.host?.lowercase(Locale.US).orEmpty()
    val path = parsed.path?.lowercase(Locale.US).orEmpty()
    if (host.contains("accounts.google.") || host.contains("login.")) return true
    val authPathTokens = listOf(
        "/login",
        "/signin",
        "/accounts/login",
        "/challenge",
        "/two_factor",
        "/checkpoint",
        "/servicelogin",
        "/oauth"
    )
    return authPathTokens.any { path.contains(it) }
}

private fun parseCookiePairs(cookieHeader: String): Map<String, String> {
    if (cookieHeader.isBlank()) return emptyMap()
    val map = mutableMapOf<String, String>()
    cookieHeader.split(';').forEach { part ->
        val idx = part.indexOf('=')
        if (idx > 0) {
            val name = part.substring(0, idx).trim()
            val value = part.substring(idx + 1).trim()
            if (name.isNotEmpty()) {
                map[name] = value
            }
        }
    }
    return map
}
