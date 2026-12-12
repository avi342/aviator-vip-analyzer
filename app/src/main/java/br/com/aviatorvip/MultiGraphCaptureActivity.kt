package br.com.aviatorvip

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

/**
 * Experimental five-instance AppDabi capture screen.
 * Each WebView has its own DOM reader and writes only to its own graph slot.
 * This is a concurrency test; it does not yet run as a background service.
 */
class MultiGraphCaptureActivity : Activity() {
    private val readers = mutableListOf<AppDabiDomReader>()
    private val webViews = mutableListOf<WebView>()
    private val statusViews = mutableListOf<TextView>()
    private val graphNames = listOf("Aviator", "Aviator Premium", "Aviator VIP", "Aviator VIP 2", "Aviator Excel")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CookieManager.getInstance().setAcceptCookie(true)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(10, 12, 18))
            setPadding(8, 8, 8, 8)
        }
        root.addView(TextView(this).apply {
            text = "CAPTURA EXPERIMENTAL • 5 GRÁFICOS"
            textSize = 17f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(4, 10, 4, 10)
        })
        root.addView(TextView(this).apply {
            text = "Entre na AppDabi em cada quadro e selecione um jogo diferente. Faça login no primeiro; os demais podem reutilizar a sessão se o site permitir."
            textSize = 12f
            setTextColor(Color.LTGRAY)
            setPadding(6, 4, 6, 10)
        })

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        graphNames.forEachIndexed { index, name ->
            val slot = index + 1
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(6, 6, 6, 8)
                setBackgroundColor(Color.rgb(25, 29, 40))
            }
            card.addView(TextView(this).apply {
                text = "GRÁFICO $slot • $name"
                textSize = 14f
                setTextColor(Color.rgb(130, 210, 255))
                setPadding(4, 4, 4, 4)
            })
            val status = TextView(this).apply {
                text = "Abrindo AppDabi..."
                textSize = 11f
                setTextColor(Color.WHITE)
                setPadding(4, 4, 4, 6)
            }
            statusViews.add(status)
            card.addView(status)

            val web = WebView(this).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.loadsImagesAutomatically = true
                settings.javaScriptCanOpenWindowsAutomatically = false
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        status.text = "Página aberta. Selecione $name neste quadro."
                    }
                }
            }
            webViews.add(web)
            card.addView(web, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (330 * resources.displayMetrics.density).toInt()
            ))

            val reader = AppDabiDomReader(
                webView = web,
                onCandidates = { _, fresh ->
                    if (fresh.isNotEmpty()) {
                        val prefs = getSharedPreferences("multi_graph_capture", MODE_PRIVATE)
                        val key = "graph_${slot}_rounds"
                        val old = prefs.getString(key, "").orEmpty()
                        val additions = fresh.asReversed().joinToString("|") {
                            String.format(Locale.US, "%.2f", it.multiplier) + "@" + (it.clock ?: "")
                        }
                        val merged = (additions.split("|") + old.split("|"))
                            .filter { it.isNotBlank() }.distinct().take(2000).joinToString("|")
                        prefs.edit().putString(key, merged)
                            .putInt("graph_${slot}_count", merged.split("|").count { it.isNotBlank() })
                            .apply()
                        runOnUiThread {
                            status.text = "Gráfico $slot: +${fresh.size} novas rodadas • histórico separado salvo."
                        }
                    }
                },
                onStatus = { message ->
                    runOnUiThread {
                        if (status.text.toString().startsWith("Gráfico $slot:")) return@runOnUiThread
                        status.text = message
                    }
                }
            )
            readers.add(reader)
            web.loadUrl("https://appdabi.site/conta/welcome")
            column.addView(card, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = (10 * resources.displayMetrics.density).toInt() })
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(column)
        }
        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        webViews.forEach { it.onResume(); it.resumeTimers() }
        readers.forEach { it.start() }
    }

    override fun onPause() {
        // Keep WebView timers active while testing app switching; Android may still
        // throttle background WebViews. Reliable long-running capture needs a service.
        super.onPause()
    }

    override fun onDestroy() {
        readers.forEach { it.stop() }
        readers.clear()
        webViews.forEach {
            it.stopLoading()
            it.destroy()
        }
        webViews.clear()
        super.onDestroy()
    }
}
