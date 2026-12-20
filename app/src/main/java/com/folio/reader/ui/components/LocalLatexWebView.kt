package com.folio.reader.ui.components

import android.annotation.SuppressLint
import android.net.Uri
import android.view.KeyEvent
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.folio.reader.domain.model.BlockSpacingMode
import com.folio.reader.domain.model.TypefaceFamily
import com.folio.reader.domain.model.TypographyPreferences
import com.folio.reader.ui.theme.ReadingThemePalette
import java.io.ByteArrayInputStream
import java.io.File
import kotlin.math.roundToInt

const val FOLIO_STRICT_CSP =
    "default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; img-src file: data:; font-src data: file:;"

/**
 * Callback interface bridging events from the offline document canvas to Compose state.
 */
interface LatexWebViewCallbacks {
    fun onScrollChanged(offsetPx: Int, maxPx: Int, activeOutlineId: String?) {}
    fun onAnchorJump(targetId: String, returnFromId: String?) {}
    fun onSectionToggle(sectionId: String, collapsed: Boolean) {}
    fun onDiagnosticTapped(lineNumber: Int, code: String) {}
    fun onBlockLongPressed(blockId: String, excerpt: String) {}
    fun onCanvasTap() {}
}

/**
 * Imperative controller exposing zero-reload CSS variable updates, anchor jumps,
 * safe scroll flushes, and Volume-Key paged scrolling on the hosted offline WebView.
 */
@Stable
class LocalLatexWebViewController {
    internal var webView: WebView? = null
    internal var lastReportedOutlineId: String? = null

    fun applyTypography(
        preferences: TypographyPreferences,
        palette: ReadingThemePalette,
    ) {
        val bgHex = palette.background.toHexRgb()
        val fgHex = palette.foreground.toHexRgb()
        val accentHex = palette.accent.toHexRgb()
        val blockGapPx = when (preferences.blockSpacing) {
            BlockSpacingMode.COMPACT -> 12
            BlockSpacingMode.BALANCED -> 20
            BlockSpacingMode.RELAXED -> 28
        }
        val fontFamilyCss = when (preferences.typeface) {
            TypefaceFamily.NOTO_SANS -> "'Noto Sans', system-ui, sans-serif"
            TypefaceFamily.NOTO_SERIF -> "'Noto Serif', Georgia, serif"
            TypefaceFamily.JETBRAINS_MONO -> "'JetBrains Mono', monospace"
        }
        val js = """
            (function() {
              var root = document.documentElement.style;
              root.setProperty('--folio-bg', '$bgHex');
              root.setProperty('--folio-fg', '$fgHex');
              root.setProperty('--folio-accent', '$accentHex');
              root.setProperty('--folio-font-size', '${preferences.fontSizeSp}px');
              root.setProperty('--folio-line-height', '${preferences.lineSpacing}');
              root.setProperty('--folio-block-gap', '${blockGapPx}px');
              root.setProperty('--folio-font-family', "$fontFamilyCss");
              root.setProperty('--folio-margin-x', '${preferences.horizontalMarginDp}px');
              document.body.classList.toggle('formula-only', ${preferences.formulaOnlyMode});
            })();
        """.trimIndent()
        webView?.post { webView?.evaluateJavascript(js, null) }
    }

    fun jumpToAnchor(anchorId: String) {
        val safeId = escapeJsString(anchorId)
        val js = """
            (function() {
              var el = document.getElementById('$safeId');
              if (el) {
                el.scrollIntoView({ behavior: 'smooth', block: 'start' });
              }
            })();
        """.trimIndent()
        webView?.post { webView?.evaluateJavascript(js, null) }
    }

    fun restoreScrollPosition(offsetPx: Int, smooth: Boolean = true) {
        if (offsetPx <= 0) return
        val behavior = if (smooth) "smooth" else "instant"
        val js = """
            (function() {
              window.scrollTo({ top: $offsetPx, behavior: '$behavior' });
            })();
        """.trimIndent()
        webView?.post { webView?.evaluateJavascript(js, null) }
    }

    fun flushScrollPosition(callbacks: LatexWebViewCallbacks) {
        val view = webView ?: return
        val offsetPx = view.scrollY.coerceAtLeast(0)
        @Suppress("DEPRECATION")
        val contentHeightPx = (view.contentHeight * view.scale).roundToInt()
        val maxPx = (contentHeightPx - view.height).coerceAtLeast(0)
        callbacks.onScrollChanged(
            offsetPx = offsetPx,
            maxPx = maxPx,
            activeOutlineId = lastReportedOutlineId,
        )
    }

