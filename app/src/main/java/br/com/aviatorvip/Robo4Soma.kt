package br.com.aviatorvip

import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Robô 4 — ciclos entre multiplicadores rosa (10x ou mais).
 * Soma A exclui a rosa inicial e inclui os resultados seguintes até a rosa final.
 * Soma B também inclui a parte decimal da rosa inicial.
 * Entradas mais recentes primeiro; o cálculo é feito em ordem cronológica.
 */
object Robo4Soma {
    data class Ciclo(val rosaInicial: Double, val rosaFinal: Double, val rodadasIntermediarias: Int,
        val somaA: Double, val somaB: Double, val inicio: Long, val fim: Long,
        val intervaloMinutos: Double, val erroA: Double, val erroB: Double)
    data class Relatorio(val ciclos: List<Ciclo>) { val ultimo: Ciclo? get() = ciclos.lastOrNull() }
    private fun decimal(valor: Double): BigDecimal = BigDecimal.valueOf(valor).remainder(BigDecimal.ONE).abs()

    fun analisar(resultadosRecentes: List<Double>, temposRecentes: List<Long>,
        horariosRecentes: List<String> = emptyList(), agora: Long = System.currentTimeMillis()): Relatorio {
        val valores = resultadosRecentes.asReversed()
        val tempos = temposRecentes.asReversed()
        val ciclos = mutableListOf<Ciclo>()
        var indiceRosa = -1
        var somaA = BigDecimal.ZERO
        var somaB = BigDecimal.ZERO
        var rodadas = 0
        for (i in valores.indices) {
            val valor = valores[i]
            if (!valor.isFinite() || valor < 1.0) continue
            val parte = decimal(valor)
            if (valor >= 10.0) {
                if (indiceRosa >= 0) {
                    val inicio = tempos.getOrNull(indiceRosa)?.takeIf { it > 0L } ?: 0L
                    val fim = tempos.getOrNull(i)?.takeIf { it > 0L } ?: 0L
                    val intervalo = if (inicio > 0L && fim > inicio) (fim - inicio) / 60000.0 else 0.0
                    somaA = somaA.add(parte) // inclui a rosa final na soma A\n                    somaB = somaB.add(parte) // soma B inclui rosa inicial e final\n                    val a = somaA.toDouble(); val b = somaB.toDouble()
                    ciclos += Ciclo(valores[indiceRosa], valor, rodadas, a, b, inicio, fim, intervalo,
                        if (intervalo > 0.0) kotlin.math.abs(a - intervalo) else -1.0,
                        if (intervalo > 0.0) kotlin.math.abs(b - intervalo) else -1.0)
                }
                indiceRosa = i; somaA = BigDecimal.ZERO; somaB = parte; rodadas = 0
            } else if (indiceRosa >= 0) {
                somaA = somaA.add(parte); somaB = somaB.add(parte); rodadas++
            }
        }
        return Relatorio(ciclos)
    }

    private fun hora(instante: Long): String = if (instante > 0L)
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(instante)) else "--:--"

    fun formatar(relatorio: Relatorio): String {
        val c = relatorio.ultimo ?: return "ROBÔ 4 • SOMA ENTRE ROSAS 10x+\nAGUARDANDO DOIS MULTIPLICADORES ROSA"
        return buildString {
            append("ROBÔ 4 • SOMA ENTRE ROSAS 10x+\n")
            append(String.format(Locale.US, "%.2fx → %.2fx  •  %d rodadas\n", c.rosaInicial, c.rosaFinal, c.rodadasIntermediarias))
            append(String.format(Locale.US, "SOMA A %.2f  |  SOMA B %.2f\n", c.somaA, c.somaB))
            append("INTERVALO REAL: ")
            append(if (c.intervaloMinutos > 0.0) String.format(Locale.US, "%.2f min", c.intervaloMinutos) else "sem horário válido")
            append("  •  " + hora(c.inicio) + "–" + hora(c.fim) + "\n")
            if (c.intervaloMinutos > 0.0) append(String.format(Locale.US, "ERRO A %.2f min  |  ERRO B %.2f min", c.erroA, c.erroB))
            else append("Aguardando horários válidos para medir o erro.")
        }
    }
}