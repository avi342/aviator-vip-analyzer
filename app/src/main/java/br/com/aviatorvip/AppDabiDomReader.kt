package br.com.aviatorvip

import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import org.json.JSONArray
import org.json.JSONTokener

/**
 * Read-only AppDabi DOM proof of concept.
 * Reads rendered text only; no cookies, storage, credentials, private endpoints,
 * or outbound data. Cross-origin game frames remain inaccessible.
 * Candidates must not enter strategy engines before round/order validation.
 */
class AppDabiDomReader(
    private val webView: WebView,
    private val onCandidates: (List<Double>) -> Unit,
    private val onStatus: (String) -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())
    private var active = false
    private var lastSnapshot = ""

    private val poll = object : Runnable {
        override fun run() {
            if (!active) return
            if (!webView.url.orEmpty().startsWith("https://appdabi.site/")) {
                onStatus("Abra a AppDabi neste navegador para iniciar o teste.")
                handler.postDelayed(this, INTERVAL_MS)
                return
            }
            webView.evaluateJavascript(SCRIPT) { encoded ->
                try {
                    val decoded = JSONTokener(encoded ?: "null").nextValue()
                    val rows = JSONArray(decoded.toString())
                    val values = LinkedHashSet<Double>()
                    for (i in 0 until rows.length()) {
                        val match = MULTIPLIER.find(rows.optString(i)) ?: continue
                        val value = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: continue
                        if (value >= 1.0 && value < 50000.0) values.add(value)
                    }
                    val snapshot = values.joinToString("|") { "%.2f".format(java.util.Locale.US, it) }
                    if (snapshot != lastSnapshot) {
                        lastSnapshot = snapshot
                        onCandidates(values.toList())
                    }
                    onStatus(if (values.isEmpty()) "Nenhum multiplicador legível no DOM."
                        else "Encontrados \${values.size} candidatos; validação pendente.")
                } catch (_: Exception) {
                    onStatus("Não foi possível interpretar o conteúdo DOM.")
                }
                if (active) handler.postDelayed(this, INTERVAL_MS)
            }
        }
    }

    fun start() {
        if (active) return
        active = true
        handler.post(poll)
    }

    fun stop() {
        active = false
        handler.removeCallbacks(poll)
    }

    companion object {
        private const val INTERVAL_MS = 1500L
        private val MULTIPLIER =
            Regex("""(?<![\d.])(\d{1,5}(?:[.,]\d{1,2})?)\s*x""", RegexOption.IGNORE_CASE)

        private const val SCRIPT = """
            (function() {
              const selectors = [
                '.payout', '.payouts-item', '.bubble-multiplier',
                '[class*=payout]', '[class*=PayoutHistory]'
              ];
              const found = [];
              const seen = new Set();
              for (const selector of selectors) {
                let nodes = [];
                try { nodes = document.querySelectorAll(selector); } catch (_) {}
                for (const node of nodes) {
                  const value = (node.innerText || node.textContent || '')
                    .replace(/\s+/g, ' ').trim();
                  if (value && /\d[\d.,]*\s*x/i.test(value) && !seen.has(value)) {
                    seen.add(value);
                    found.push(value);
                  }
                }
              }
              return JSON.stringify(found.slice(0, 100));
            })();
        """
    }
}
