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
                    // evaluateJavascript JSON-encodes the string returned by JSON.stringify(...).
                    // Decode the outer string before parsing the payload object.
                    val payloadText = decoded as? String ?: decoded.toString()
                    val payload = org.json.JSONObject(payloadText)
                    val rows = payload.optJSONArray("values") ?: JSONArray()
                    val iframeCount = payload.optInt("iframeCount", 0)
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
                    onStatus(
                        if (values.isEmpty() && iframeCount > 0)
                            "Nenhum resultado no documento principal; há $iframeCount iframe(s). O jogo pode estar isolado nele."
                        else if (values.isEmpty())
                            "Nenhum multiplicador encontrado no texto visível desta página."
                        else
                            "Encontrados ${values.size} candidatos no DOM; validação pendente."
                    )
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
              const pattern = /(?:^|\s)(\d{1,5}(?:[.,]\d{1,2})?)\s*x\b/ig;
              const found = [];
              const seen = new Set();

              function collect(text) {
                if (!text) return;
                const normalized = text.replace(/\s+/g, ' ').trim();
                pattern.lastIndex = 0;
                let match;
                while ((match = pattern.exec(normalized)) !== null) {
                  const value = match[1].replace(',', '.') + 'x';
                  if (!seen.has(value)) {
                    seen.add(value);
                    found.push(value);
                  }
                  if (found.length >= 100) return;
                }
              }

              // Read visible text from the current document, not just guessed CSS classes.
              try { collect(document.body ? document.body.innerText : ''); } catch (_) {}

              // Also inspect likely history/result nodes in the current same-origin document.
              const selectors = [
                '.payout', '.payouts-item', '.bubble-multiplier',
                '[class*=payout]', '[class*=PayoutHistory]',
                '[class*=history]', '[class*=multiplier]'
              ];
              for (const selector of selectors) {
                let nodes = [];
                try { nodes = document.querySelectorAll(selector); } catch (_) {}
                for (const node of nodes) {
                  collect(node.innerText || node.textContent || '');
                  if (found.length >= 100) break;
                }
                if (found.length >= 100) break;
              }

              // Report iframe presence for diagnosis; do not bypass cross-origin restrictions.
              let frames = 0;
              try { frames = document.querySelectorAll('iframe').length; } catch (_) {}
              return JSON.stringify({values: found.slice(0, 100), iframeCount: frames});
            })();
        """
    }
}
