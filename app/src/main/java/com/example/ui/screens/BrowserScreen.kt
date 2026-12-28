package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberBorder
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberTextMuted
import com.example.ui.theme.CyberTextPrimary
import com.example.ui.theme.CyberVoid
import java.io.ByteArrayInputStream
import java.net.URLEncoder

private val TRACKER_DOMAINS = listOf(
    "doubleclick.net",
    "googlesyndication.com",
    "google-analytics.com",
    "googletagmanager.com",
    "facebook.net",
    "connect.facebook.com",
    "adservice.google.com",
    "scorecardresearch.com",
    "taboola.com",
    "outbrain.com",
    "hotjar.com",
    "mixpanel.com",
    "segment.io",
    "amplitude.com",
    "appsflyer.com",
    "adjust.com"
)

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    onBack: () -> Unit,
    onNotify: (String) -> Unit
) {
    val startUrl = "https://duckduckgo.com/?q=&kae=d"
    var addressInput by rememberSaveable { mutableStateOf("https://duckduckgo.com") }
    var currentUrl by rememberSaveable { mutableStateOf(startUrl) }
    var jsEnabled by rememberSaveable { mutableStateOf(true) }
    var trackerBlockEnabled by rememberSaveable { mutableStateOf(true) }
    var blockedCount by rememberIntStateOfCompat()
    var pageProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val cleanSession: (WebView?) -> Unit = { wv ->
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        wv?.clearCache(true)
        wv?.clearHistory()
        wv?.clearFormData()
    }

    BackHandler {
        val wv = webViewRef
        if (wv?.canGoBack() == true) {
            wv.goBack()
        } else {
            cleanSession(wv)
            onBack()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            cleanSession(webViewRef)
            webViewRef?.destroy()
        }
    }

    fun navigateTo(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return
        val target = when {
            trimmed.startsWith("https://") -> trimmed
            trimmed.startsWith("http://") -> "https://" + trimmed.removePrefix("http://")
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> "https://duckduckgo.com/?q=" + URLEncoder.encode(trimmed, "UTF-8")
        }
        currentUrl = target
        addressInput = target
        webViewRef?.loadUrl(target, mapOf("DNT" to "1", "Sec-GPC" to "1"))
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Address & controls bar
        Surface(color = CyberSurface, border = BorderStroke(1.dp, CyberBorder)) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = { cleanSession(webViewRef); onBack() }, modifier = Modifier.testTag("browser_back_exit")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = CyberTextPrimary)
                    }
                    OutlinedTextField(
                        value = addressInput,
                        onValueChange = { addressInput = it },
                        modifier = Modifier.weight(1f).testTag("browser_url_input"),
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = "HTTPS aktiv", tint = CyberEmerald, modifier = Modifier.size(16.dp)) },
                        placeholder = { Text("URL oder DuckDuckGo-Suche…", color = CyberTextMuted) },
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { navigateTo(addressInput) }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberCyan,
                            unfocusedBorderColor = CyberBorder,
                            focusedContainerColor = CyberVoid,
                            unfocusedContainerColor = CyberVoid,
                            focusedTextColor = CyberTextPrimary,
                            unfocusedTextColor = CyberTextPrimary
                        )
                    )
                    IconButton(onClick = { webViewRef?.reload() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_browser_reload), tint = CyberCyan)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(
                            selected = trackerBlockEnabled,
                            onClick = { trackerBlockEnabled = !trackerBlockEnabled },
                            label = { Text("Schild: $blockedCount", style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyberEmerald.copy(alpha = 0.2f),
                                selectedLabelColor = CyberEmerald
                            )
                        )
                        FilterChip(
                            selected = !jsEnabled,
                            onClick = {
                                jsEnabled = !jsEnabled
                                webViewRef?.settings?.javaScriptEnabled = jsEnabled
                                webViewRef?.reload()
                            },
                            leadingIcon = { Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            label = { Text(if (jsEnabled) "JS An" else "JS Aus", style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyberAmber.copy(alpha = 0.2f),
                                selectedLabelColor = CyberAmber
                            )
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { if (webViewRef?.canGoBack() == true) webViewRef?.goBack() }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_browser_back), tint = CyberCyan)
                        }
                        IconButton(onClick = { if (webViewRef?.canGoForward() == true) webViewRef?.goForward() }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = stringResource(R.string.cd_browser_forward), tint = CyberCyan)
                        }
                        IconButton(
                            onClick = {
                                cleanSession(webViewRef)
                                blockedCount = 0
                                onNotify("Cookies, Cache & Verlauf gelöscht.")
                            }
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = "Sitzung bereinigen", tint = CyberAmber)
                        }
                    }
                }
                if (isLoading && pageProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { pageProgress / 100f },
                        modifier = Modifier.fillMaxWidth().height(2.dp),
                        color = CyberCyan,
                        trackColor = CyberVoid
                    )
                }
            }
        }

        // Real Android WebView
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
                        settings.javaScriptEnabled = jsEnabled
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        settings.setSupportMultipleWindows(false)
                        settings.databaseEnabled = false
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                pageProgress = newProgress
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                                val host = request?.url?.host?.lowercase().orEmpty()
                                if (trackerBlockEnabled && TRACKER_DOMAINS.any { host == it || host.endsWith(".$it") }) {
                                    view?.post { blockedCount += 1 }
                                    return WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))
                                }
                                return super.shouldInterceptRequest(view, request)
                            }

                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                val url = request?.url?.toString().orEmpty()
                                if (url.startsWith("http://")) {
                                    view?.loadUrl("https://" + url.removePrefix("http://"), mapOf("DNT" to "1", "Sec-GPC" to "1"))
                                    return true
                                }
                                return false
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                isLoading = true
                                if (!url.isNullOrBlank()) addressInput = url
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                isLoading = false
                                if (!url.isNullOrBlank()) addressInput = url
                            }
                        }
                        loadUrl(currentUrl, mapOf("DNT" to "1", "Sec-GPC" to "1"))
                        webViewRef = this
                    }
                }
            )
        }
    }
}

@Composable
private fun rememberIntStateOfCompat() = remember { mutableIntStateOf(0) }
