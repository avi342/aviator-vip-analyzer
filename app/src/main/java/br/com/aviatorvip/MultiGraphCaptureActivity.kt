package br.com.aviatorvip

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

class MultiGraphCaptureActivity : Activity() {
    private val readers = mutableListOf<AppDabiDomReader>()
    private val webViews = mutableListOf<WebView>()
    private val statusViews = mutableListOf<TextView>()
    private val tabs = mutableListOf<TextView>()
    private val graphNames = listOf("Aviator", "Premium", "VIP", "VIP 2", "Excel")
    private lateinit var graphContainer: FrameLayout
    private lateinit var analysisPanel: TextView
    private var selectedGraphIndex = 0
    private val uiHandler = Handler(Looper.getMainLooper())
    private val refreshAnalysis = object : Runnable {
        override fun run() {
            if (!isFinishing && !isDestroyed) {
                updateAnalysis(selectedGraphIndex)
                uiHandler.postDelayed(this, 1000L)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CookieManager.getInstance().setAcceptCookie(true)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(10, 12, 18))
            setPadding(8, 6, 8, 6)
        }
        root.addView(TextView(this).apply {
            text = "CAPTURA • 5 GRÁFICOS"
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(4, 8, 4, 8)
        })
        val tabScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val tabRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        graphNames.forEachIndexed { index, name ->
            val tab = TextView(this).apply {
                text = "${index + 1} $name"
                textSize = 12f
                gravity = Gravity.CENTER
                setPadding(14, 12, 14, 12)
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.rgb(35, 40, 52))
                setOnClickListener { selectGraph(index) }
            }
            tabs.add(tab)
            tabRow.addView(tab, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { rightMargin = 6 })
        }
        tabScroll.addView(tabRow)
        root.addView(tabScroll)

        analysisPanel = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.WHITE)
            setPadding(8, 8, 8, 8)
            setBackgroundColor(Color.rgb(18, 23, 39))
        }
        root.addView(analysisPanel, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        graphContainer = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        graphNames.forEachIndexed { index, name ->
            val slot = index + 1
            val status = TextView(this).apply {
                text = "Carregando $name..."
                textSize = 11f
                setTextColor(Color.WHITE)
                setPadding(8, 5, 8, 5)
            }
            statusViews.add(status)
            val web = WebView(this).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.loadsImagesAutomatically = true
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        status.text = "Página carregada. Entre e escolha $name nesta aba."
                    }
                }
            }
            webViews.add(web)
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
                            .putInt("graph_${slot}_count", merged.split("|").count { it.isNotBlank() }).apply()
                        sendBroadcast(android.content.Intent("br.com.aviatorvip.ACTION_GRAPH_ROUND").apply {
                            setPackage(packageName)
                            putExtra("graph_slot", slot)
                        })
                        runOnUiThread {
                            status.text = "Capturando • histórico: ${merged.split("|").count { it.isNotBlank() }} rodadas"
                        }
                    }
                },
                onStatus = { message ->
                    runOnUiThread {
                        if (!status.text.toString().startsWith("Capturando")) status.text = message
                    }
                }
            )
            readers.add(reader)
            val page = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                addView(status, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ))
                addView(web, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
                ))
            }
            graphContainer.addView(page, FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            ))
            web.tag = page
            web.loadUrl("https://appdabi.site/conta/welcome")
        }
        root.addView(graphContainer, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        root.addView(TextView(this).apply {
            text = "Cada aba tem captura e histórico separados. Faça login e selecione o jogo em cada uma."
            textSize = 10f
            setTextColor(Color.LTGRAY)
            setPadding(4, 6, 4, 4)
        })
        setContentView(root)
        selectGraph(0)
        uiHandler.post(refreshAnalysis)
    }

    private fun selectGraph(index: Int) {
        selectedGraphIndex = index
        updateAnalysis(index)
        webViews.forEachIndexed { i, web ->
            (web.tag as? View)?.visibility = if (i == index) View.VISIBLE else View.INVISIBLE
        }
        tabs.forEachIndexed { i, tab ->
            tab.setBackgroundColor(if (i == index) Color.rgb(0, 115, 170) else Color.rgb(35, 40, 52))
        }
    }

    private fun updateAnalysis(index: Int) {
        val prefs = getSharedPreferences("multi_graph_capture", MODE_PRIVATE)
        val raw = prefs.getString("graph_${index + 1}_rounds", "").orEmpty()
        val rows = raw.split("|").mapNotNull { item ->
            val p = item.split("@", limit = 2)
            val v = p.getOrNull(0)?.toDoubleOrNull() ?: return@mapNotNull null
            v to p.getOrNull(1).orEmpty()
        }
        val values = rows.map { it.first }
        val hours = rows.map { it.second }
        val times = hours.map { clock ->
            try {
                val p = clock.split(":").map { it.toInt() }
                java.util.Calendar.getInstance().apply {
                    set(java.util.Calendar.HOUR_OF_DAY, p[0])
                    set(java.util.Calendar.MINUTE, p[1])
                    set(java.util.Calendar.SECOND, p[2])
                    set(java.util.Calendar.MILLISECOND, 0)
                }.timeInMillis
            } catch (_: Exception) { 0L }
        }
        val total = values.size
        fun pct(n: Int) = if (total == 0) 0 else n * 100 / total
        val r4 = Robo4Soma.formatar(Robo4Soma.analisar(values, times, hours))
        val r5 = Robo5Soma.formatar(Robo5Soma.analisar(values, times, hours))
        analysisPanel.text = "ANÁLISES • ${graphNames[index]}\n" +
            "RODADAS: $total  |  <2x: ${pct(values.count { it < 2.0 })}%  |  2x+: ${pct(values.count { it >= 2.0 })}%  |  10x+: ${pct(values.count { it >= 10.0 })}%\n\n" +
            "$r4\n\n$r5\n\n" +
            "ROBÔS 1–3: ainda não integrados a este painel."
    }

    override fun onResume() {
        super.onResume()
        webViews.forEach { it.onResume(); it.resumeTimers() }
        readers.forEach { it.start() }
    }

    override fun onPause() { super.onPause() }

    override fun onDestroy() {
        uiHandler.removeCallbacks(refreshAnalysis)
        readers.forEach { it.stop() }
        readers.clear()
        webViews.forEach { it.stopLoading(); it.destroy() }
        webViews.clear()
        super.onDestroy()
    }
}
