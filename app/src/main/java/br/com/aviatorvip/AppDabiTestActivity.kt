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
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

/**
 * Read-only validation screen.
 * Candidate values are shown for manual verification and are NOT sent to
 * the Analyzer or strategy engines until the source is validated.
 */
class AppDabiTestActivity : Activity() {
    private lateinit var webView: WebView
    private lateinit var status: TextView
    private lateinit var candidatesView: TextView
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
            text = "Abrindo AppDabi. Entre na sua conta e abra o gráfico de Horários."
            setPadding(12, 10, 12, 10)
            gravity = Gravity.CENTER_VERTICAL
        }
        root.addView(status)

        candidatesView = TextView(this).apply {
            setTextColor(Color.rgb(190, 220, 255))
            textSize = 14f
            setPadding(12, 8, 12, 8)
            text = "Aguardando leitura dos resultados..."
        }
        val scroll = ScrollView(this).apply { addView(candidatesView) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    status.text = "Página carregada. Faça login e abra o gráfico que vamos validar."
                    if (reader == null) {
                        reader = AppDabiDomReader(
                            webView = this@AppDabiTestActivity.webView,
                            onCandidates = { values, fresh, isBaseline ->
                                // O MainActivity mantém o receptor ativo enquanto esta tela está aberta.
                                // Envia do mais antigo para o mais recente, pois o Analyzer insere no topo.
                                fresh.asReversed().forEach { item ->
                                    val clock = item.clock ?: return@forEach
                                    sendBroadcast(
                                        android.content.Intent("br.com.aviatorvip.ACTION_APPDABI_ROUND")
                                            .setPackage(packageName)
                                            .putExtra("appdabi_multiplier", item.multiplier)
                                            .putExtra("appdabi_clock", clock)
                                    )
                                }
                                runOnUiThread {
                                    val withClock = values.filter { it.clock != null }
                                    val lines = withClock.take(30).mapIndexed { index, item ->
                                        String.format(
                                            Locale.US,
                                            "%02d. %.2fx  •  %s",
                                            index + 1,
                                            item.multiplier,
                                            item.clock
                                        )
                                    }
                                    candidatesView.text = if (lines.isEmpty()) {
                                        "Nenhum resultado com horário identificado.\\n\\nAguardando dados válidos."
                                    } else {
                                        "RESULTADOS DETECTADOS\\n\\n" +
                                            lines.joinToString("\\n") +
                                            "\\n\\nTotal com horário: ${withClock.size}\\nBase inicial: histórico bloqueado. Novas rodadas enviadas: ${fresh.size}."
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
