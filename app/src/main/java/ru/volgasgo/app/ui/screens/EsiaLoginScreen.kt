package ru.volgasgo.app.ui.screens

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.net.http.SslError
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

private class TokenBridge(
    private val onTokenFound: (String) -> Unit,
) {
    @JavascriptInterface
    fun reportToken(token: String?) {
        if (!token.isNullOrBlank() && token != "null") {
            onTokenFound(token)
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun EsiaLoginScreen(
    baseUrl: String,
    onRestoreCookies: () -> Unit,
    onAuthCaptured: (atToken: String?) -> Unit,
) {
    var progress by remember { mutableIntStateOf(0) }
    var currentUrl by remember { mutableStateOf(baseUrl) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var completed by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = currentUrl,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        errorMessage = null
                        completed = false
                        webViewRef?.loadUrl(baseUrl)
                    },
                ) {
                    Text("Заново")
                }
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    onRestoreCookies()
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        setBackgroundColor(AndroidColor.WHITE)

                        val cookieManager = CookieManager.getInstance()
                        cookieManager.setAcceptCookie(true)
                        cookieManager.setAcceptThirdPartyCookies(this, true)

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            javaScriptCanOpenWindowsAutomatically = true
                            loadWithOverviewMode = true
                            useWideViewPort = true
                            builtInZoomControls = true
                            displayZoomControls = false
                            cacheMode = WebSettings.LOAD_DEFAULT
                            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            userAgentString =
                                "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                        }

                        val bridge = TokenBridge { token ->
                            if (!completed) {
                                completed = true
                                post {
                                    cookieManager.flush()
                                    onAuthCaptured(token)
                                }
                            }
                        }
                        addJavascriptInterface(bridge, "ZyfeBridge")

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                progress = newProgress
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val target = request?.url?.toString().orEmpty()
                                return !(target.startsWith("https://") || target.startsWith("http://"))
                            }

                            override fun onPageStarted(
                                view: WebView?,
                                url: String?,
                                favicon: android.graphics.Bitmap?,
                            ) {
                                super.onPageStarted(view, url, favicon)
                                if (!url.isNullOrBlank()) {
                                    currentUrl = url
                                }
                                errorMessage = null
                            }

                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): WebResourceResponse? {
                                val reqUrl = request?.url?.toString().orEmpty()
                                if (reqUrl.contains("sgo.volganet.ru/webapi/")) {
                                    val atHeader = request?.requestHeaders?.get("at")
                                        ?: request?.requestHeaders?.get("AT")
                                    if (!atHeader.isNullOrBlank() && !completed) {
                                        completed = true
                                        view?.post {
                                            CookieManager.getInstance().flush()
                                            onAuthCaptured(atHeader)
                                        }
                                    }
                                }
                                return super.shouldInterceptRequest(view, request)
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?,
                            ) {
                                super.onReceivedError(view, request, error)
                                if (request?.isForMainFrame == true) {
                                    errorMessage = "Не удалось загрузить страницу: ${error?.description ?: "ошибка сети"}"
                                }
                            }

                            override fun onReceivedSslError(
                                view: WebView?,
                                handler: SslErrorHandler?,
                                error: SslError?,
                            ) {
                                handler?.cancel()
                                errorMessage = "Ошибка SSL (${error?.primaryError}): проверьте сертификат Минцифры на устройстве или дату/время."
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                if (!url.isNullOrBlank()) {
                                    currentUrl = url
                                }
                                CookieManager.getInstance().flush()
                                val loaded = url.orEmpty()
                                if (loaded.contains("sgo.volganet.ru") &&
                                    !loaded.contains("esia.gosuslugi.ru") &&
                                    !loaded.contains("login.gosuslugi.ru")
                                ) {
                                    view?.evaluateJavascript(
                                        """
                                        (function() {
                                            try {
                                                for (var i = 0; i < sessionStorage.length; i++) {
                                                    var k = sessionStorage.key(i);
                                                    var v = sessionStorage.getItem(k);
                                                    if (k && k.toLowerCase() === 'at' && v && v.length > 8 && v.length < 128) {
                                                        ZyfeBridge.reportToken(v);
                                                        return;
                                                    }
                                                }
                                                for (var j = 0; j < localStorage.length; j++) {
                                                    var lk = localStorage.key(j);
                                                    var lv = localStorage.getItem(lk);
                                                    if (lk && lk.toLowerCase() === 'at' && lv && lv.length > 8 && lv.length < 128) {
                                                        ZyfeBridge.reportToken(lv);
                                                        return;
                                                    }
                                                }
                                            } catch (e) {}
                                        })();
                                        """.trimIndent(),
                                        null,
                                    )
                                    if (loaded.contains("/angular/school/") && !completed) {
                                        completed = true
                                        onAuthCaptured(null)
                                    }
                                }
                            }
                        }

                        webViewRef = this
                        loadUrl(baseUrl)
                    }
                },
            )

            if (progress == 0 && errorMessage == null) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            errorMessage?.let { err ->
                Surface(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(20.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Button(
                            onClick = {
                                errorMessage = null
                                webViewRef?.reload()
                            },
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("Повторить")
                        }
                    }
                }
            }
        }
    }
}
