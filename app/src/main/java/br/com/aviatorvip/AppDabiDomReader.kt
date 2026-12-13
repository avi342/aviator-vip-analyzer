package br.com.aviatorvip

import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import org.json.JSONArray
import org.json.JSONTokener
import java.util.Locale

/**
 * Read-only AppDabi DOM reader. Keeps equal multipliers when their displayed
 * round clock differs. Does not read cookies/storage/credentials or call APIs.
 */
class AppDabiDomReader(
    private val webView: WebView,
    private val onCandidates: (List<Candidate>, List<Candidate>) -> Unit,
    private val onStatus: (String) -> Unit
) {
    data class Candidate(val multiplier: Double, val clock: String?, val raw: String)

    private val handler = Handler(Looper.getMainLooper())
    private var active = false
    private var lastSnapshot = ""
    private var baselineCaptured = false
    private val knownRoundKeys = LinkedHashSet<String>()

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
                    val payloadText = decoded as? String ?: decoded.toString()
                    val payload = org.json.JSONObject(payloadText)
                    val rows = payload.optJSONArray("values") ?: JSONArray()
                    val iframeCount = payload.optInt("iframeCount", 0)
                    val candidates = ArrayList<Candidate>()
                    for (i in 0 until rows.length()) {
                        val row = rows.optJSONObject(i) ?: continue
                        val value = row.optDouble("multiplier", Double.NaN)
                        if (!value.isFinite() || value < 1.0 || value >= 50000.0) continue
                        val clock = row.optString("clock").takeIf {
                            it.matches(Regex("""\d{2}:\d{2}:\d{2}"""))
                        }
                        candidates.add(Candidate(value, clock, row.optString("raw")))
                    }
                    val snapshot = candidates.joinToString("|") {
                        String.format(Locale.US, "%.2f", it.multiplier) + "@" + (it.clock ?: "?")
                    }
                    if (snapshot != lastSnapshot) {
                        lastSnapshot = snapshot
                        val fresh = ArrayList<Candidate>()
                        if (!baselineCaptured) {
                            // Seed every currently visible round so opening the page never
                            // imports old rounds as if they had just happened.
                            candidates.forEach { item ->
                                if (item.clock != null) {
                                    knownRoundKeys.add(String.format(Locale.US, "%.2f", item.multiplier) + "@" + item.clock)
                                }
                            }
                            baselineCaptured = true
                        } else {
                            candidates.forEach { item ->
                                val key = String.format(Locale.US, "%.2f", item.multiplier) + "@" + (item.clock ?: "?")
                                if (item.clock != null && knownRoundKeys.add(key)) fresh.add(item)
                            }
                        }
                        while (knownRoundKeys.size > 5000) {
                            val iterator = knownRoundKeys.iterator()
                            if (iterator.hasNext()) { iterator.next(); iterator.remove() } else break
                        }
                        onCandidates(candidates, fresh)
                    }
                    onStatus(
                        if (candidates.isEmpty() && iframeCount > 0)
                            "Nenhum resultado no documento principal; há $iframeCount iframe(s)."
                        else if (candidates.isEmpty())
                            "Nenhum multiplicador com horário encontrado no texto visível."
                        else if (baselineCaptured)
                            "${candidates.size} resultados visíveis; aguardando novas rodadas."
                        else
                            "Capturando referência inicial; histórico não será enviado."
                    )
                } catch (_: Exception) {
                    onStatus("Não foi possível interpretar os dados DOM.")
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
        private const val INTERVAL_MS = 700L
        private const val SCRIPT = """
            (function() {
              const text = (document.body && document.body.innerText) ? document.body.innerText : '';
              // Accept only a multiplier immediately followed by its displayed round clock.
              // This excludes unrelated amounts and multiplier-like labels elsewhere on the page.
              const pattern = /(?:^|\n)\s*(\d{1,5}(?:[.,]\d{1,2})?)\s*x\s*\n\s*(\d{2}:\d{2}:\d{2})(?=\s|$)/ig;
              const values = [];
              const seenRoundKeys = new Set();
              let match;
              while ((match = pattern.exec(text)) !== null && values.length < 150) {
                const multiplier = Number(match[1].replace(',', '.'));
                if (!Number.isFinite(multiplier) || multiplier < 1 || multiplier >= 50000) continue;
                const clock = match[2] || null;
                const key = clock + '@' + multiplier.toFixed(2);
                if (!clock || seenRoundKeys.has(key)) continue;
                seenRoundKeys.add(key);
                values.push({multiplier: multiplier, clock: clock, raw: match[0].trim()});
              }
              let iframeCount = 0;
              try { iframeCount = document.querySelectorAll('iframe').length; } catch (_) {}
              return JSON.stringify({values: values, iframeCount: iframeCount});
            })();
        """
    }
}
