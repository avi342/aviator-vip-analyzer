package br.com.aviatorvip

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Isolated manual test screen. Reads rendered DOM text only.
 * No OCR, API calls, credential access, or writes to strategy engines.
 */
class AppDabiTestActivity : Activity() {
    private lateinit var webView: WebView
    private lateinit var status: TextView
    private var reader: AppDabiDomReader? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(15, 12, 24))
        }
        root.addView(Button(this).apply {
            text = "VOLTAR AO ANALYZER"
            setOnClickListener { finish() }
        })
        status = TextView(this).apply {
            setTextColor(Color.WHITE)
            text = "Abrindo AppDabi. Entre na sua conta e abra Horários."
            setPadding(12, 10, 12, 10)
            gravity = Gravity.CENTER_VERTICAL
        }
        root.addView(status)

        webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    status.text = "Página carregada. Faça login e abra Histórico/Horários."
                    if (reader == null) {
                        reader = AppDabiDomReader(
                            webView = this@AppDabiTestActivity.webView,
                            onCandidates = { values ->
                                runOnUiThread {
                                    status.text = if (values.isEmpty()) {
                                        "Nenhum multiplicador encontrado no DOM visível. Pode estar em iframe protegido."
                                    } else {
                                        "Teste DOM: ${values.size} candidatos: " +
                                            values.take(8).joinToString(", ") { "${it}x" } +
                                            ". Ainda não enviados aos robôs."
                                    }
                                }
                            },
                            onStatus = { message ->
                                runOnUiThread {
                                    if (status.text.startsWith("Página") ||
                                        status.text.startsWith("Teste") ||
                                        status.text.startsWith("Nenhum") ||
                                        status.text.startsWith("Abra")) {
                                        status.text = message
                                    }
                                }
                            }
                        )
                        reader?.start()
                    }
                }
            }
        }
        root.addView(webView, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        webView.loadUrl("https://appdabi.site/conta/welcome")
    }

    override fun onDestroy() {
        reader?.stop()
        reader = null
        webView.stopLoading()
        webView.destroy()
        super.onDestroy()
    }
}
