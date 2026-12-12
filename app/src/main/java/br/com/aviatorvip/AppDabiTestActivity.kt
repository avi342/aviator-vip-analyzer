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
 * Isolated manual test screen. Candidates are displayed for validation only;
 * they are not sent to strategy engines or persisted as confirmed rounds.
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
                                    val preview = values.take(8).joinToString("  |  ") {
                                        val time = it.clock ?: "--:--:--"
                                        String.format(java.util.Locale.US, "%.2fx", it.multiplier) + " " + time
                                    }
                                    status.text = "DOM: ${values.size} candidatos\n$preview\nAinda não enviados aos robôs."
                                }
                            },
                            onStatus = { message ->
                                runOnUiThread { status.text = message }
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
