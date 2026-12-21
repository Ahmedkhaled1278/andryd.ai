package ai.androidassistant.app.ui.components

import android.annotation.SuppressLint
import android.graphics.Color
import android.webkit.JsResult
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import java.io.ByteArrayInputStream

private const val SANDBOX_ORIGIN = "https://sandbox.invalid/"
private const val SANDBOX_HOST = "sandbox.invalid"

private data class PendingJsDialog(
    val message: String,
    val isConfirm: Boolean,
    val result: JsResult
)

/**
 * Zero-trust sandboxed WebView for running generated self-contained HTML/CSS/JS apps locally.
 * - Zero JavascriptInterface bridges.
 * - Blocks file/content access and external navigation.
 * - Blocks external network requests inside shouldInterceptRequest.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SandboxedWebPreview(
    html: String,
    reloadKey: Int,
    modifier: Modifier = Modifier
) {
    var pendingDialog by remember { mutableStateOf<PendingJsDialog?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            pendingDialog?.result?.cancel()
            pendingDialog = null
            webViewRef?.apply {
                stopLoading()
                loadUrl("about:blank")
                destroy()
            }
            webViewRef = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(Color.WHITE)
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    allowFileAccess = false
                    allowContentAccess = false
                    @Suppress("DEPRECATION")
                    allowFileAccessFromFileURLs = false
                    @Suppress("DEPRECATION")
                    allowUniversalAccessFromFileURLs = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    cacheMode = WebSettings.LOAD_NO_CACHE
                    setSupportZoom(false)
                    builtInZoomControls = false
                    displayZoomControls = false
                    setGeolocationEnabled(false)
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val host = request?.url?.host
                        return host != null && !host.equals(SANDBOX_HOST, ignoreCase = true)
                    }

                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): WebResourceResponse? {
                        val uri = request?.url ?: return null
                        val scheme = uri.scheme?.lowercase().orEmpty()
                        if (scheme == "data" || scheme == "blob") return null
                        val host = uri.host?.lowercase().orEmpty()
                        if (scheme == "https" && host == SANDBOX_HOST) return null
                        return WebResourceResponse(
                            "text/plain",
                            "UTF-8",
                            403,
                            "Blocked",
                            emptyMap(),
                            ByteArrayInputStream(ByteArray(0))
                        )
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onJsAlert(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                        if (result == null) return false
                        pendingDialog = PendingJsDialog(message.orEmpty(), isConfirm = false, result = result)
                        return true
                    }

                    override fun onJsConfirm(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                        if (result == null) return false
                        pendingDialog = PendingJsDialog(message.orEmpty(), isConfirm = true, result = result)
                        return true
                    }
                }
                loadDataWithBaseURL(SANDBOX_ORIGIN, html, "text/html", "UTF-8", null)
                tag = Pair(html.hashCode(), reloadKey)
                webViewRef = this
            }
        },
        update = { webView ->
            val currentSig = Pair(html.hashCode(), reloadKey)
            if (webView.tag != currentSig) {
                webView.tag = currentSig
                webView.loadDataWithBaseURL(SANDBOX_ORIGIN, html, "text/html", "UTF-8", null)
            }
        }
    )

    pendingDialog?.let { dlg ->
        AlertDialog(
            onDismissRequest = {
                dlg.result.cancel()
                pendingDialog = null
            },
            title = { Text("رسالة من التطبيق") },
            text = { Text(dlg.message) },
            confirmButton = {
                TextButton(onClick = {
                    dlg.result.confirm()
                    pendingDialog = null
                }) { Text("موافق") }
            },
            dismissButton = if (dlg.isConfirm) {
                {
                    TextButton(onClick = {
                        dlg.result.cancel()
                        pendingDialog = null
                    }) { Text("إلغاء") }
                }
            } else null
        )
    }
}