    fun pageScroll(forward: Boolean): Boolean {
        val view = webView ?: return false
        val step = (view.height * 0.85f).toInt().coerceAtLeast(120)
        val delta = if (forward) step else -step
        view.post {
            val target = (view.scrollY + delta).coerceAtLeast(0)
            view.smoothScrollByCompat(target - view.scrollY)
        }
        return true
    }

    fun handleVolumeKey(keyCode: Int, enabled: Boolean): Boolean {
        if (!enabled) return false
        return when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_DOWN -> pageScroll(forward = true)
            KeyEvent.KEYCODE_VOLUME_UP -> pageScroll(forward = false)
            else -> false
        }
    }
}

@Composable
fun rememberLatexWebViewController(): LocalLatexWebViewController = remember {
    LocalLatexWebViewController()
}

/**
 * Hardened strictly offline WebView rendering reflowed LaTeX HTML with blocked
 * external requests, strict CSP enforcement, native overscroll stretch/glow physics,
 * smooth scroll restoration, lifecycle scroll flushes, and leak-free disposal.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LocalLatexWebView(
    htmlPayload: String,
    palette: ReadingThemePalette,
    preferences: TypographyPreferences,
    allowedAssetRoot: File? = null,
    initialScrollOffsetPx: Int = 0,
    controller: LocalLatexWebViewController = rememberLatexWebViewController(),
    callbacks: LatexWebViewCallbacks = remember { object : LatexWebViewCallbacks {} },
    modifier: Modifier = Modifier,
) {
    val currentCallbacks = rememberUpdatedState(callbacks)
    val currentPrefs = rememberUpdatedState(preferences)
    val currentPalette = rememberUpdatedState(palette)
    val currentInitialScroll = rememberUpdatedState(initialScrollOffsetPx)
    val didRestoreScroll = remember(htmlPayload) { mutableStateOf(false) }

    val hardenedHtml = remember(htmlPayload) { injectStrictCspIfMissing(htmlPayload) }
    val baseUrl = remember(allowedAssetRoot) {
        allowedAssetRoot?.let { "file://${it.canonicalPath}/" } ?: "about:blank"
    }
    val allowedCanonicalPrefix = remember(allowedAssetRoot) {
        allowedAssetRoot?.canonicalPath?.trimEnd(File.separatorChar)?.plus(File.separatorChar)
    }

    val bridge = remember {
        object {
            @JavascriptInterface
            fun onScrollChanged(offsetPx: Int, maxPx: Int, activeOutlineId: String?) {
                val cleanedOutline = activeOutlineId?.takeIf { it.isNotBlank() }
                controller.lastReportedOutlineId = cleanedOutline
                currentCallbacks.value.onScrollChanged(
                    offsetPx = offsetPx.coerceAtLeast(0),
                    maxPx = maxPx.coerceAtLeast(0),
                    activeOutlineId = cleanedOutline,
                )
            }

            @JavascriptInterface
            fun onAnchorJump(targetId: String, returnFromId: String?) {
                currentCallbacks.value.onAnchorJump(
                    targetId = targetId,
                    returnFromId = returnFromId?.takeIf { it.isNotBlank() },
                )
            }

            @JavascriptInterface
            fun onSectionToggle(sectionId: String, collapsed: Boolean) {
                currentCallbacks.value.onSectionToggle(sectionId, collapsed)
            }

            @JavascriptInterface
            fun onDiagnosticTapped(lineNumber: Int, code: String) {
                currentCallbacks.value.onDiagnosticTapped(lineNumber, code)
            }

            @JavascriptInterface
            fun onBlockLongPressed(blockId: String, excerpt: String) {
                currentCallbacks.value.onBlockLongPressed(blockId, excerpt)
            }

            @JavascriptInterface
            fun onCanvasTap() {
                currentCallbacks.value.onCanvasTap()
            }
        }
    }

    LaunchedEffect(preferences, palette) {
        controller.applyTypography(preferences, palette)
    }

    // Safe lifecycle-aware scroll flushes when app pauses or stops
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        controller.flushScrollPosition(currentCallbacks.value)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        controller.flushScrollPosition(currentCallbacks.value)
    }

    DisposableEffect(Unit) {
        onDispose {
            controller.flushScrollPosition(currentCallbacks.value)
            controller.webView?.apply {
                stopLoading()
                removeJavascriptInterface("FolioBridge")
                webViewClient = WebViewClient()
                setOnKeyListener(null)
                loadUrl("about:blank")
                clearHistory()
                removeAllViews()
                destroy()
            }
            controller.webView = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                // Enable native Android overscroll stretch/glow physics when content scrolls
                overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
                isVerticalScrollBarEnabled = false
                setBackgroundColor(currentPalette.value.background.toArgb())

                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = false
                    databaseEnabled = false
                    allowContentAccess = false
                    allowFileAccess = allowedAssetRoot != null
                    @Suppress("DEPRECATION")
                    allowFileAccessFromFileURLs = false
                    @Suppress("DEPRECATION")
                    allowUniversalAccessFromFileURLs = false
                    cacheMode = WebSettings.LOAD_NO_CACHE
                    blockNetworkImage = true
                    blockNetworkLoads = true
                    safeBrowsingEnabled = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    setSupportZoom(false)
                }

                addJavascriptInterface(bridge, "FolioBridge")

                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): WebResourceResponse? {
                        val uri = request?.url ?: return blockedResponse()
                        return if (isAllowedLocalUri(uri, allowedCanonicalPrefix)) {
                            super.shouldInterceptRequest(view, request)
                        } else {
                            blockedResponse()
                        }
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): Boolean {
                        val uri = request?.url ?: return true
                        val fragment = uri.fragment
                        if (uri.scheme.equals("folio", ignoreCase = true) && !fragment.isNullOrBlank()) {
                            currentCallbacks.value.onAnchorJump(fragment, null)
                            return true
                        }
                        return true
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        controller.applyTypography(currentPrefs.value, currentPalette.value)
                        val targetOffset = currentInitialScroll.value
                        if (!didRestoreScroll.value && targetOffset > 0 && url != "about:blank") {
                            didRestoreScroll.value = true
                            controller.restoreScrollPosition(offsetPx = targetOffset, smooth = true)
                        }
                    }
                }

                setOnKeyListener { _, keyCode, event ->
                    event.action == KeyEvent.ACTION_DOWN &&
                        controller.handleVolumeKey(keyCode, currentPrefs.value.volumeKeyScrollEnabled)
                }

                controller.webView = this
                loadDataWithBaseURL(baseUrl, hardenedHtml, "text/html", "UTF-8", null)
                tag = hardenedHtml.hashCode()
            }
        },
        update = { webView ->
            webView.setBackgroundColor(palette.background.toArgb())
            val payloadHash = hardenedHtml.hashCode()
            if (webView.tag != payloadHash) {
                didRestoreScroll.value = false
                webView.tag = payloadHash
                webView.loadDataWithBaseURL(baseUrl, hardenedHtml, "text/html", "UTF-8", null)
            }
        },
    )
}

private fun isAllowedLocalUri(uri: Uri, allowedCanonicalPrefix: String?): Boolean {
    return when (uri.scheme?.lowercase()) {
        "data", "about" -> true
        "file" -> {
            if (allowedCanonicalPrefix == null) return false
            val path = uri.path ?: return false
            val canonical = try {
                File(path).canonicalPath
            } catch (_: Exception) {
                return false
            }
            canonical.startsWith(allowedCanonicalPrefix)
        }
        else -> false
    }
}

private fun blockedResponse(): WebResourceResponse = WebResourceResponse(
    "text/plain",
    "UTF-8",
    403,
    "Blocked Offline",
    emptyMap(),
    ByteArrayInputStream(ByteArray(0)),
)

private fun injectStrictCspIfMissing(html: String): String {
    if (html.contains("Content-Security-Policy", ignoreCase = true)) return html
    val metaTag = """<meta http-equiv="Content-Security-Policy" content="$FOLIO_STRICT_CSP">"""
    return if (html.contains("<head>", ignoreCase = true)) {
        html.replaceFirst(Regex("<head>", RegexOption.IGNORE_CASE), "<head>\n$metaTag")
    } else {
        "<!DOCTYPE html><html><head>$metaTag</head><body>$html</body></html>"
    }
}

private fun WebView.smoothScrollByCompat(deltaY: Int) {
    evaluateJavascript("window.scrollBy({ top: $deltaY, behavior: 'smooth' });", null)
}

private fun androidx.compose.ui.graphics.Color.toHexRgb(): String {
    val r = (red * 255f).toInt().coerceIn(0, 255)
    val g = (green * 255f).toInt().coerceIn(0, 255)
    val b = (blue * 255f).toInt().coerceIn(0, 255)
    return "#%02X%02X%02X".format(r, g, b)
}

private fun escapeJsString(value: String): String =
    value.replace("\\", "\\\\").replace("'", "\\'").replace("\n", "")
