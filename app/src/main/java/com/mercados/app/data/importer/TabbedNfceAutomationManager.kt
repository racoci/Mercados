package com.mercados.app.data.importer

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

sealed interface AutomationResult {
    data class Success(val fullHtml: String, val hasDetailedTabs: Boolean) : AutomationResult
    data class RequiresCaptcha(val webView: WebView) : AutomationResult
    data class Error(val message: String) : AutomationResult
}

object TabbedNfceAutomationManager {

    private const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

    /**
     * Script JavaScript injetado na página da SEFAZ SP para automatizar o clique em "Visualizar em Abas",
     * expandir todas as abas de produtos e tributos, e extrair o DOM completo.
     */
    private val JS_AUTOMATION_SCRIPT = """
        (function() {
            try {
                // 1. Verifica se há CAPTCHA visível na tela
                const hasCaptcha = document.querySelector('iframe[src*="captcha"], iframe[src*="recaptcha"], iframe[src*="hcaptcha"], #divCaptcha, .g-recaptcha');
                if (hasCaptcha && hasCaptcha.offsetParent !== null) {
                    AndroidBridge.onCaptchaDetected();
                    return;
                }

                // 2. Procura botão 'Visualizar em Abas' ou 'Consulta Completa'
                const buttons = Array.from(document.querySelectorAll('input[type="button"], input[type="submit"], button, a'));
                const btnAbas = buttons.find(b => {
                    const txt = (b.value || b.innerText || '').toLowerCase();
                    return txt.includes('visualizar em abas') || txt.includes('abas') || txt.includes('completa');
                });

                if (btnAbas && !window.__abasClicked) {
                    window.__abasClicked = true;
                    btnAbas.click();
                    return;
                }

                // 3. Se as abas já estiverem no DOM, clica em todas para forçar renderização
                const tabLinks = document.querySelectorAll('.aba, .ui-tabs-nav li a, ul.tabs li a, a[href*="aba"]');
                if (tabLinks.length > 0) {
                    tabLinks.forEach(tab => {
                        try { tab.click(); } catch(e) {}
                    });
                }

                // 4. Aguarda meio segundo e entrega o HTML completo
                setTimeout(function() {
                    const fullHtml = document.documentElement.outerHTML;
                    const hasTabs = fullHtml.includes('Geral') || fullHtml.includes('Emitente') || fullHtml.includes('Produtos');
                    AndroidBridge.onHtmlExtracted(fullHtml, hasTabs);
                }, 600);

            } catch (err) {
                AndroidBridge.onError(err.toString());
            }
        })();
    """.trimIndent()

    /**
     * Executa a automação de navegação usando WebView em background no Android.
     */
    @SuppressLint("SetJavaScriptEnabled")
    suspend fun fetchTabbedHtml(
        context: Context,
        qrUrl: String,
        timeoutMs: Long = 25000L
    ): AutomationResult = suspendCancellableCoroutine { continuation ->
        val mainHandler = Handler(Looper.getMainLooper())

        mainHandler.post {
            val webView = WebView(context)
            var isResumed = false

            fun finishWith(result: AutomationResult) {
                if (!isResumed) {
                    isResumed = true
                    mainHandler.removeCallbacksAndMessages(null)
                    try {
                        webView.stopLoading()
                        webView.destroy()
                    } catch (ignored: Exception) {}
                    continuation.resume(result)
                }
            }

            // Timeout de segurança
            mainHandler.postDelayed({
                finishWith(AutomationResult.Error("Tempo limite esgotado ao aguardar navegação pelas abas da SEFAZ."))
            }, timeoutMs)

            webView.settings.apply {
                javaScriptEnabled = true
                userAgentString = DESKTOP_USER_AGENT
                domStorageEnabled = true
                loadWithOverviewMode = true
                useWideViewPort = true
            }

            class WebInterface {
                @JavascriptInterface
                fun onHtmlExtracted(html: String, hasTabs: Boolean) {
                    mainHandler.post {
                        finishWith(AutomationResult.Success(html, hasTabs))
                    }
                }

                @JavascriptInterface
                fun onCaptchaDetected() {
                    mainHandler.post {
                        // Se houver CAPTCHA, avisa que requer resolução pelo usuário
                        finishWith(AutomationResult.RequiresCaptcha(webView))
                    }
                }

                @JavascriptInterface
                fun onError(error: String) {
                    mainHandler.post {
                        finishWith(AutomationResult.Error(error))
                    }
                }
            }

            webView.addJavascriptInterface(WebInterface(), "AndroidBridge")

            webView.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    // Injeta script de clique nas abas
                    view?.evaluateJavascript(JS_AUTOMATION_SCRIPT, null)
                }

                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    return false
                }
            }

            webView.loadUrl(qrUrl)
        }
    }
}
