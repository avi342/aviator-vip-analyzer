
package br.com.aviatorvip

import android.app.Activity
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.*
import java.util.Locale
import java.text.SimpleDateFormat
import java.util.Date
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var contadorDezX: TextView
    private lateinit var relogioDigital: TextClock
    private lateinit var entrada: EditText
    
private lateinit var historico: LinearLayout
    private lateinit var painelEstrategia: TextView
    private lateinit var painelEstatisticas: TextView
    private lateinit var quadroPadroes: LinearLayout
    private lateinit var quadroDezX: LinearLayout
    private lateinit var quadroEstrategias: LinearLayout
    private lateinit var gradeResultados: GridLayout
    private lateinit var botaoHistorico: Button
    private lateinit var botaoPainelCompleto: Button
    private lateinit var painelCompleto: LinearLayout
    private lateinit var painelFrequencia: TextView
    private lateinit var painelReacoes: TextView
    private lateinit var painelPadraoCores: TextView
    private lateinit var painelFaixas: LinearLayout
    private lateinit var quadroRadarQuebras: LinearLayout
    private lateinit var painelRobo: TextView
    private lateinit var painelRobo4: TextView
    private lateinit var painelQualidade: TextView
    private lateinit var painelGatilhoCores: TextView
    private lateinit var painelGatilhoQuebras: TextView
    private data class Reacao(val alvo: Double, val antes: List<Double>, val depois: MutableList<Double>)
    private val reacoes = mutableListOf<Reacao>()
    private var historicoExpandido = false
    private var inicioGraficoTempoReal = 0L
    private var painelExpandido = false
    private var inicioAnaliseSessao = 0L
    private val posicoesRolagemFaixas = mutableMapOf<String, Int>()
    private val atualizadorMinutos = Handler(Looper.getMainLooper())
    private val atualizarMinutosRunnable = object : Runnable {
        override fun run() {
            atualizarContadorDezX()
            atualizarBibliotecaPadroes()
            atualizarRobo()
            atualizarRobo4()
            atualizarPainelQualidade()
            atualizadorMinutos.postDelayed(this, 1000L)
        }
    }
    private var colunasHistorico = 9
    private lateinit var textoZoomHistorico: TextView
    private lateinit var campoQuantidade: EditText
    private lateinit var campoMinimo: EditText
    private lateinit var campoMaximo: EditText
    private lateinit var seletorCor: Spinner
    private var filtroRapido = "Todos"
    
    private var jogoAtivo = "AirJet"
    private var graficoSelecionado = 1
    private val nomesGraficos = listOf("Aviator", "Premium", "VIP", "VIP 2", "Excel")
    private val botoesGraficos = mutableListOf<Button>()
    private val resultados = mutableListOf<Double>()
    private val horarios = mutableListOf<String>()
    private val marcasTempo = mutableListOf<Long>()
    private var candidatoOCR: Double? = null
    private var leiturasDoCandidato = 0 
    private var rodadaRegistrada = false
    private var historicoOCRAnterior = emptyList<Double>()
