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
    companion object {
        const val ACTION_APPDABI_ROUND = "br.com.aviatorvip.ACTION_APPDABI_ROUND"
        const val EXTRA_MULTIPLIER = "appdabi_multiplier"
        const val EXTRA_CLOCK = "appdabi_clock"
    }
    private lateinit var webView: WebView
    private lateinit var status: TextView
    private var reader: AppDabiDomReader? = null
    private var baselineRoundKeys: Set<String>? = null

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
                                    val comHorario = values.filter { it.clock != null }
                                    fun key(c: AppDabiDomReader.Candidate) =
                                        "${c.clock}|${String.format(java.util.Locale.US, "%.2f", c.multiplier)}"
                                    val atuais = comHorario.map(::key).toSet()
                                    val anterior = baselineRoundKeys
                                    if (anterior == null && atuais.isNotEmpty()) {
                                        baselineRoundKeys = atuais
                                        status.text = "Base inicial: ${comHorario.size} resultados. Aguardando próxima rodada."
                                    } else if (anterior != null) {
                                        val novos = comHorario.filter { key(it) !in anterior }
                                        novos.asReversed().forEach { candidato ->
                                            sendBroadcast(android.content.Intent(ACTION_APPDABI_ROUND).apply {
                                                setPackage(packageName)
                                                putExtra(EXTRA_MULTIPLIER, candidato.multiplier)
                                                putExtra(EXTRA_CLOCK, candidato.clock)
                                            })
                                        }
                                        baselineRoundKeys = atuais
                                        status.text = if (novos.isEmpty()) {
                                            "AppDabi ao vivo: aguardando nova rodada. Base: ${comHorario.size}."
                                        } else {
                                            "AppDabi: ${novos.size} nova(s) rodada(s) enviada(s) ao Analyzer."
                                        }
                                    }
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
