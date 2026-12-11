package br.com.aviatorvip

import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Robô 5: soma os multiplicadores completos entre referências 4x+.
 * Ao chegar a próxima referência, usa o horário dela como base e acrescenta
 * a soma (em minutos) para exibir o horário projetado.
 */
object Robo5Soma {
    data class Atual(
        val base: Double,
        val referenciaFinal: Double,
        val rodadas: Int,
        val somaMinutos: Double,
        val horarioReferencia: String,
        val horarioProjetado: String
    )

    data class Relatorio(val ultimoCicloFechado: Atual?)

    fun analisar(
        resultadosRecentes: List<Double>,
        temposRecentes: List<Long>,
        agora: Long = System.currentTimeMillis()
    ): Relatorio {
        val valores = resultadosRecentes.asReversed()
        val tempos = temposRecentes.asReversed()
        var aguardandoFechamento = false
        var base = 0.0
        var soma = BigDecimal.ZERO
        var rodadas = 0
        var ultimo: Atual? = null

        for (i in valores.indices) {
            val valor = valores[i]
            if (!valor.isFinite() || valor < 0.0) continue
            if (valor >= 4.0) {
                if (aguardandoFechamento) {
                    val instanteReferencia = tempos.getOrNull(i) ?: 0L
                    val horarioReferencia = if (instanteReferencia > 0L) {
                        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(instanteReferencia))
                    } else "--:--:--"
                    val millisProjetados = if (instanteReferencia > 0L) {
                        instanteReferencia + soma.multiply(BigDecimal("60000")).toLong()
                    } else 0L
                    val horarioProjetado = if (millisProjetados > 0L) {
                        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(millisProjetados))
                    } else "--:--:--"
                    ultimo = Atual(base, valor, rodadas, soma.toDouble(), horarioReferencia, horarioProjetado)
                }
                aguardandoFechamento = true
                base = valor
                soma = BigDecimal.ZERO
                rodadas = 0
            } else if (aguardandoFechamento) {
                soma = soma.add(BigDecimal.valueOf(valor))
                rodadas++
            }
        }
        return Relatorio(ultimo)
    }

    fun formatar(relatorio: Relatorio): String {
        val ciclo = relatorio.ultimoCicloFechado
            ?: return "ROBÔ 5 • SOMA 4x+\\nAGUARDANDO PRÓXIMO 4x+"
        return buildString {
            append("ROBÔ 5 • SOMA 4x+\\n")
            append(String.format(Locale.US, "%.2fx → %.2fx  •  %d RODADAS\\n", ciclo.base, ciclo.referenciaFinal, ciclo.rodadas))
            append(String.format(Locale.US, "SOMA: %.2f MIN  •  BASE: %s\\n", ciclo.somaMinutos, ciclo.horarioReferencia))
            append("HORÁRIO PROJETADO: ${ciclo.horarioProjetado}")
        }
    }
}