private var primeiraLeituraOCR = true
    private val padrao = Regex("""(?i)(\d{1,5}(?:[.,]\d{1,2})?)\s*x""")

    private val receptor = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == "br.com.aviatorvip.ACTION_APPDABI_ROUND") {
                val valor = intent.getDoubleExtra("appdabi_multiplier", Double.NaN)
                val horario = intent.getStringExtra("appdabi_clock").orEmpty()
                if (valor.isFinite() && horario.isNotBlank()) registrarResultadoAppDabi(valor, horario)
                return
            }
            if (intent?.action == "br.com.aviatorvip.ACTION_GRAPH_ROUND") {
                val indice = intent.getIntExtra("graph_slot", -1)
                if (indice == graficoSelecionado) carregarHistoricoGrafico(indice)
                return
            }
            val texto = intent?.getStringExtra(ScreenCaptureService.EXTRA_TEXT).orEmpty()
            processarOCR(texto)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        carregarHistoricoJogo(jogoAtivo, migrarLegado = true)
        inicioGraficoTempoReal = getSharedPreferences("aviator", MODE_PRIVATE)
            .getLong("grafico_inicio_tempo_real", 0L)
        iniciarNovaSessaoAnalise()
        carregarReacoes()
        if (reacoes.isEmpty()) reconstruirReacoesDoHistorico()

        val tela = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(3, 3, 3, 3)
            setBackgroundColor(Color.BLACK)
        }

        val controlesCaptura = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val iniciar = Button(this).apply {
            text = "▶ OCR"
            setOnClickListener { solicitarCaptura() }
            estilizarBotao(this, Color.rgb(15, 125, 115), Color.rgb(75, 235, 205))
            textSize = 8f
            minimumHeight = 0
            minHeight = 0
            minimumWidth = 0
            setPadding(2, 0, 2, 0)
            isAllCaps = false
        }
        val parar = Button(this).apply {
            text = "■ Parar"
            setOnClickListener {
                stopService(Intent(this@MainActivity, ScreenCaptureService::class.java))
                status.text = "Captura parada."
            }
            estilizarBotao(this, Color.rgb(75, 35, 65), Color.rgb(230, 85, 155))
            textSize = 8f
            minimumHeight = 0
            minHeight = 0
            minimumWidth = 0
            setPadding(2, 0, 2, 0)
            isAllCaps = false
        }
        val alturaControle = (23 * resources.displayMetrics.density).toInt()
        val appDabi = Button(this).apply {
            text = "APPDABI"
            setOnClickListener {
                startActivity(Intent(this@MainActivity, AppDabiTestActivity::class.java))
            }
            estilizarBotao(this, Color.rgb(65, 35, 105), Color.rgb(185, 125, 255))
            textSize = 8f
            minimumHeight = 0
            minHeight = 0
            minimumWidth = 0
            setPadding(2, 0, 2, 0)
            isAllCaps = false
        }
        controlesCaptura.addView(iniciar, LinearLayout.LayoutParams(0, alturaControle, 1f).apply { marginEnd = 2 })
        controlesCaptura.addView(parar, LinearLayout.LayoutParams(0, alturaControle, 0.8f).apply { marginStart = 2 })
        controlesCaptura.addView(appDabi, LinearLayout.LayoutParams(0, alturaControle, 0.8f).apply { marginStart = 2 })
        val cincoGraficos = Button(this).apply {
            text = "5 GRÁFICOS"
            setOnClickListener {
                startActivity(Intent(this@MainActivity, MultiGraphCaptureActivity::class.java))
            }
            estilizarBotao(this, Color.rgb(20, 75, 85), Color.rgb(90, 220, 210))
            textSize = 8f
            minimumHeight = 0
            minHeight = 0
            minimumWidth = 0
            setPadding(2, 0, 2, 0)
            isAllCaps = false
        }
        controlesCaptura.addView(cincoGraficos, LinearLayout.LayoutParams(0, alturaControle, 0.9f).apply { marginStart = 2 })
        val resetar = Button(this).apply {
            text = "↻ RESET"
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("APAGAR TODO O HISTÓRICO?")
                    .setMessage("Esta ação apagará todos os multiplicadores registrados, análises, médias, contadores, gatilhos, reações e ciclos do Radar de TODOS os jogos. Não será possível recuperar esses dados.")
                    .setNegativeButton("CANCELAR", null)
                    .setPositiveButton("APAGAR TUDO") { _, _ ->
                        stopService(Intent(this@MainActivity, ScreenCaptureService::class.java))
                        val prefs = getSharedPreferences("aviator", MODE_PRIVATE)
                        val editor = prefs.edit()
                        prefs.all.keys.filter { chave ->
                            chave == "resultados" || chave == "horarios_resultados" ||
                            chave == "tempos_resultados" || chave == "reacoes_3x" ||
                            chave.endsWith("_resultados") || chave.endsWith("_horarios") ||
                            chave.endsWith("_tempos") || chave.endsWith("_round_ids") ||
                            chave.startsWith("reacoes_3x_") || chave.startsWith("radar") ||
                            chave.startsWith("vip_") || chave.startsWith("radar_quebras")
                        }.forEach { editor.remove(it) }
                        editor.putLong("grafico_inicio_tempo_real", System.currentTimeMillis())
                        editor.apply()
                        resultados.clear()
                        horarios.clear()
                        marcasTempo.clear()
                        reacoes.clear()
                        candidatoOCR = null
                        leiturasDoCandidato = 0
                        rodadaRegistrada = false
                        historicoExpandido = false
                        inicioGraficoTempoReal = System.currentTimeMillis()
                        iniciarNovaSessaoAnalise()
                        salvar()
                        salvarReacoes()
                        atualizarHistorico()
                        atualizarGrade()
                        atualizarFrequencia()
                        atualizarContadorDezX()
                        avaliarEstrategia()
                        atualizarBibliotecaPadroes()
                        atualizarReacoes()
                        atualizarPadraoCores30()
                        status.text = "Tudo apagado. Histórico e análises reiniciados."
                    }.show()
            }
            estilizarBotao(this, Color.rgb(85, 35, 45), Color.rgb(245, 90, 130))
        }
        controlesCaptura.addView(resetar, LinearLayout.LayoutParams(0, alturaControle, 0.8f).apply { marginStart = 2 })
        tela.addView(controlesCaptura, LinearLayout.LayoutParams(-1, alturaControle).apply { bottomMargin = 2 })
        val selecaoGraficos = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        for (indice in 1..5) {
            val botao = Button(this).apply {
                text = indice.toString(); textSize = 10f; isAllCaps = false
                minimumHeight = (25 * resources.displayMetrics.density).toInt(); minHeight = minimumHeight
                minimumWidth = 0; setPadding(0, 0, 0, 0)
                setOnClickListener { selecionarGrafico(indice) }
            }
            botoesGraficos.add(botao)
            selecaoGraficos.addView(botao, LinearLayout.LayoutParams(0, (25 * resources.displayMetrics.density).toInt(), 1f).apply { setMargins(2, 0, 2, 2) })
        }
        tela.addView(selecaoGraficos)
        atualizarBotoesGraficos()

        val linhaStatus = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        status = TextView(this).apply {
            text = "Aguardando captura..."
            textSize = 13f
            gravity = Gravity.CENTER_VERTICAL
            setTextColor(Color.WHITE)
            setPadding(3, 2, 3, 2)
        }
        contadorDezX = TextView(this).apply {
            text = "10x: --"
            textSize = 18f
            gravity = Gravity.CENTER_VERTICAL or Gravity.END
            setTextColor(Color.rgb(255, 105, 190))
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(2, 2, 3, 2)
            maxLines = 1
        }
        relogioDigital = TextClock(this).apply {
            format12Hour = "HH:mm:ss"
            format24Hour = "HH:mm:ss"
            timeZone = java.util.TimeZone.getDefault().id
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(2, 2, 2, 2)
        }
        val alturaStatus = (34 * resources.displayMetrics.density).toInt()
        linhaStatus.addView(status, LinearLayout.LayoutParams(0, alturaStatus, 1f))
        linhaStatus.addView(relogioDigital, LinearLayout.LayoutParams((68 * resources.displayMetrics.density).toInt(), alturaStatus))
        linhaStatus.addView(contadorDezX, LinearLayout.LayoutParams(-2, alturaStatus))
        tela.addView(linhaStatus)

        gradeResultados = GridLayout(this).apply {
            columnCount = 9
            rowCount = 2
            alignmentMode = GridLayout.ALIGN_BOUNDS
            useDefaultMargins = false
            setPadding(1, 1, 1, 1)
            setBackgroundColor(Color.BLACK)
        }
        gradeResultados.visibility = View.GONE
        // Grade histórica mantida internamente, mas removida da tela principal.

        botaoHistorico = Button(this).apply {
            text = "MOSTRAR GRÁFICO"
            textSize = 9f
            isAllCaps = false
            setTextColor(Color.WHITE)
            minimumHeight = (25 * resources.displayMetrics.density).toInt()
            minHeight = minimumHeight
            minimumWidth = 0
            setPadding(2, 0, 2, 0)
            background = cartao(Color.rgb(25, 31, 49))
            setOnClickListener {
                historicoExpandido = !historicoExpandido
                gradeResultados.visibility = if (historicoExpandido) View.VISIBLE else View.GONE
                text = if (historicoExpandido) "RECOLHER GRÁFICO" else "MOSTRAR GRÁFICO"
                atualizarGrade()
            }
        }
        // Botão de gráfico removido da interface enxuta.

        quadroPadroes = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(4, 3, 4, 3)
            setBackgroundColor(Color.BLACK)
        }
        quadroDezX = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(4, 3, 4, 3)
            setBackgroundColor(Color.BLACK)
        }
        quadroRadarQuebras = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(7, 6, 7, 6)
            background = cartao(Color.rgb(18, 23, 39))
        }
        botaoPainelCompleto = Button(this).apply {
            text = "MOSTRAR RESTANTE DO PAINEL"
            textSize = 10f
            isAllCaps = false
            setTextColor(Color.WHITE)
            minimumHeight = (29 * resources.displayMetrics.density).toInt()
            minHeight = minimumHeight
            background = cartao(Color.rgb(25, 31, 49))
            setOnClickListener {
                painelExpandido = !painelExpandido
                painelCompleto.visibility = if (painelExpandido) View.VISIBLE else View.GONE
                text = if (painelExpandido) "RECOLHER PAINEL" else "MOSTRAR RESTANTE DO PAINEL"
            }
        }
        botaoPainelCompleto.visibility = View.GONE
        painelFrequencia = TextView(this).apply {
            textSize = 9f
            setTextColor(Color.WHITE)
            setPadding(5, 3, 5, 3)
            typeface = android.graphics.Typeface.MONOSPACE
            background = cartao(Color.rgb(22, 25, 38))
        }
        painelReacoes = TextView(this).apply {
            textSize = 9f
            setTextColor(Color.WHITE)
            setPadding(5, 3, 5, 3)
            typeface = android.graphics.Typeface.MONOSPACE
            background = cartao(Color.rgb(22, 25, 38))
        }
        painelPadraoCores = TextView(this).apply {
            textSize = 10f
            setTextColor(Color.WHITE)
            setPadding(6, 5, 6, 5)
            typeface = android.graphics.Typeface.MONOSPACE
            background = cartao(Color.rgb(22, 25, 38))
        }
        painelFaixas = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(10, 9, 10, 9)
            background = cartao(Color.rgb(18, 23, 39))
        }
        painelRobo = TextView(this).apply {
            text = "ROBÔ 3x+ • analisando histórico..."
            textSize = 10f
            setTextColor(Color.WHITE)
            setPadding(6, 5, 6, 5)
            typeface = android.graphics.Typeface.MONOSPACE
            background = cartao(Color.BLACK)
        }
        tela.addView(painelRobo, margem())
        painelRobo4 = TextView(this).apply {
            text = "ROBÔ 4 • SOMA ENTRE ROSAS 10x+\nAGUARDANDO DOIS MULTIPLICADORES ROSA"
            textSize = 9f
            setTextColor(Color.rgb(245, 175, 210))
            setPadding(6, 5, 6, 5)
            typeface = android.graphics.Typeface.MONOSPACE
            background = cartao(Color.rgb(25, 18, 31))
        }
        tela.addView(painelRobo4, margem())
        painelQualidade = TextView(this).apply {
            text = "QUALIDADE 20–40 MIN  •  AGUARDANDO\\n<2x --%  |  2x+ --%  |  10x+ --%"
            textSize = 9f
            setTextColor(Color.WHITE)
            setPadding(5, 3, 5, 3)
            maxLines = 2
            setLineSpacing(0f, 1f)
            background = cartao(Color.rgb(24, 28, 36))
        }
        tela.addView(painelQualidade, margem())

        painelCompleto = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.VISIBLE
            // Faixas e Radar de Quebras já fazem parte dos seis sinais do Robô.
            // Mantém visíveis abaixo dele os padrões e a minutagem como módulos complementares.
            addView(quadroPadroes, margem())
        }
        tela.addView(painelCompleto, margem())

        painelEstrategia = TextView(this).apply { setTextColor(Color.WHITE); textSize = 14f }
        painelEstatisticas = TextView(this).apply { setTextColor(Color.WHITE); textSize = 14f }
        quadroEstrategias = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        
        val rolagemTela = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(Color.BLACK)
            addView(tela)
        }
        setContentView(rolagemTela)
        carregarHistoricoGrafico(graficoSelecionado)
        atualizarHistorico()
        atualizarContadorDezX()
        atualizarGrade()
        avaliarEstrategia()
        atualizarBibliotecaPadroes()
        atualizarRadarQuebras()
        atualizarFrequencia()
        atualizarReacoes()
        atualizarPadraoCores30()
        atualizarRobo()
        atualizarRobo4()
        atualizadorMinutos.post(atualizarMinutosRunnable)

    }

    private fun solicitarImportacaoJogo(nomeJogo: String) {
        val campoChave = EditText(this).apply {
            hint = "Cole aqui sua chave GameData365"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 8, 32, 0)
            addView(campoChave)
            addView(TextView(this@MainActivity).apply {
                text = "A chave será usada nesta consulta e não será salva no aplicativo nem no GitHub."
                textSize = 12f
                setTextColor(Color.LTGRAY)
                setPadding(0, 8, 0, 0)
            })
        }
        AlertDialog.Builder(this)
            .setTitle("Importar histórico $nomeJogo")
            .setMessage("A consulta identifica o jogo pela lista liberada para sua chave e busca até 50 rodadas. Usa 2 requisições.")
            .setView(container)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Importar", null)
            .create().also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val chave = campoChave.text.toString().trim()
                        if (chave.isBlank()) {
                            campoChave.error = "Informe sua chave"
                            return@setOnClickListener
                        }
                        dialog.dismiss()
                        status.text = "Conectando à GameData365 ($nomeJogo)..."
                        Thread {
                            try {
                                val api = GameData365Client(chave)
                                val gameId = api.findGameId(nomeJogo)
                                val historicoApi = api.fetchAirJetHistory(gameId, limit = 50)
                                runOnUiThread {
                                    jogoAtivo = nomeJogo
                                    carregarHistoricoJogo(nomeJogo)
                                    carregarReacoes()
                                    val preferencias = getSharedPreferences("aviator", MODE_PRIVATE)
                                    val chaveIds = "${nomeJogo.lowercase(Locale.ROOT)}_round_ids"
                                    val idsSalvos = preferencias.getStringSet(chaveIds, emptySet())
                                        ?.toMutableSet() ?: mutableSetOf()
                                    var adicionados = 0
                                    historicoApi.rounds.asReversed().forEach { rodada ->
                                        if (idsSalvos.add(rodada.roundId)) {
                                            resultados.add(0, rodada.multiplier)
                                            horarios.add(0, horarioDaApi(rodada.timestamp))
                                            marcasTempo.add(0, instanteDaApi(rodada.timestamp))
                                            adicionados++
                                        }
                                    }
                                    while (resultados.size > 2000) {
                                        resultados.removeAt(resultados.lastIndex)
                                        if (horarios.isNotEmpty()) horarios.removeAt(horarios.lastIndex)
                                        if (marcasTempo.isNotEmpty()) marcasTempo.removeAt(marcasTempo.lastIndex)
                                    }
                                    preferencias.edit().putStringSet(chaveIds, idsSalvos).apply()
                                    reconstruirReacoesDoHistorico()
                                    salvar()
                                    atualizarHistorico()
                                    atualizarContadorDezX()
                                    atualizarGrade()
                                    avaliarEstrategia()
                                    atualizarBibliotecaPadroes()
                                    atualizarFrequencia()
                                    atualizarReacoes()
                                    atualizarPadraoCores30()
                                    status.text = "$nomeJogo: $adicionados rodadas importadas."
                                    Toast.makeText(this@MainActivity, "$adicionados resultados importados do $nomeJogo.", Toast.LENGTH_LONG).show()
                                }
                            } catch (erro: Exception) {
                                runOnUiThread {
                                    status.text = "Falha ao importar $nomeJogo."
                                    AlertDialog.Builder(this@MainActivity)
                                        .setTitle("Não foi possível importar $nomeJogo")
                                        .setMessage(erro.message ?: "Erro de conexão com a GameData365.")
                                        .setPositiveButton("OK", null).show()
                                }
                            }
                        }.start()
                    }
                }
                dialog.show()
            }
    }

    private fun carregarHistoricoJogo(nomeJogo: String, migrarLegado: Boolean = false) {
        resultados.clear()
        horarios.clear()
        marcasTempo.clear()
        val prefs = getSharedPreferences("aviator", MODE_PRIVATE)
        val prefixo = nomeJogo.lowercase(Locale.ROOT)
        val legado = migrarLegado && nomeJogo == "AirJet"
        val valores = prefs.getString("${prefixo}_resultados", null)
            ?: if (legado) prefs.getString("resultados", "") else ""
        val horas = prefs.getString("${prefixo}_horarios", null)
            ?: if (legado) prefs.getString("horarios_resultados", "") else ""
        val tempos = prefs.getString("${prefixo}_tempos", null)
            ?: if (legado) prefs.getString("tempos_resultados", "") else ""
        valores.orEmpty().takeIf { it.isNotBlank() }?.split(",")?.forEach { it.toDoubleOrNull()?.let(resultados::add) }
        horas.orEmpty().takeIf { it.isNotBlank() }?.split("|")?.let(horarios::addAll)
        tempos.orEmpty().takeIf { it.isNotBlank() }?.split(",")?.forEach { it.toLongOrNull()?.let(marcasTempo::add) }
        while (horarios.size < resultados.size) horarios.add("--:--:--")
        while (marcasTempo.size < resultados.size) marcasTempo.add(0L)
    }

    private fun horarioDaApi(timestamp: String?): String {
        if (timestamp.isNullOrBlank()) return "--:--:--"
        return timestamp.substringAfter("T", timestamp.substringAfter(" ")).take(8)
    }

    private fun instanteDaApi(timestamp: String?): Long {
        if (timestamp.isNullOrBlank()) return 0L
        return try {
            val formato = if (timestamp.contains("T")) {
                SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssX", Locale.US)
            } else {
                SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
            }
            formato.timeZone = java.util.TimeZone.getTimeZone("UTC")
            formato.parse(timestamp)?.time ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    private fun solicitarCaptura() {
        val manager = getSystemService(
            Context.MEDIA_PROJECTION_SERVICE
        ) as MediaProjectionManager

        startActivityForResult(
            manager.createScreenCaptureIntent(), 701
        )
    }

    @Deprecated("Compatibilidade com autorização de captura")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == 701) {
            if (resultCode == RESULT_OK && data != null) {
                val servico = Intent(this, ScreenCaptureService::class.java)
                servico.action = ScreenCaptureService.ACTION_START
                servico.putExtra(ScreenCaptureService.EXTRA_CODE, resultCode)
                servico.putExtra(ScreenCaptureService.EXTRA_DATA, data)

                if (Build.VERSION.SDK_INT >= 26) {
                    startForegroundService(servico)
                } else {
                    startService(servico)
                }

                status.text = "Captura autorizada. Procurando multiplicadores..."
            } else {
                status.text = "Permissão não concedida."
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val filtro = IntentFilter(ScreenCaptureService.ACTION_TEXT).apply {
            addAction("br.com.aviatorvip.ACTION_APPDABI_ROUND")
            addAction("br.com.aviatorvip.ACTION_GRAPH_ROUND")
        }

        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receptor, filtro, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(receptor, filtro)
        }
        carregarHistoricoGrafico(graficoSelecionado)
    }
    override fun onStop() {
        try {
            unregisterReceiver(receptor)
        } catch (_: Exception) {
        }
        super.onStop()
    }

    override fun onDestroy() {
        atualizadorMinutos.removeCallbacks(atualizarMinutosRunnable)
        super.onDestroy()
    }
    
  
    private fun atualizarBotoesGraficos() {
        botoesGraficos.forEachIndexed { index, botao ->
            val ativo = index + 1 == graficoSelecionado
            estilizarBotao(botao, if (ativo) Color.rgb(15, 105, 125) else Color.rgb(28, 34, 48), if (ativo) Color.rgb(90, 225, 245) else Color.LTGRAY)
        }
    }

    private fun selecionarGrafico(indice: Int) {
        if (indice !in 1..5) return
        graficoSelecionado = indice
        atualizarBotoesGraficos()
        carregarHistoricoGrafico(indice)
        status.text = "Gráfico " + indice + " • " + nomesGraficos[indice - 1] + " selecionado"
    }

    private fun carregarHistoricoGrafico(indice: Int) {
        if (indice !in 1..5) return
        val raw = getSharedPreferences("multi_graph_capture", MODE_PRIVATE).getString("graph_" + indice + "_rounds", "").orEmpty()
        val linhas = raw.split("|").mapNotNull { item ->
            val p = item.split("@", limit = 2)
            val v = p.getOrNull(0)?.replace(",", ".")?.toDoubleOrNull() ?: return@mapNotNull null
            val h = p.getOrNull(1).orEmpty()
            if (!v.isFinite() || v < 1.0 || !h.matches(Regex("""\d{2}:\d{2}:\d{2}"""))) return@mapNotNull null
            v to h
        }
        resultados.clear(); horarios.clear(); marcasTempo.clear()
        val agora = System.currentTimeMillis()
        linhas.forEach { (v, h) ->
            val p = h.split(":").mapNotNull { it.toIntOrNull() }
            if (p.size != 3) return@forEach
            val t = java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, p[0]); set(java.util.Calendar.MINUTE, p[1]); set(java.util.Calendar.SECOND, p[2]); set(java.util.Calendar.MILLISECOND, 0) }.timeInMillis
            var ajustado = t
            if (ajustado > agora + 43200000L) ajustado -= 86400000L
            if (ajustado < agora - 43200000L) ajustado += 86400000L
            resultados.add(v); horarios.add(h); marcasTempo.add(ajustado)
        }
        jogoAtivo = nomesGraficos[indice - 1]
        inicioGraficoTempoReal = marcasTempo.minOrNull() ?: agora
        inicioAnaliseSessao = inicioGraficoTempoReal
        atualizarHistorico(); atualizarContadorDezX(); atualizarGrade(); avaliarEstrategia()
        atualizarBibliotecaPadroes(); atualizarRadarQuebras(); atualizarFrequencia(); atualizarReacoes()
        atualizarPadraoCores30(); atualizarRobo(); atualizarRobo4(); atualizarPainelQualidade()
    }

private fun registrarResultadoAppDabi(valor: Double, horario: String) {
    if (!valor.isFinite() || valor < 1.0 || valor >= 50000.0) return
    if (!horario.matches(Regex("""\d{2}:\d{2}:\d{2}"""))) return

    val partes = horario.split(":").mapNotNull { it.toIntOrNull() }
    if (partes.size != 3 || partes[0] !in 0..23 || partes[1] !in 0..59 || partes[2] !in 0..59) return

    val agora = System.currentTimeMillis()
    val cal = java.util.Calendar.getInstance().apply {
        isLenient = false
        timeInMillis = agora
        set(java.util.Calendar.HOUR_OF_DAY, partes[0])
        set(java.util.Calendar.MINUTE, partes[1])
        set(java.util.Calendar.SECOND, partes[2])
        set(java.util.Calendar.MILLISECOND, 0)
    }
    val instante = try {
        cal.timeInMillis
    } catch (_: IllegalArgumentException) {
        return
    }
    var instanteAjustado = instante
    if (instanteAjustado > agora + 12L * 60L * 60L * 1000L) instanteAjustado -= 24L * 60L * 60L * 1000L
    if (instanteAjustado < agora - 12L * 60L * 60L * 1000L) instanteAjustado += 24L * 60L * 60L * 1000L

    val prefs = getSharedPreferences("aviator", MODE_PRIVATE)
    val data = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date(instanteAjustado))
    val chaveRodada = "$data|$horario|${String.format(Locale.US, "%.2f", valor)}"
    val chaves = prefs.getStringSet("appdabi_round_keys", emptySet()).orEmpty().toMutableSet()
    if (chaveRodada in chaves) return

    resultados.add(0, valor)
    horarios.add(0, horario)
    marcasTempo.add(0, instanteAjustado)
    registrarReacao(valor)
    salvar()

    // Mantém o conjunto limitado para não crescer indefinidamente.
    chaves.add(chaveRodada)
    while (chaves.size > 3000) {
        val primeira = chaves.firstOrNull() ?: break
        chaves.remove(primeira)
    }
    prefs.edit().putStringSet("appdabi_round_keys", chaves).apply()

    atualizarHistorico()
    atualizarContadorDezX()
    atualizarGrade()
    avaliarEstrategia()
    atualizarBibliotecaPadroes()
    atualizarRadarQuebras()
    atualizarFrequencia()
    atualizarReacoes()
    atualizarPadraoCores30()
    atualizarRobo()
    atualizarRobo4()
    atualizarPainelQualidade()
    status.text = "AppDabi: resultado recebido $valor x • $horario"
}

    private fun processarOCR(texto: String) {

    if (texto.startsWith("PLATFORM:JETX:") || texto.startsWith("PLATFORM:AVIATOR:") || texto.startsWith("PLATFORM:SPACEMAN:")) {
        val novoJogo = when {
            texto.startsWith("PLATFORM:SPACEMAN:") -> "SpaceMan"
            texto.startsWith("PLATFORM:JETX:") -> "JetX"
            else -> "Aviator"
        }
        if (jogoAtivo != novoJogo) {
            jogoAtivo = novoJogo
            candidatoOCR = null
            leiturasDoCandidato = 0
            rodadaRegistrada = false
            carregarHistoricoJogo(novoJogo)
            carregarReacoes()
            if (reacoes.isEmpty()) reconstruirReacoesDoHistorico()
            atualizarHistorico()
            atualizarContadorDezX()
            atualizarGrade()
            avaliarEstrategia()
            atualizarBibliotecaPadroes()
            atualizarRadarQuebras()
            atualizarFrequencia()
            atualizarReacoes()
            atualizarPadraoCores30()
        }
        status.text = "$novoJogo reconhecido • ${texto.substringAfterLast(":")}"
        return
    }

    if (texto == "NO_ROUND_END") {
        candidatoOCR = null
        leiturasDoCandidato = 0
        rodadaRegistrada = false
        status.text = "Aguardando o fim da rodada..."
        return
    }

    if (texto == "ROUND_WAIT") {
        status.text = "Lendo multiplicador..."
        return
    }

    if (!texto.startsWith("ROUND_RESULT:")) return

    val valor = texto.substringAfter("ROUND_RESULT:")
        .replace(",", ".")
        .toDoubleOrNull() ?: return

    if (valor < 1.0 || valor > 100000.0) return
    if (rodadaRegistrada) return

    if (candidatoOCR == valor) {
        leiturasDoCandidato++
    } else {
        candidatoOCR = valor
        leiturasDoCandidato = 1
    }

    status.text = "Confirmando resultado: $valor x"

    if (leiturasDoCandidato >= 2) {
        registrarReacao(valor)
        resultados.add(0, valor)
        horarios.add(0, horarioAtual())
        marcasTempo.add(0, System.currentTimeMillis())
        salvar()
        atualizarRadarQuebras()
        atualizarHistorico()
        atualizarContadorDezX()
        atualizarGrade()
        avaliarEstrategia()
        atualizarBibliotecaPadroes()
        atualizarRadarQuebras()
        atualizarFrequencia()
        atualizarReacoes()
        atualizarPadraoCores30()
        atualizarRobo()
        atualizarRobo4()
        atualizarPainelQualidade()

        rodadaRegistrada = true
        status.text = "Resultado registrado: $valor x"
    }
}

    private fun salvar() {
        val prefixo = jogoAtivo.lowercase(Locale.ROOT)
        getSharedPreferences("aviator", MODE_PRIVATE).edit()
            .putString("${prefixo}_resultados", resultados.joinToString(","))
            .putString("${prefixo}_horarios", horarios.joinToString("|"))
            .putString("${prefixo}_tempos", marcasTempo.joinToString(","))
            .apply()
    }

    private fun atualizarRobo4() {
        if (!::painelRobo4.isInitialized) return
        val relatorio = Robo4Soma.analisar(resultados, marcasTempo, horarios)
        painelRobo4.text = Robo4Soma.formatar(relatorio)
        painelRobo4.setTextColor(Color.rgb(245, 175, 210))
        val prefs = getSharedPreferences("aviator", MODE_PRIVATE)
        val chave = "robo4_ciclos_${jogoAtivo.lowercase(Locale.ROOT)}"
        val json = JSONArray(prefs.getString(chave, "[]").orEmpty())
        val existentes = mutableSetOf<String>()
        for (i in 0 until json.length()) {
            val item = json.optJSONObject(i) ?: continue
            existentes.add(item.optString("id"))
        }
        var alterou = false
        relatorio.ciclos.forEach { ciclo ->
            val inicial = String.format(Locale.US, "%.2f", ciclo.rosaInicial)
            val final = String.format(Locale.US, "%.2f", ciclo.rosaFinal)
            val id = "${ciclo.inicio}|${ciclo.fim}|$inicial|$final"
            if (id !in existentes) {
                json.put(JSONObject().apply {
                    put("id", id)
                    put("rosa_inicial", ciclo.rosaInicial)
                    put("rosa_final", ciclo.rosaFinal)
                    put("rodadas", ciclo.rodadasIntermediarias)
                    put("soma_a", ciclo.somaA)
                    put("soma_b", ciclo.somaB)
                    put("intervalo_real_min", ciclo.intervaloMinutos)
                    put("erro_a_min", ciclo.erroA)
                    put("erro_b_min", ciclo.erroB)
                    put("inicio", ciclo.inicio)
                    put("fim", ciclo.fim)
                })
                existentes.add(id)
                alterou = true
            }
        }
        if (alterou) {
            while (json.length() > 2000) json.remove(0)
            prefs.edit().putString(chave, json.toString()).apply()
        }
    }
    private fun atualizarPainelQualidade() {
        if (!::painelQualidade.isInitialized) return
        val agora = System.currentTimeMillis()
        val serie = resultados.asReversed()
        val tempos = marcasTempo.asReversed()
        val inicioAmostra = agora - 40L * 60_000L
        val fimAmostra = agora - 20L * 60_000L
        val inicioBase = agora - 60L * 60_000L
        val amostra = serie.indices.filter { i ->
            val t = tempos.getOrNull(i) ?: 0L
            t in inicioAmostra until fimAmostra
        }.map { serie[it] }
        val base = serie.indices.filter { i ->
            val t = tempos.getOrNull(i) ?: 0L
            t in inicioBase until inicioAmostra
        }.map { serie[it] }
        fun pct(lista: List<Double>, teste: (Double) -> Boolean): Int =
            if (lista.isEmpty()) 0 else (100.0 * lista.count(teste) / lista.size).toInt()
        val abaixo = pct(amostra) { it < 2.0 }
        val acima = pct(amostra) { it >= 2.0 }
        val rosa = pct(amostra) { it >= 10.0 }
        val abaixoBase = pct(base) { it < 2.0 }
        val acimaBase = pct(base) { it >= 2.0 }
        val status = when {
            amostra.size < 10 || base.size < 10 -> "AGUARDANDO"
            acima >= acimaBase + 5 && abaixo <= abaixoBase -> "FAVORÁVEL"
            acima <= acimaBase - 5 && abaixo >= abaixoBase -> "DESFAVORÁVEL"
            else -> "MISTO"
        }
        val cor = when (status) {
            "FAVORÁVEL" -> Color.rgb(80, 220, 140)
            "DESFAVORÁVEL" -> Color.rgb(255, 130, 120)
            else -> Color.rgb(255, 205, 100)
        }
        val texto = "QUALIDADE 20–40 MIN  •  $status\\n<2x $abaixo%  |  2x+ $acima%  |  10x+ $rosa%  •  n=${amostra.size}"
        val destaque = SpannableString(texto)
        val pos = texto.indexOf(status)
        if (pos >= 0) destaque.setSpan(ForegroundColorSpan(cor), pos, pos + status.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        painelQualidade.text = destaque
    }

    private fun contarRosasDesdeUltimo40x(): Int {
        // Conta os resultados rosas nas últimas 300 rodadas.
        // Resultados azuis, roxos e 40x+ no meio não zeram a contagem.
        return resultados.take(300).count { it >= 10.0 && it < 40.0 }
    }
private fun avaliarEstrategia() {
        atualizarPainelEstrategia()
        atualizarPainelVisual()
    }
private fun atualizarPainelVisual() {
        atualizarBibliotecaPadroes()
    }

    private fun categoriaTexto(v: Double): String = when {
        v < 2.0 -> "AZUL (<2x)"
        v < 5.0 -> "ROXO (2–4,99x)"
        v < 10.0 -> "ROXO (5–9,99x)"
        v < 20.0 -> "ROSA (10–19,99x)"
        v < 50.0 -> "ROSA (20–49,99x)"
        else -> "ROSA (50x+)"
    }

    // resultados[0] é o mais recente. Para cada ocorrência histórica,
    // comparamos duas rodadas anteriores e avaliamos a rodada seguinte.
    private fun contarOcorrenciasDuasRodadas(): Int {
        if (resultados.size < 3) return 0
        val atualAntiga = categoria(resultados[1])
        val atualRecente = categoria(resultados[0])
        var total = 0
        for (alvo in 1 until resultados.size - 1) {
            if (categoria(resultados[alvo + 1]) == atualRecente &&
                categoria(resultados[alvo + 2]) == atualAntiga) {
                total++
            }
        }
        return total
    }

    private fun contarAcertosDuasRodadas(): Int {
        if (resultados.size < 3) return 0
        val atualAntiga = categoria(resultados[1])
        val atualRecente = categoria(resultados[0])
        var acertos = 0
        for (alvo in 1 until resultados.size - 1) {
            if (categoria(resultados[alvo + 1]) == atualRecente &&
                categoria(resultados[alvo + 2]) == atualAntiga &&
                resultados[alvo] >= 2.0) {
                acertos++
            }
        }
        return acertos
    }

    private fun categoria(v: Double): Int = when {
        v < 2.0 -> 0
        v < 5.0 -> 1
        v < 10.0 -> 2
        v < 20.0 -> 3
        v < 50.0 -> 4
        else -> 5
    }

    private fun atualizarTextoZoomHistorico() {
        if (!::textoZoomHistorico.isInitialized) return
        textoZoomHistorico.text = when {
            colunasHistorico <= 4 -> "GRANDE"
            colunasHistorico <= 6 -> "MÉDIO"
            else -> "PEQUENO"
        } + " · ${colunasHistorico} col."
    }

    private fun atualizarGrade() {
        if (!::gradeResultados.isInitialized) return
        gradeResultados.removeAllViews()

        // O gráfico mostra apenas as rodadas registradas desde o último RESET.
        // O histórico completo permanece salvo separadamente, sem ser apagado.
        val densidade = resources.displayMetrics.density
        val indicesGrafico = resultados.indices.filter { indice ->
            (marcasTempo.getOrNull(indice) ?: 0L) >= inicioGraficoTempoReal
        }
        val quantidade = if (historicoExpandido) indicesGrafico.size.coerceAtLeast(9) else 9
        val colunas = 9
        gradeResultados.columnCount = colunas
        gradeResultados.rowCount = (quantidade + colunas - 1) / colunas

        for (posicao in 0 until quantidade) {
            val indiceResultado = indicesGrafico.getOrNull(posicao)
            val valor = indiceResultado?.let { resultados.getOrNull(it) }
            val cor = when {
                valor == null -> Color.rgb(35, 39, 50)
                valor < 2.0 -> Color.rgb(30, 105, 155)
                valor < 10.0 -> Color.rgb(78, 54, 135)
                valor < 40.0 -> Color.rgb(135, 43, 96)
                else -> Color.rgb(105, 32, 70)
            }
            val celula = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding((3 * densidade).toInt(), (4 * densidade).toInt(),
                    (3 * densidade).toInt(), (4 * densidade).toInt())
                background = GradientDrawable().apply {
                    setColor(cor)
                    setStroke((1 * densidade).toInt(), Color.rgb(65, 72, 92))
                    cornerRadius = 7 * densidade
                }
                if (valor != null) {
                    addView(TextView(this@MainActivity).apply {
                        text = "%.2fx".format(Locale.US, valor)
                        gravity = Gravity.CENTER
                        textSize = when (colunas) { in 3..4 -> 17f; in 5..6 -> 14f; else -> 11f }
                        setTypeface(null, android.graphics.Typeface.BOLD)
                        setTextColor(Color.WHITE)
                        maxLines = 1
                        setSingleLine(true)
                    })
                    val horario = indiceResultado?.let { horarios.getOrNull(it) }.orEmpty()
                    if (horario.isNotBlank() && horario != "--:--:--") {
                        addView(TextView(this@MainActivity).apply {
                            text = horario
                            gravity = Gravity.CENTER
                            textSize = when (colunas) { in 3..4 -> 11f; in 5..6 -> 9f; else -> 8f }
                            setTextColor(Color.rgb(225, 230, 240))
                            maxLines = 1
                            setSingleLine(true)
                        })
                    }
                } else {
                    addView(TextView(this@MainActivity).apply {
                        text = "—"
                        gravity = Gravity.CENTER
                        textSize = 12f
                        setTextColor(Color.DKGRAY)
                    })
                }
            }
            val linha = posicao / colunas
            val coluna = posicao % colunas
            val lp = GridLayout.LayoutParams(
                GridLayout.spec(linha, 1),
                GridLayout.spec(coluna, 1f)
            ).apply {
                width = 0
                height = when (colunas) { in 3..4 -> (54 * densidade).toInt(); in 5..6 -> (46 * densidade).toInt(); else -> (39 * densidade).toInt() }
                setMargins((2 * densidade).toInt(), (2 * densidade).toInt(),
                    (2 * densidade).toInt(), (2 * densidade).toInt())
            }
            gradeResultados.addView(celula, lp)
        }

        botaoHistorico.text = if (historicoExpandido) {
            "⌃ RECOLHER GRÁFICO"
        } else {
            "VER MAIS GRÁFICO (${indicesGrafico.size.coerceAtMost(2000)})"
        }
        botaoHistorico.visibility = if (indicesGrafico.size > 9) View.VISIBLE else View.GONE
    }

    private fun iniciarNovaSessaoAnalise() {
        inicioAnaliseSessao = System.currentTimeMillis()
        val editor = getSharedPreferences("aviator", MODE_PRIVATE).edit()
        for (id in listOf("10", "25")) {
            editor.putBoolean("radar${id}x_ativo", false)
                .putInt("radar${id}x_restantes", 0)
                .putInt("radar${id}x_acertos", 0)
                .putString("radar${id}x_resultado", "AGUARDANDO")
                .putInt("radar${id}x_ultimo_gatilho", -1)
        }
        for (i in 0 until 6) {
            editor.putBoolean("vip_${i}_ativo", false)
                .putInt("vip_${i}_restantes", 0)
                .putString("vip_${i}_resultado", "AGUARDANDO")
                .putInt("vip_${i}_ultimo_gatilho", -1)
        }
        editor.apply()
    }

    private fun atualizarContadorDezX() {
        if (!::contadorDezX.isInitialized) return
        // resultados[0] é a rodada mais recente. O índice do último 10x
        // equivale à quantidade de rodadas/casas desde aquele multiplicador.
        val indice = resultados.indices.firstOrNull { i ->
            resultados[i] >= 10.0 && (marcasTempo.getOrNull(i) ?: 0L) >= inicioAnaliseSessao
        } ?: -1
        if (indice < 0) {
            contadorDezX.text = "Último 10x: (--) "
            return
        }
        val instante = marcasTempo.getOrNull(indice) ?: 0L
        val casasDesdeDezX = indice
        val tempo = if (instante > 0L) {
            val minutos = ((System.currentTimeMillis() - instante).coerceAtLeast(0L) / 60000L)
            String.format(Locale.getDefault(), "%02d min", minutos)
        } else ""
        val textoContador = "Último 10x: ($casasDesdeDezX) $tempo"
        val inicioContagem = textoContador.indexOf('(')
        val fimContagem = textoContador.indexOf(')', inicioContagem)
        val textoColorido = android.text.SpannableString(textoContador)
        if (inicioContagem >= 0 && fimContagem > inicioContagem) {
            textoColorido.setSpan(
                android.text.style.ForegroundColorSpan(Color.WHITE),
                inicioContagem,
                fimContagem + 1,
                android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        contadorDezX.text = textoColorido
    }


    private fun chaveReacoes(): String =
        "reacoes_3x_" + jogoAtivo.lowercase(Locale.ROOT)

    private fun carregarReacoes() {
        reacoes.clear()
        val prefs = getSharedPreferences("aviator", MODE_PRIVATE)
        val bruto = prefs.getString(chaveReacoes(), null)
            ?: if (jogoAtivo == "Aviator") prefs.getString("reacoes_3x", "[]") else "[]"
            ?: "[]"
        try {
            val array = JSONArray(bruto)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val antesJson = obj.getJSONArray("antes")
                val depoisJson = obj.getJSONArray("depois")
                val antes = (0 until antesJson.length()).map { antesJson.getDouble(it) }
                val depois = (0 until depoisJson.length()).map { depoisJson.getDouble(it) }.toMutableList()
                reacoes.add(Reacao(obj.getDouble("alvo"), antes, depois))
            }
        } catch (_: Exception) {
            reacoes.clear()
        }
    }

    private fun salvarReacoes() {
        val array = JSONArray()
        reacoes.forEach { reacao ->
            val obj = JSONObject()
            obj.put("alvo", reacao.alvo)
            obj.put("antes", JSONArray(reacao.antes))
            obj.put("depois", JSONArray(reacao.depois))
            array.put(obj)
        }
        getSharedPreferences("aviator", MODE_PRIVATE).edit()
            .putString(chaveReacoes(), array.toString())
            .apply()
    }

    private fun reconstruirReacoesDoHistorico() {
        reacoes.clear()
        val cronologico = resultados.asReversed()
        cronologico.forEachIndexed { indice, valor ->
            if (valor >= 3.0) {
                val inicioAntes = (indice - 5).coerceAtLeast(0)
                val antes = (inicioAntes until indice).map { cronologico[it] }.asReversed()
                val fimDepois = (indice + 5).coerceAtMost(cronologico.lastIndex)
                val depois = if (indice < fimDepois) {
                    ((indice + 1)..fimDepois).map { cronologico[it] }.toMutableList()
                } else mutableListOf()
                reacoes.add(Reacao(valor, antes, depois))
            }
        }
        while (reacoes.size > 100) reacoes.removeAt(0)
        salvarReacoes()
    }

    private fun registrarReacao(valor: Double) {
        reacoes.forEach { if (it.depois.size < 5) it.depois.add(valor) }
        if (valor >= 3.0) {
            reacoes.add(Reacao(valor, resultados.take(5), mutableListOf()))
            if (reacoes.size > 100) reacoes.removeAt(0)
        }
        salvarReacoes()
    }

    private fun assinatura(janela: List<Double>): IntArray = intArrayOf(
        janela.count { it < 2.0 },
        janela.count { it >= 2.0 && it < 3.0 },
        janela.count { it >= 3.0 }
    )

    private fun atualizarReacoes() {
        if (!::painelReacoes.isInitialized) return
        val historicoCronologico = resultados.asReversed()
        if (historicoCronologico.size < 6) {
            painelReacoes.text = "RADAR 3x+ • aguardando pelo menos 6 rodadas."
            return
        }
        val atual = historicoCronologico.takeLast(5)
        val assinaturaAtual = assinatura(atual)
        var semelhantes = 0
        var acertos = 0
        val tolerancia = 2
        for (i in 0 until historicoCronologico.size - 5) {
            val janela = historicoCronologico.subList(i, i + 5)
            val assinaturaHistorica = assinatura(janela)
            val distancia = assinaturaAtual.indices.sumOf { k ->
                kotlin.math.abs(assinaturaAtual[k] - assinaturaHistorica[k])
            }
            if (distancia <= tolerancia) {
                semelhantes++
                if (historicoCronologico[i + 5] >= 3.0) acertos++
            }
        }
        val percentual = if (semelhantes == 0) 0 else acertos * 100 / semelhantes
        val linhas = mutableListOf<String>()
        linhas += "RADAR ANTECIPADO • ALVO 3x+"
        linhas += "ÚLTIMAS 5 CASAS: " + atual.joinToString("  ") {
            String.format(Locale.US, "%.2f", it) + "x"
        }
        linhas += "PERFIL: <2x ${assinaturaAtual[0]}  |  2–2,99x ${assinaturaAtual[1]}  |  3x+ ${assinaturaAtual[2]}"
        linhas += "--------------------------------------"
        linhas += if (semelhantes == 0) {
            "Ainda não encontrei janelas históricas parecidas."
        } else {
            "REAÇÕES SEMELHANTES: $semelhantes • SEGUIDAS DE 3x+: $acertos ($percentual%)"
        }
        linhas += when {
            semelhantes < 10 -> "AMOSTRA INSUFICIENTE • aguardando mais casos"
            percentual >= 60 -> "FREQUÊNCIA HISTÓRICA MAIS ALTA nesta amostra"
            percentual >= 40 -> "FREQUÊNCIA HISTÓRICA INTERMEDIÁRIA"
            else -> "FREQUÊNCIA HISTÓRICA MAIS BAIXA nesta amostra"
        }
        linhas += "--------------------------------------"
        linhas += "REGISTROS DE 3x+: ${reacoes.size}"
        reacoes.takeLast(3).asReversed().forEach { r ->
            linhas += "${String.format(Locale.US, "%.2f", r.alvo)}x | antes: " +
                r.antes.asReversed().joinToString(" ") { String.format(Locale.US, "%.2f", it) + "x" } +
                " | depois: ${r.depois.size}/5"
        }
        linhas += "Comparação por quantidade em cada faixa; histórico não prevê a próxima rodada."
        painelReacoes.text = textoComDestaque(linhas.joinToString("\n"), listOf("REAÇÕES SEMELHANTES:", "AMOSTRA INSUFICIENTE", "FREQUÊNCIA HISTÓRICA"))
    }

    /** Compara as últimas 30 cores com janelas históricas anteriores e estima as cinco seguintes. */
    private fun atualizarPadraoCores30() {
        if (!::painelPadraoCores.isInitialized) return
        // Janela móvel: somente as 30 rodadas mais recentes, em ordem cronológica.
        val janela = resultados.asReversed().takeLast(30)
        val azul = 0
        val roxo = 1
        val rosa = 2
        fun cor(v: Double): Int = when {
            v < 2.0 -> azul
            v < 10.0 -> roxo
            else -> rosa
        }
        fun simbolo(c: Int): String = when (c) {
            azul -> "🔵"
            roxo -> "🟣"
            else -> "🩷"
        }
        val padroes = listOf(
            Triple(1, 1, "1 pra 1"),
            Triple(2, 2, "2 pra 2"),
            Triple(3, 3, "3 pra 3"),
            Triple(3, 1, "3 pra 1"),
            Triple(2, 1, "2 pra 1")
        )
        val ocorrencias = mutableMapOf<String, Int>()
        padroes.forEach { ocorrencias[it.third] = 0 }
        val blocos = mutableListOf<Pair<Int, Int>>()
        var corAtual = -1
        var tamanhoBloco = 0
        fun fecharBloco() {
            if (tamanhoBloco > 0) blocos.add(corAtual to tamanhoBloco)
            corAtual = -1
            tamanhoBloco = 0
        }
        janela.forEach { valor ->
            val c = cor(valor)
            if (c == rosa) {
                fecharBloco()
                blocos.add(rosa to 0) // Separador: rosa quebra a sequência sem apagar contagens anteriores da janela.
            } else if (c == corAtual) {
                tamanhoBloco++
            } else {
                fecharBloco()
                corAtual = c
                tamanhoBloco = 1
            }
        }
        fecharBloco()
        for (i in 0 until blocos.size - 1) {
            val primeiro = blocos[i]
            val segundo = blocos[i + 1]
            if (primeiro.first == azul && segundo.first == roxo) {
                padroes.firstOrNull { it.first == primeiro.second && it.second == segundo.second }
                    ?.let { ocorrencias[it.third] = (ocorrencias[it.third] ?: 0) + 1 }
            }
        }
        val ultimaCor = janela.lastOrNull()?.let { cor(it) }
        var azuisAtuais = 0
        var roxosAtuais = 0
        if (ultimaCor == azul) {
            for (v in janela.asReversed()) {
                if (cor(v) != azul) break
                azuisAtuais++
            }
        } else if (ultimaCor == roxo) {
            for (v in janela.asReversed()) {
                if (cor(v) != roxo) break
                roxosAtuais++
            }
            var indice = janela.size - roxosAtuais - 1
            while (indice >= 0 && cor(janela[indice]) == azul) {
                azuisAtuais++
                indice--
            }
        }
        val linhas = mutableListOf<String>()
        linhas += "PADRÕES AZUL → ROXO • JANELA MÓVEL 30 CASAS"
        linhas += "ÚLTIMAS: " + janela.joinToString(" ") { simbolo(cor(it)) }
        when {
            ultimaCor == rosa -> {
                linhas += "ROSA DETECTADA • CONTAGEM REINICIADA"
                linhas += "Aguardando novas casas azuis."
            }
            ultimaCor == azul -> {
                val candidatos = padroes.filter { azuisAtuais <= it.first }
                if (candidatos.isEmpty()) {
                    linhas += "SEM GATILHO • sequência azul passou dos tamanhos analisados."
                } else {
                    linhas += "POSSÍVEL PADRÃO EM FORMAÇÃO"
                    linhas += "Azuis seguidos: " + azuisAtuais + " • aguardando roxos."
                    linhas += "Candidatos: " + candidatos.joinToString(" | ") { it.third }
                }
            }
            ultimaCor == roxo -> {
                val candidatos = padroes.filter { azuisAtuais == it.first && roxosAtuais <= it.second }
                val confirmados = candidatos.filter { roxosAtuais == it.second }
                if (confirmados.isNotEmpty()) {
                    linhas += "PADRÃO COMPLETO: " + confirmados.joinToString(" | ") { it.third }
                    linhas += "Sequência: " + "🔵".repeat(azuisAtuais) + " " + "🟣".repeat(roxosAtuais)
                } else if (candidatos.isNotEmpty()) {
                    linhas += "POSSÍVEL PADRÃO EM FORMAÇÃO"
                    linhas += "Sequência atual: " + "🔵".repeat(azuisAtuais) + " " + "🟣".repeat(roxosAtuais)
                    linhas += "Candidatos: " + candidatos.joinToString(" | ") { it.third }
                } else {
                    linhas += "SEM GATILHO • combinação atual não corresponde aos cinco padrões."
                    linhas += "Azuis: " + azuisAtuais + " • roxos: " + roxosAtuais
                }
            }
            else -> linhas += "Aguardando resultados."
        }
        linhas += "OCORRÊNCIAS COMPLETAS NAS 30 CASAS:"
        padroes.forEach { p -> linhas += p.third + ": " + (ocorrencias[p.third] ?: 0) + "x" }
        linhas += "Rosa (10x+) reinicia a formação. Azul <2x • Roxo 2–9,99x."
        painelPadraoCores.text = linhas.joinToString("\n")
        atualizarPainelFaixas30(janela)
        atualizarRobo()
    }

    // Destaca somente comportamentos repetidos: a faixa do resultado e a categoria
    // (<2x ou >=2x) da rodada imediatamente anterior. Valores exatos podem variar.
    private fun atualizarPainelFaixas30(janela: List<Double>) {
        if (!::painelFaixas.isInitialized) return
        painelFaixas.removeAllViews()
        painelFaixas.addView(TextView(this).apply {
            text = "ANÁLISE DE FAIXAS"
            textSize = 15f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(Color.rgb(222, 165, 255))
            setPadding(3, 2, 3, 2)
        })
        painelFaixas.addView(TextView(this).apply {
            text = "LEITURA DOS ÚLTIMOS 30 RESULTADOS"
            textSize = 9f
            setTextColor(Color.rgb(155, 169, 198))
            setPadding(3, 0, 3, 8)
        })
        data class Destaque(
            val faixa: Int,
            val metadeBaixa: Boolean,
            val anteriorAbaixo: Int,
            val anteriorAcima: Int,
            val media: Double?
        ) {
            val repeticoes: Int get() = maxOf(anteriorAbaixo, anteriorAcima)
            val comportamento: String get() = if (anteriorAcima > anteriorAbaixo) "ACIMA" else "ABAIXO"
        }
        val destaques = mutableListOf<Destaque>()
        if (janela.size >= 2) {
            val faixas = janela.indices.drop(1).map { janela[it].toInt() }.filter { it >= 2 }.distinct().sorted()
            for (faixa in faixas) {
                for (metadeBaixa in listOf(true, false)) {
                    var anteriorAbaixo = 0
                    var anteriorAcima = 0
                    for (i in 1 until janela.size) {
                        val valor = janela[i]
                        val pertence = if (metadeBaixa) {
                            valor >= faixa.toDouble() && valor < faixa + 0.50
                        } else {
                            valor >= faixa + 0.50 && valor < faixa + 1.0
                        }
                        if (pertence) {
                            if (janela[i - 1] < 2.0) anteriorAbaixo++ else anteriorAcima++
                        }
                    }
                    val comportamento = if (anteriorAcima > anteriorAbaixo) "ACIMA" else "ABAIXO"
                    val janelaMedia = resultados.asReversed().takeLast(35)
                    val valoresDaMesmaFaixa = janelaMedia.indices.drop(1).mapNotNull { i ->
                        val valor = janelaMedia[i]
                        val pertence = if (metadeBaixa) {
                            valor >= faixa.toDouble() && valor < faixa + 0.50
                        } else {
                            valor >= faixa + 0.50 && valor < faixa + 1.0
                        }
                        val anteriorCorreto = if (comportamento == "ABAIXO") janelaMedia[i - 1] < 2.0 else janelaMedia[i - 1] >= 2.0
                        if (pertence && anteriorCorreto) valor else null
                    }
                    val destaque = Destaque(
                        faixa, metadeBaixa, anteriorAbaixo, anteriorAcima,
                        if (valoresDaMesmaFaixa.isEmpty()) null else valoresDaMesmaFaixa.average()
                    )
                    if (destaque.repeticoes >= 2 && destaque.anteriorAbaixo != destaque.anteriorAcima) {
                        destaques.add(destaque)
                    }
                }
            }
        }
        val ordenados = destaques.sortedWith(compareByDescending<Destaque> { it.repeticoes }.thenBy { it.faixa }).take(4)
        if (ordenados.isEmpty()) {
            painelFaixas.addView(TextView(this).apply {
                text = "Aguardando comportamento repetido"
                textSize = 13f
                setTextColor(Color.LTGRAY)
                setPadding(7, 10, 7, 10)
                background = cartao(Color.rgb(28, 34, 52))
            })
        } else ordenados.forEach { d ->
            val seta = if (d.metadeBaixa) "↓" else "↑"
            val cor = if (d.comportamento == "ACIMA") Color.rgb(90, 235, 125) else Color.rgb(255, 211, 82)
            painelFaixas.addView(TextView(this).apply {
                val mediaTexto = d.media?.let { String.format(Locale.US, "MÉDIA %.2fx", it) } ?: "MÉDIA --"
                text = "${d.faixa}x ${seta}  —  ANTERIOR ${d.comportamento}  •  $mediaTexto"
                textSize = 12f
                setTypeface(null, android.graphics.Typeface.BOLD)
                setTextColor(cor)
                setPadding(5, 3, 5, 3)
            })
        }
        painelFaixas.addView(TextView(this).apply {
            text = "↓ = metade .00–.49  •  ↑ = metade .50–.99\nMédia individual calculada nas últimas 35 casas para cada faixa e comportamento."
            textSize = 9f
            setTextColor(Color.rgb(155, 169, 198))
            setPadding(4, 6, 4, 2)
        })
    }

    private data class SinalRobo(val nome: String, val casos: Int, val acertos: Int) {
        val taxa: Int get() = if (casos == 0) 0 else acertos * 100 / casos
        val ativo: Boolean get() = casos >= 2 && taxa >= 30
    }

    // Módulos independentes: cada padrão é comparado com ocorrências anteriores e o resultado seguinte.
    private fun atualizarRobo() {
        if (!::painelRobo.isInitialized) return
        val serie = resultados.asReversed()
        val tempos = marcasTempo.asReversed()
        if (serie.size < 12) {
            painelRobo.text = "ROBÔ 3x+ • aguardando histórico suficiente (${serie.size}/12)"
            painelRobo.setTextColor(Color.LTGRAY)
            return
        }
        val sinais = mutableListOf<SinalRobo>()

        // 1. Reações: assinatura de cores/faixas das últimas cinco casas.
        val atual5 = serie.takeLast(5)
        val assinaturaAtual = assinatura(atual5)
        var casos = 0
        var acertos = 0
        for (i in 0 until serie.size - 5) {
            val janela = serie.subList(i, i + 5)
            val assinaturaHist = assinatura(janela)
            val distancia = assinaturaAtual.indices.sumOf { k -> kotlin.math.abs(assinaturaAtual[k] - assinaturaHist[k]) }
            if (distancia <= 2) { casos++; if (serie[i + 5] >= 3.0) acertos++ }
        }
        sinais += SinalRobo("Reações semelhantes", casos, acertos)

        // 2. Padrão de cores desde a última rosa.
        val inicioRosa = serie.indexOfLast { it >= 10.0 }
        val atualCores = serie.drop(inicioRosa + 1).map { categoriaValidador(it) }.takeLast(5)
        casos = 0; acertos = 0
        if (atualCores.size >= 2) {
            for (i in 0 until serie.size - atualCores.size) {
                val padraoHist = (i until i + atualCores.size).map { categoriaValidador(serie[it]) }
                val temRosaNoMeio = (i until i + atualCores.size).any { serie[it] >= 10.0 }
                if (!temRosaNoMeio && padraoHist == atualCores) {
                    // Conta qualquer resultado seguinte; 3x+ é acerto, inclusive 10x+.
                    casos++; if (serie[i + atualCores.size] >= 3.0) acertos++
                }
            }
        }
        sinais += SinalRobo("Padrão de cores", casos, acertos)

        // 3. Posição atual após a última rosa comparada às posições históricas.
        val casaAtual = if (inicioRosa >= 0) serie.lastIndex - inicioRosa else -1
        casos = 0; acertos = 0
        if (casaAtual in 1..20) {
            for (i in 0 until serie.lastIndex) {
                if (serie[i] >= 10.0 && i + casaAtual < serie.size) {
                    val outraRosaAntes = (i + 1 until i + casaAtual).any { serie[it] >= 10.0 }
                    if (!outraRosaAntes) { casos++; if (serie[i + casaAtual] >= 3.0) acertos++ }
                }
            }
        }
        sinais += SinalRobo("Casas após 10x+", casos, acertos)

        // 4. Minutos decorridos desde a última rosa comparados aos intervalos entre rosas anteriores.
        val ultimoTempo = if (inicioRosa >= 0) tempos.getOrNull(inicioRosa) ?: 0L else 0L
        val minutoAtual = if (ultimoTempo > 0L) ((System.currentTimeMillis() - ultimoTempo) / 60000L).toInt() else -1
        casos = 0; acertos = 0
        if (minutoAtual in 1..60) {
            val rosas = serie.indices.filter { serie[it] >= 10.0 }
            for (j in 1 until rosas.size) {
                val idxAnterior = rosas[j - 1]; val idxRosa = rosas[j]
                val t0 = tempos.getOrNull(idxAnterior) ?: 0L; val t1 = tempos.getOrNull(idxRosa) ?: 0L
                if (t0 > 0L && t1 > t0 && ((t1 - t0) / 60000L).toInt() == minutoAtual && idxRosa + 1 < serie.size) {
                    casos++; if (serie[idxRosa + 1] >= 3.0) acertos++
                }
            }
        }
        sinais += SinalRobo("Intervalo entre 10x+", casos, acertos)

        // 5. Faixas: usa a faixa/metade mais repetida na janela recente e mede
        // no histórico quantas vezes o próximo resultado foi >=3x.
        val sinalFaixas = calcularSinalFaixas(serie)
        sinais += SinalRobo("Análise de faixas", sinalFaixas.first, sinalFaixas.second)

        // 6. Quebras: compara o número de quebras do ciclo atual com ciclos
        // históricos encerrados por 10x+ e avalia o resultado após cada rosa.
        val sinalQuebras = calcularSinalQuebras(serie)
        sinais += SinalRobo("Radar de quebras", sinalQuebras.first, sinalQuebras.second)

        val ativos = sinais.filter { it.ativo }
        val sinalCores = sinais.first { it.nome == "Padrão de cores" }
        val sinalQuebrasAtual = sinais.first { it.nome == "Radar de quebras" }

        val oportunidade = ativos.size >= 3
        val linhas = mutableListOf<String>()
        if (!oportunidade) {
            linhas += "ROBÔ 3x+ • AGUARDANDO CONVERGÊNCIA"
            linhas += "Análises ativas: ${ativos.size}/6 • necessário: 3 de 6"
            ativos.forEach {
                val recuo = if (it.nome == "Padrão de cores" || it.nome == "Radar de quebras") "                    " else ""
                linhas += recuo + "• ${it.nome}: ${it.taxa}% (${it.acertos}/${it.casos})"
            }
        } else {
            linhas += "ROBÔ 3x+ • POSSÍVEL OPORTUNIDADE"
            linhas += "CONVERGÊNCIA: ${ativos.size} DE 6 ANÁLISES"
            ativos.forEach {
                val recuo = if (it.nome == "Padrão de cores" || it.nome == "Radar de quebras") "                    " else ""
                linhas += recuo + "• ${it.nome}: ${it.taxa}% (${it.acertos}/${it.casos})"
            }
            linhas += "Gatilho atingido: pelo menos 3 análises com 30% ou mais e mínimo de 2 casos."
        }
        linhas += "------------------------------"
        sinais.forEach { s -> linhas += "${s.nome}: ${s.taxa}% • ${s.acertos}/${s.casos}" + if (s.ativo) " • ATIVO" else "" }
        linhas += "Alvo: próxima rodada >=3x. Histórico não garante resultado."
        val textoRobo = android.text.SpannableString(linhas.joinToString("\n"))
        val flags = android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        // Nome de cada módulo em etiqueta colorida, compacta e fácil de localizar.
        val coresNomes = listOf(
            Color.rgb(20, 105, 125),
            Color.rgb(105, 65, 135),
            Color.rgb(135, 80, 35),
            Color.rgb(35, 105, 75),
            Color.rgb(160, 105, 35),
            Color.rgb(125, 75, 145)
        )
        val separador = textoRobo.indexOf("------------------------------")
        listOf("Reações semelhantes", "Padrão de cores", "Casas após 10x+", "Intervalo entre 10x+", "Análise de faixas", "Radar de quebras").forEachIndexed { index, nome ->
            Regex(Regex.escape(nome)).findAll(textoRobo).forEach { m ->
                if (separador >= 0 && m.range.first > separador) {
                    // Lista detalhada: somente o nome colorido, sem fundo de etiqueta.
                    textoRobo.setSpan(android.text.style.ForegroundColorSpan(coresNomes[index]), m.range.first, m.range.last + 1, flags)
                } else {
                    // Resumo superior: manter as etiquetas coloridas.
                    textoRobo.setSpan(android.text.style.BackgroundColorSpan(coresNomes[index]), m.range.first, m.range.last + 1, flags)
                    textoRobo.setSpan(android.text.style.ForegroundColorSpan(Color.WHITE), m.range.first, m.range.last + 1, flags)
                }
                textoRobo.setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD), m.range.first, m.range.last + 1, flags)
            }
        }
        // Percentuais em ciano; quantidades em laranja tanto no resumo quanto na lista.
        Regex("""\d+%""").findAll(textoRobo).forEach { m ->
            textoRobo.setSpan(android.text.style.ForegroundColorSpan(Color.rgb(70, 225, 255)), m.range.first, m.range.last + 1, flags)
            textoRobo.setSpan(android.text.style.RelativeSizeSpan(1.16f), m.range.first, m.range.last + 1, flags)
            textoRobo.setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD), m.range.first, m.range.last + 1, flags)
        }
        (Regex("""\(\d+\s*/\s*\d+\)""").findAll(textoRobo).toList() +
            Regex("""(?<=• )\d+\s*/\s*\d+""").findAll(textoRobo).toList()).forEach { m ->
            textoRobo.setSpan(android.text.style.ForegroundColorSpan(Color.rgb(255, 190, 75)), m.range.first, m.range.last + 1, flags)
            textoRobo.setSpan(android.text.style.RelativeSizeSpan(1.10f), m.range.first, m.range.last + 1, flags)
            textoRobo.setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD), m.range.first, m.range.last + 1, flags)
        }
        painelRobo.text = textoRobo
        painelRobo.setTextColor(if (oportunidade) Color.rgb(100, 240, 150) else if (ativos.isNotEmpty()) Color.rgb(255, 210, 90) else Color.LTGRAY)
    }

    private fun atualizarFrequencia() {
        if (!::painelFrequencia.isInitialized) return
        val cronologicoCompleto = resultados.asReversed()
        val temposCronologicos = marcasTempo.asReversed()
        val cronologico = cronologicoCompleto.indices.filter { idx ->
            val instante = temposCronologicos.getOrNull(idx) ?: 0L
            instante >= inicioAnaliseSessao && instante > 0L
        }.map { cronologicoCompleto[it] }

        data class Leitura(val texto: String, val casos: Int, val acertos: Int, val baixos: Int)
        fun analisar(casas: Int, alvo: Double): Leitura {
            if (cronologico.size <= casas) return Leitura("${casas} CASA • aguardando rodadas", 0, 0, 0)
            val padraoAtual = cronologico.takeLast(casas)
            var casos = 0
            var acertos = 0
            var baixos = 0
            for (i in 0 until cronologico.size - casas) {
                val janela = cronologico.subList(i, i + casas)
                val semelhante = janela.indices.all { k ->
                    kotlin.math.abs(janela[k] - padraoAtual[k]) <= maxOf(0.75, padraoAtual[k] * 0.35)
                }
                if (semelhante) {
                    casos++
                    val proximo = cronologico[i + casas]
                    if (proximo >= alvo) acertos++
                    if (proximo < 2.0) baixos++
                }
            }
            val percentual = if (casos == 0) 0 else acertos * 100 / casos
            val percentualBaixos = if (casos == 0) 0 else baixos * 100 / casos
            val alvoTexto = if (alvo >= 10.0) "10x+" else "2x+"
            val estado = if (casos < 10) "poucos casos" else "casos"
            val linha = "${casas} CASA • ${percentual}% ${alvoTexto} • ${percentualBaixos}% abaixo 2x • ${casos} ${estado}"
            return Leitura(linha, casos, acertos, baixos)
        }
        val um = analisar(1, 10.0)
        val dois = analisar(2, 2.0)
        val tres = analisar(3, 2.0)
        val statusSessao = when {
            um.casos < 10 -> "INDEFINIDO • AMOSTRA PEQUENA"
            um.baixos > um.acertos -> "BAIXOS PREDOMINAM NO HISTÓRICO"
            um.acertos > um.baixos -> "10X+ PREDOMINAM NO HISTÓRICO"
            else -> "COMPORTAMENTO MISTO"
        }
        painelFrequencia.text = textoComDestaque(
            "ANÁLISE DA SESSÃO • ${cronologico.size} RODADAS\n" +
                "1 CASA: ${um.texto}\n2 CASAS: ${dois.texto}\n3 CASAS: ${tres.texto}\n" +
                statusSessao + "\nFrequências históricas; não são previsão da próxima rodada.",
            listOf("1 CASA", "2 CASAS", "3 CASAS", "BAIXOS PREDOMINAM", "10X+ PREDOMINAM", "INDEFINIDO")
        )
    }

    private fun textoComDestaque(conteudo: String, marcadores: List<String>): CharSequence {
        val texto = android.text.SpannableString(conteudo)
        var inicio = 0
        conteudo.split("\n").forEach { linha ->
            val relevante = marcadores.any { linha.contains(it, ignoreCase = true) }
            if (relevante && linha.isNotBlank()) {
                texto.setSpan(android.text.style.ForegroundColorSpan(Color.rgb(255, 190, 110)), inicio, inicio + linha.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                texto.setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD), inicio, inicio + linha.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            inicio += linha.length + 1
        }
        return texto
    }

    private fun horarioAtual(): String {
        return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
    }

    private fun estilizarBotao(botao: Button, corFundo: Int, corBorda: Int) {
        botao.setTextColor(Color.WHITE)
        botao.textSize = 8f
        botao.setTypeface(null, android.graphics.Typeface.BOLD)
        botao.isAllCaps = false
        botao.elevation = 1f
        botao.minimumHeight = (23 * resources.displayMetrics.density).toInt()
        botao.minHeight = botao.minimumHeight
        botao.minimumWidth = 0
        botao.setPadding(2, 0, 2, 0)
        botao.background = GradientDrawable().apply {
            setColor(corFundo)
            setStroke(1, corBorda)
            cornerRadius = 7f
        }
    }

    private fun cartao(cor: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(cor)
            setStroke(1, Color.rgb(65, 80, 115))
            cornerRadius = 18f
        }
    }

    private fun margem(): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(-1, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = 5
        }
    }
private fun atualizarPainelEstrategia() {
        if (!::painelEstrategia.isInitialized) return
        painelEstrategia.textSize = 17f
        painelEstrategia.text =
            "ESTRATÉGIA PRINCIPAL — DUAS RODADAS → PRÓXIMA ≥ 2x\\n" +
            "Rodadas armazenadas: ${resultados.size}\\n" +
            "O aplicativo acompanha somente esta combinação e atualiza a frequência quando chega uma nova rodada.\\n\\n" +
            "O histórico serve para medir ocorrências anteriores; não é garantia de resultado futuro."
    }

    private data class ResultadoPadrao(val comparacoes: Int, val sucessos: Int, val tamanho: Int)

    // Compara blocos por categoria de cor, aceitando pequenas diferenças entre multiplicadores.
    private fun buscarPadraoAtual(serie: List<Double>, alvo: (Double) -> Boolean): ResultadoPadrao {
        val tamanhos = listOf(6, 9, 12, 15)
        var melhor = ResultadoPadrao(0, 0, 0)
        for (tamanho in tamanhos) {
            if (serie.size < tamanho + 5) continue
            val consulta = serie.takeLast(tamanho).map { categoria(it) }
            val limite = serie.size - tamanho - 5
            var comparacoes = 0
            var sucessos = 0
            for (inicio in 0..limite) {
                var iguais = 0
                for (k in 0 until tamanho) {
                    if (categoria(serie[inicio + k]) == consulta[k]) iguais++
                }
                if (iguais.toDouble() / tamanho >= 0.75) {
                    comparacoes++
                    if ((inicio + tamanho until inicio + tamanho + 5).any { alvo(serie[it]) }) sucessos++
                }
            }
            if (comparacoes >= 3 && (melhor.comparacoes == 0 || sucessos.toDouble() / comparacoes > melhor.sucessos.toDouble() / melhor.comparacoes)) {
                melhor = ResultadoPadrao(comparacoes, sucessos, tamanho)
            }
        }
        return melhor
    }

    private fun atualizarMonitoramento10x(valor: Double) {
        val prefs = getSharedPreferences("aviator", MODE_PRIVATE)
        val cronologico = resultados.asReversed()
        val base = cronologico.dropLast(1)
        val objetivos = listOf(Triple("10",10.0,null as Double?),Triple("25",2.0,5.0 as Double?))
        objetivos.forEach { (id,minimo,maximo) ->
            val chaveAtivo = "radar" + id + "x_ativo"
            val ativo = prefs.getBoolean(chaveAtivo,false)
            if (ativo) {
                val restantes=(prefs.getInt("radar" + id + "x_restantes",5)-1).coerceAtLeast(0)
                val acertou=valor>=minimo&&(maximo==null||valor<=maximo)
                val acertos=prefs.getInt("radar" + id + "x_acertos",0)+if(acertou)1 else 0
                val editor=prefs.edit().putInt("radar" + id + "x_restantes",restantes).putInt("radar" + id + "x_acertos",acertos).putBoolean(chaveAtivo,restantes>0)
                if(restantes==0){editor.putString("radar" + id + "x_resultado",if(acertos>0)"SIM" else "NÃO");editor.putInt("radar" + id + "x_ultimo_fim",resultados.size)}
                else editor.putString("radar" + id + "x_resultado","AVALIANDO")
                editor.apply()
                return@forEach
            }
            val candidatos=descobrirPadroes(base,minimo,2,maximo)
            val atual=cronologico.takeLast(5).map{categoriaValidador(it)}
            val candidato=candidatos.firstOrNull{(padrao,stats)->padrao.size<=atual.size&&atual.takeLast(padrao.size)==padrao&&stats.ocorrencias>=4&&stats.percentual>=55.0}
            val ultimoGatilho=prefs.getInt("radar" + id + "x_ultimo_gatilho",-1)
            if(candidato!=null&&ultimoGatilho!=resultados.size){
                val(padrao,stats)=candidato
                prefs.edit().putBoolean(chaveAtivo,true).putInt("radar" + id + "x_restantes",5).putInt("radar" + id + "x_acertos",0)
                    .putString("radar" + id + "x_resultado","AVALIANDO").putInt("radar" + id + "x_matches",stats.ocorrencias)
                    .putInt("radar" + id + "x_hits",stats.vitorias).putInt("radar" + id + "x_bloco",padrao.size)
                    .putInt("radar" + id + "x_ultimo_gatilho",resultados.size).apply()
            }else if(ultimoGatilho!=resultados.size){
                prefs.edit().putString("radar" + id + "x_resultado","AGUARDANDO").apply()
            }
        }
    }

    // Quatro detectores VIP mantidos; A4 (Quebra) e A5 (Rosa Quebra) foram removidos.
    private fun atualizarBibliotecaPadroes() {
        if (!::quadroPadroes.isInitialized || !::quadroDezX.isInitialized) return
        val posicoesAntesDaAtualizacao = mutableMapOf<String, Int>().apply { putAll(posicoesRolagemFaixas) }
        quadroPadroes.removeAllViews()
        quadroDezX.removeAllViews()

        // A análise usa sempre a janela móvel dos últimos 60 minutos.
        // O histórico completo continua armazenado separadamente (até 2.000 rodadas).
        val agora = System.currentTimeMillis()
        val corte = agora - 60L * 60L * 1000L
        val serieCronoCompleta = resultados.asReversed()
        val temposCronoCompleta = marcasTempo.asReversed()
        val horariosCronoCompleta = horarios.asReversed()
        val indicesJanela = serieCronoCompleta.indices.filter { idx ->
            val instante = temposCronoCompleta.getOrNull(idx) ?: 0L
            instante in corte..agora
        }
        val serie = indicesJanela.map { serieCronoCompleta[it] }
        val tempos = indicesJanela.map { temposCronoCompleta[it] }
        val horariosJanela = indicesJanela.map { horariosCronoCompleta.getOrNull(it).orEmpty() }

        val cores = listOf(Color.rgb(70,165,245), Color.rgb(160,115,245), Color.rgb(245,90,175))
        fun linha(texto: String, tamanho: Float = 13f, cor: Int = Color.WHITE, negrito: Boolean = false) {
            quadroPadroes.addView(TextView(this).apply {
                text = texto
                textSize = tamanho
                setTextColor(cor)
                if (negrito) setTypeface(null, android.graphics.Typeface.BOLD)
                setPadding(3, 2, 3, 2)
            })
        }
        fun tempo(ms: Long): String {
            if (ms <= 0L) return "--"
            return "${ms / 60000L} min"
        }
        fun faixaHorizontal(titulo: String, itens: List<String>, cor: Int) {
            linha(titulo, 13f, cor, true)
            val faixa = HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = true
                setOnScrollChangeListener { _, scrollX, _, _, _ ->
                    posicoesRolagemFaixas[titulo] = scrollX
                }
                addView(LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    itens.forEach { item ->
                        addView(TextView(this@MainActivity).apply {
                            text = item
                            textSize = 13f
                            setTextColor(Color.WHITE)
                            setPadding(8, 5, 8, 5)
                            background = cartao(Color.rgb(28, 34, 48))
                        }, LinearLayout.LayoutParams(-2, -2).apply {
                            rightMargin = (5 * resources.displayMetrics.density).toInt()
                        })
                    }
                })
            }
            faixa.setOnTouchListener { view, event ->
                when (event.actionMasked) {
                    android.view.MotionEvent.ACTION_DOWN,
                    android.view.MotionEvent.ACTION_MOVE -> view.parent?.requestDisallowInterceptTouchEvent(true)
                    android.view.MotionEvent.ACTION_UP,
                    android.view.MotionEvent.ACTION_CANCEL -> view.parent?.requestDisallowInterceptTouchEvent(false)
                }
                false
            }
            quadroPadroes.addView(faixa)
            faixa.post { faixa.scrollTo(posicoesAntesDaAtualizacao[titulo] ?: 0, 0) }
        }

        // O painel de casas usa uma janela móvel independente de 20 minutos.
        val corteCasas = agora - 20L * 60L * 1000L
        val indices20Min = serieCronoCompleta.indices.filter { idx ->
            val instante = temposCronoCompleta.getOrNull(idx) ?: 0L
            instante in corteCasas..agora
        }
        val serie20Min = indices20Min.map { serieCronoCompleta[it] }
        val rosas20Min = serie20Min.indices.filter { serie20Min[it] >= 10.0 }
        val frequenciasCasas = mutableMapOf<Int, Int>()
        for (i in 1 until rosas20Min.size) {
            val casas = rosas20Min[i] - rosas20Min[i - 1]
            if (casas in 1..20) frequenciasCasas[casas] = (frequenciasCasas[casas] ?: 0) + 1
        }
        linha("CASAS QUE SE REPETIRAM APÓS 10X+  •  ÚLTIMOS 20 MIN", 13f, Color.rgb(245,150,205), true)
        val gradeCasas = GridLayout(this).apply {
            columnCount = 10
            rowCount = 2
            useDefaultMargins = false
            setPadding(1, 2, 1, 2)
        }
        // Só aparecem as posições com repetição observada na janela atual.
        for (casa in 1..20) {
            val contagem = frequenciasCasas[casa] ?: 0
            if (contagem == 0) continue
            val celula = TextView(this).apply {
                text = "${casa}ª\n${contagem}x"
                gravity = Gravity.CENTER
                textSize = 10f
                setTextColor(Color.WHITE)
                setPadding(1, 2, 1, 2)
                background = cartao(Color.rgb(28, 34, 48))
            }
            gradeCasas.addView(celula, GridLayout.LayoutParams(
                GridLayout.spec((casa - 1) / 10, 1),
                GridLayout.spec((casa - 1) % 10, 1f)
            ).apply {
                width = 0
                height = (25 * resources.displayMetrics.density).toInt()
                setMargins(2, 2, 2, 2)
            })
        }
        if (frequenciasCasas.isEmpty()) {
            linha("Nenhuma casa repetida nesta janela de 20 minutos.", 11f, Color.LTGRAY)
        } else {
            quadroPadroes.addView(gradeCasas)
        }
        // Painel paralelo: repetição dos intervalos em minutos entre eventos 10x+,
        // calculados somente com eventos ocorridos dentro da mesma janela móvel de 20 minutos.
        val frequenciasMinutos = mutableMapOf<Int, Int>()
        for (i in 1 until rosas20Min.size) {
            val indiceAnterior = indices20Min[rosas20Min[i - 1]]
            val indiceAtual = indices20Min[rosas20Min[i]]
            val tAnterior = temposCronoCompleta.getOrNull(indiceAnterior) ?: 0L
            val tAtual = temposCronoCompleta.getOrNull(indiceAtual) ?: 0L
            if (tAnterior > 0L && tAtual > tAnterior) {
                val minutos = ((tAtual - tAnterior) / 60000L).toInt()
                if (minutos in 1..20) {
                    frequenciasMinutos[minutos] = (frequenciasMinutos[minutos] ?: 0) + 1
                }
            }
        }
        linha("INTERVALOS EM MINUTOS QUE SE REPETIRAM ENTRE 10X+  •  ÚLTIMOS 20 MIN", 13f, Color.rgb(100,205,255), true)
        val gradeMinutos = GridLayout(this).apply {
            columnCount = 10
            rowCount = 2
            useDefaultMargins = false
            setPadding(1, 2, 1, 2)
        }
        for (minuto in 1..20) {
            val contagem = frequenciasMinutos[minuto] ?: 0
            if (contagem == 0) continue
            val celula = TextView(this).apply {
                text = "${minuto} min\n${contagem}x"
                gravity = Gravity.CENTER
                textSize = 10f
                setTextColor(Color.WHITE)
                setPadding(1, 2, 1, 2)
                background = cartao(Color.rgb(28, 34, 48))
            }
            gradeMinutos.addView(celula, GridLayout.LayoutParams(
                GridLayout.spec((minuto - 1) / 10, 1),
                GridLayout.spec((minuto - 1) % 10, 1f)
            ).apply {
                width = 0
                height = (25 * resources.displayMetrics.density).toInt()
                setMargins(2, 2, 2, 2)
            })
        }
        if (frequenciasMinutos.isEmpty()) {
            linha("Nenhum intervalo em minutos se repetiu nesta janela de 20 minutos.", 11f, Color.LTGRAY)
        } else {
            quadroPadroes.addView(gradeMinutos)
        }
        // As faixas de minutagem continuam usando a janela móvel de 60 minutos.
        val rosasCrono = serie.indices.filter { serie[it] >= 10.0 }
        val registrosMinutagem10x = rosasCrono.mapIndexed { indice, idx ->
            val anteriorIdx = if (indice > 0) rosasCrono[indice - 1] else -1
            val casas = if (anteriorIdx >= 0) idx - anteriorIdx else 0
            val t0 = if (anteriorIdx >= 0) tempos.getOrNull(anteriorIdx) ?: 0L else 0L
            val t1 = tempos.getOrNull(idx) ?: 0L
            val intervalo = if (t0 > 0L && t1 > t0) tempo(t1 - t0) else "--"
            val casaTexto = if (anteriorIdx >= 0) "${casas}ª" else "—"
            Triple(casaTexto, "${serie[idx]}x", intervalo)
        }.asReversed().take(30)

        linha("ÚLTIMAS 30 ROSAS • HORÁRIO E ORDEM", 12f, Color.rgb(245,150,205), true)
        val gradeRosas = GridLayout(this).apply {
            columnCount = 9
            rowCount = (registrosMinutagem10x.size + 8) / 9
            useDefaultMargins = false
            setPadding(1, 1, 1, 1)
        }
        if (registrosMinutagem10x.isEmpty()) {
            linha("Aguardando multiplicadores 10x+ na janela de 60 minutos.", 10f, Color.LTGRAY)
        } else {
            registrosMinutagem10x.forEachIndexed { indice, registro ->
                val idxRosa = rosasCrono.asReversed().getOrNull(indice) ?: -1
                val horarioRosa = if (idxRosa >= 0) horariosJanela.getOrNull(idxRosa).orEmpty() else ""
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(2, 3, 2, 3)
                    background = cartao(Color.rgb(34, 24, 43))
                    addView(TextView(this@MainActivity).apply {
                        text = registro.second
                        textSize = 11f
                        setTypeface(null, android.graphics.Typeface.BOLD)
                        setTextColor(Color.rgb(255, 115, 190))
                        gravity = Gravity.CENTER
                    })
                    addView(TextView(this@MainActivity).apply {
                        text = horarioRosa.ifBlank { "--:--:--" }
                        textSize = 9f
                        setTextColor(Color.WHITE)
                        gravity = Gravity.CENTER
                    })
                    addView(TextView(this@MainActivity).apply {
                        text = "${indice + 1}ª • ${registro.third}"
                        textSize = 8f
                        setTextColor(Color.rgb(120, 220, 255))
                        gravity = Gravity.CENTER
                    })
                }
                gradeRosas.addView(card, GridLayout.LayoutParams(
                    GridLayout.spec(indice / 9, 1),
                    GridLayout.spec(indice % 9, 1f)
                ).apply {
                    width = 0
                    height = (48 * resources.displayMetrics.density).toInt()
                    setMargins(2, 2, 2, 2)
                })
            }
            quadroPadroes.addView(gradeRosas)
        }
    }

    // Conta mudanças entre combinações consecutivas de blocos azul/roxo.
    // A primeira combinação define a referência; cada combinação diferente soma uma quebra.
    // Retorna casos/acertos da faixa mais recorrente identificada nas últimas 30 rodadas.
    private fun calcularSinalFaixas(serie: List<Double>): Pair<Int, Int> {
        if (serie.size < 3) return 0 to 0
        val janela = serie.takeLast(30)
        data class Candidato(val faixa: Int, val metadeBaixa: Boolean, val anteriorAcima: Boolean, val repeticoes: Int)
        val candidatos = mutableListOf<Candidato>()
        val faixas = janela.drop(1).map { it.toInt() }.filter { it >= 2 }.distinct()
        for (faixa in faixas) {
            for (metadeBaixa in listOf(true, false)) {
                var abaixo = 0
                var acima = 0
                for (i in 1 until janela.size) {
                    val v = janela[i]
                    val pertence = if (metadeBaixa) v >= faixa.toDouble() && v < faixa + 0.50
                        else v >= faixa + 0.50 && v < faixa + 1.0
                    if (pertence) {
                        if (janela[i - 1] < 2.0) abaixo++ else acima++
                    }
                }
                if (abaixo != acima && maxOf(abaixo, acima) >= 2) {
                    candidatos.add(Candidato(faixa, metadeBaixa, acima > abaixo, maxOf(abaixo, acima)))
                }
            }
        }
        val escolhido = candidatos.sortedWith(
            compareByDescending<Candidato> { it.repeticoes }.thenBy { it.faixa }
        ).firstOrNull() ?: return 0 to 0
        var casos = 0
        var acertos = 0
        for (i in 1 until serie.size - 1) {
            val v = serie[i]
            val pertence = if (escolhido.metadeBaixa) v >= escolhido.faixa.toDouble() && v < escolhido.faixa + 0.50
                else v >= escolhido.faixa + 0.50 && v < escolhido.faixa + 1.0
            val anteriorCorreto = if (escolhido.anteriorAcima) serie[i - 1] >= 2.0 else serie[i - 1] < 2.0
            if (pertence && anteriorCorreto) {
                casos++
                if (serie[i + 1] >= 3.0) acertos++
            }
        }
        return casos to acertos
    }

    // Compara as quebras do ciclo ainda em formação com ciclos históricos.
    // Cada caso é um ciclo encerrado por 10x+; acerto = rodada seguinte >=3x.
    private fun calcularSinalQuebras(serie: List<Double>): Pair<Int, Int> {
        if (serie.size < 3) return 0 to 0
        fun contarQuebras(blocos: List<String>): Int {
            if (blocos.size < 2) return -1
            var anterior: String? = null
            var quebras = 0
            for (i in 1 until blocos.size) {
                val b1 = blocos[i - 1]
                val b2 = blocos[i]
                val n1 = b1.drop(1).toIntOrNull() ?: continue
                val n2 = b2.drop(1).toIntOrNull() ?: continue
                val azul = if (b1.startsWith("A")) n1 else n2
                val roxo = if (b1.startsWith("R")) n1 else n2
                val padrao = "$azul:$roxo"
                if (anterior != null && padrao != anterior) quebras++
                anterior = padrao
            }
            return quebras
        }
        val historico = mutableListOf<Pair<Int, Double>>()
        var blocos = mutableListOf<String>()
        var cor: Int? = null
        var quantidade = 0
        fun fecharBloco() {
            if (quantidade > 0 && cor != null) blocos.add((if (cor == 0) "A" else "R") + quantidade)
            quantidade = 0
        }
        for (i in serie.indices) {
            val categoria = categoriaValidador(serie[i])
            if (categoria == 2) {
                fecharBloco()
                val quebras = contarQuebras(blocos)
                if (quebras >= 0 && i + 1 < serie.size) historico.add(quebras to serie[i + 1])
                blocos = mutableListOf()
                cor = null
            } else {
                if (cor != null && cor != categoria) fecharBloco()
                cor = categoria
                quantidade++
            }
        }
        // Mantém a mesma referência do Radar visual: somente blocos já fechados
        // entram no cálculo do ciclo atual; o bloco ainda aberto não é contado.
        val quebrasAtuais = contarQuebras(blocos)
        if (quebrasAtuais < 0) return 0 to 0
        val semelhantes = historico.filter { it.first == quebrasAtuais }
        return semelhantes.size to semelhantes.count { it.second >= 3.0 }
    }

    private data class RadarCiclo(val multiplicador: Double, val quebras: Int, val ultimoPadrao: String)
    private data class RadarAtual(val quebras: Int, val ultimoPadrao: String, val corAtual: Int)

    private fun analisarCicloRadar(blocos: List<String>): Pair<Int, String> {
        if (blocos.size < 2) return 0 to "Aguardando 2 blocos"
        var anterior: String? = null
        var quebras = 0
        var ultimo = ""
        for (i in 1 until blocos.size) {
            val b1 = blocos[i - 1]
            val b2 = blocos[i]
            val n1 = b1.drop(1).toIntOrNull() ?: continue
            val n2 = b2.drop(1).toIntOrNull() ?: continue
            val azul = if (b1.startsWith("A")) n1 else n2
            val roxo = if (b1.startsWith("R")) n1 else n2
            val padrao = "$azul:$roxo"
            if (anterior != null && padrao != anterior) quebras++
            anterior = padrao
            ultimo = "${azul} para ${roxo}"
        }
        return quebras to ultimo.ifBlank { "Aguardando padrão" }
    }

    private fun calcularRadarQuebras(): Pair<List<RadarCiclo>, RadarAtual> {
        val cronologico = resultados.asReversed()
        val ciclosBlocos = mutableListOf<List<String>>()
        val ciclosMult = mutableListOf<Double>()
        var blocos = mutableListOf<String>()
        var cor: Int? = null
        var quantidade = 0
        fun fecharBloco() {
            if (quantidade > 0 && cor != null) {
                blocos.add((if (cor == 0) "A" else "R") + quantidade)
            }
            quantidade = 0
        }
        cronologico.forEach { valor ->
            val categoria = categoriaValidador(valor)
            if (categoria == 2) {
                fecharBloco()
                ciclosBlocos.add(blocos.toList())
                ciclosMult.add(valor)
                blocos = mutableListOf()
                cor = null
            } else {
                if (cor != null && cor != categoria) fecharBloco()
                cor = categoria
                quantidade++
            }
        }
        val corAtual = cor ?: -1
        val blocosFechados = blocos.toMutableList()
        val blocosExibicao = blocos.toMutableList()
        if (quantidade > 0 && cor != null) {
            blocosExibicao.add((if (cor == 0) "A" else "R") + quantidade)
        }
        val ciclos = ciclosBlocos.mapIndexed { idx, lista ->
            val (qtd, ultimo) = analisarCicloRadar(lista)
            RadarCiclo(ciclosMult[idx], qtd, ultimo)
        }.takeLast(100)
        val (qtdAtual, ultimoAtual) = analisarCicloRadar(blocosFechados)
        val atual = RadarAtual(qtdAtual, ultimoAtual, corAtual)
        return ciclos to atual
    }

    private fun atualizarRadarQuebras() {
        if (!::quadroRadarQuebras.isInitialized) return
        quadroRadarQuebras.removeAllViews()
        val (ciclos, atual) = calcularRadarQuebras()
        fun texto(valor: String, cor: Int = Color.WHITE, tamanho: Float = 11f, bold: Boolean = false) {
            quadroRadarQuebras.addView(TextView(this).apply {
                text = valor
                textSize = tamanho
                setTextColor(cor)
                if (bold) setTypeface(null, android.graphics.Typeface.BOLD)
                setPadding(2, 2, 2, 2)
            })
        }
        texto("RADAR DE QUEBRAS ENTRE ROSAS", Color.rgb(245, 190, 90), 14f, true)
        val atualCor = when (atual.corAtual) {
            0 -> Color.rgb(70,165,245)
            1 -> Color.rgb(160,115,245)
            else -> Color.LTGRAY
        }
        val sequenciaAtual = atual.ultimoPadrao
        texto("CICLO ATUAL  •  Quebras: ${atual.quebras}", Color.WHITE, 12f, true)
        texto(if (sequenciaAtual.isBlank()) "Aguardando blocos azul/roxo..." else sequenciaAtual, atualCor, 11f)
        texto("ÚLTIMOS 4 CICLOS  •  até 100 guardados", Color.LTGRAY, 10f, true)
        if (ciclos.isEmpty()) {
            texto("Ainda não há ciclo encerrado por resultado 10x+.", Color.LTGRAY, 10f)
        } else {
            ciclos.takeLast(4).asReversed().forEachIndexed { index, ciclo ->
                texto("${index + 1}. Rosa ${String.format(Locale.US, "%.2f", ciclo.multiplicador)}x  •  ${ciclo.quebras} quebras", Color.WHITE, 11f, true)
                texto(ciclo.ultimoPadrao, Color.rgb(175,185,205), 10f)
            }
        }
        texto("A primeira combinação é a referência; cada mudança soma 1 quebra.", Color.DKGRAY, 9f)
    }

    private data class EstatisticaPadrao(val ocorrencias:Int,val vitorias:Int,val derrotas:Int,val semGale:Int,val porGale:List<Int>,val maiorSequencia:Int) {
        val percentual:Double get()=if(ocorrencias==0)0.0 else vitorias*100.0/ocorrencias
    }
    private fun estatisticaPadrao(serie:List<Double>,padrao:List<Int>,alvo:Double,gales:Int,alvoMax:Double?=null):EstatisticaPadrao {
        if(padrao.isEmpty()||serie.size<padrao.size+1)return EstatisticaPadrao(0,0,0,0,List(gales+1){0},0)
        var total=0;var vitorias=0;var semGale=0;val porGale=MutableList(gales+1){0};val sinais=mutableListOf<Boolean>()
        for(inicio in 0..(serie.size-padrao.size-1)){
            var igual=true
            for(k in padrao.indices)if(categoriaValidador(serie[inicio+k])!=padrao[k]){igual=false;break}
            if(!igual)continue
            total++;var nivel=-1
            for(g in 0..gales){val idx=inicio+padrao.size+g;if(idx<serie.size&&serie[idx]>=alvo&&(alvoMax==null||serie[idx]<=alvoMax)){nivel=g;break}}
            val venceu=nivel>=0;sinais.add(venceu)
            if(venceu){vitorias++;porGale[nivel]++;if(nivel==0)semGale++}
        }
        var atual=0;var maior=0
        sinais.forEach{if(it){atual++;maior=maxOf(maior,atual)}else atual=0}
        return EstatisticaPadrao(total,vitorias,total-vitorias,semGale,porGale,maior)
    }
    private fun categoriaValidador(v:Double):Int=when{v<2.0->0;v<10.0->1;else->2}
    private fun nomeCor(id:Int)=when(id){0->"AZUL";1->"ROXO";else->"ROSA"}
    private fun descobrirPadroes(serie:List<Double>,alvo:Double,gales:Int,alvoMax:Double?=null):List<Pair<List<Int>,EstatisticaPadrao>> {
        if(serie.size<50)return emptyList()
        val corte=(serie.size*0.65).toInt();val treino=serie.take(corte);val teste=serie.drop(corte)
        val candidatos=mutableListOf<Pair<List<Int>,EstatisticaPadrao>>()
        for(tamanho in 2..5){
            val total=Math.pow(3.0,tamanho.toDouble()).toInt()
            for(codigo in 0 until total){
                var n=codigo;val padrao=MutableList(tamanho){0}
                for(i in tamanho-1 downTo 0){padrao[i]=n%3;n/=3}
                val hist=estatisticaPadrao(treino,padrao,alvo,gales,alvoMax)
                val valid=estatisticaPadrao(teste,padrao,alvo,gales,alvoMax)
                if(hist.ocorrencias>=6&&valid.ocorrencias>=4&&valid.percentual>=55.0)candidatos.add(padrao to valid)
            }
        }
        return candidatos.sortedWith(compareByDescending<Pair<List<Int>,EstatisticaPadrao>>{it.second.percentual}.thenByDescending{it.second.ocorrencias}).take(5)
    }
    private fun medirPadrao(tamanho: Int, alvo: Double): Pair<Int, Int> {
        if (resultados.size <= tamanho) return 0 to 0
        val padraoAtual = (tamanho - 1 downTo 0).map { categoria(resultados[it]) }
        var ocorrencias = 0
        var acertos = 0
        for (indiceSeguinte in 0 until resultados.size - tamanho) {
            var corresponde = true
            for (posicao in 0 until tamanho) {
                val indiceHistorico = indiceSeguinte + tamanho - posicao
                if (categoria(resultados[indiceHistorico]) != padraoAtual[posicao]) { corresponde = false; break }
            }
            if (corresponde) { ocorrencias++; if (resultados[indiceSeguinte] > alvo) acertos++ }
        }
        return ocorrencias to acertos
    }

private fun analisarCicloCronologico(): String {
        return "Análise cronológica antiga desativada. O motor novo compara sequências e resultados posteriores."
    }

    private fun atualizarHistorico() {
        // A faixa horizontal antiga foi removida; os resultados ficam na grade colorida.
    }

    private fun testarPadraoRecente(tamanho: Int, alvo: Double): Pair<Int, Int> {
        if (resultados.size <= tamanho + 1) return Pair(0, 0)
        fun categoria(v: Double): Int = when {
            v < 2.0 -> 0
            v < 5.0 -> 1
            v < 10.0 -> 2
            v < 20.0 -> 3
            v < 50.0 -> 4
            else -> 5
        }
        val atual = (0 until tamanho).map { categoria(resultados[tamanho - 1 - it]) }
        var ocorrencias = 0
        var acertos = 0
        for (inicio in tamanho + 1 until resultados.size) {
            var igual = true
            for (k in 0 until tamanho) {
                if (categoria(resultados[inicio - tamanho + k]) != atual[k]) {
                    igual = false
                    break
                }
            }
            if (igual) {
                ocorrencias++
                if (resultados[inicio - tamanho - 1] > alvo) acertos++
            }
        }
        return Pair(ocorrencias, acertos)
    }

}
