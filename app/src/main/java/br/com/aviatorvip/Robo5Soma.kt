package br.com.aviatorvip

import java.math.BigDecimal
import java.util.Locale

/**
 * Robô 5: soma acumulada dos multiplicadores completos entre duas referências 4x+.
 * A referência inicial e a referência final não entram na soma.
 * O valor só é apresentado quando chega a próxima referência 4x+.
 */
object Robo5Soma {
    data class Atual(
        val base: Double,
        val referenciaFinal: Double,
        val rodadas: Int,
        val somaMinutos: Double
    )

    data class Relatorio(val ultimoCicloFechado: Atual?)

    fun analisar(
        resultadosRecentes: List<Double>,
        temposRecentes: List<Long>,
        agora: Long = System.currentTimeMillis()
    ): Relatorio {
        val valores = resultadosRecentes.asReversed()
        var aguardandoFechamento = false
        var base = 0.0
        var soma = BigDecimal.ZERO
        var rodadas = 0
        var ultimo: Atual? = null

        for (valor in valores) {
            if (!valor.isFinite() || valor < 0.0) continue
            if (valor >= 4.0) {
                if (aguardandoFechamento) {
                    ultimo = Atual(base, valor, rodadas, soma.toDouble())
                }
                base = valor
                soma = BigDecimal.ZERO
                rodadas = 0
                aguardandoFechamento = true
            } else if (aguardandoFechamento) {
                soma = soma.add(BigDecimal.valueOf(valor))
                rodadas++
            }
        }
        return Relatorio(ultimo)
    }

    fun formatar(relatorio: Relatorio): String {
        val ciclo = relatorio.ultimoCicloFechado
            ?: return "ROBÔ 5 • SOMA 4x+\nAGUARDANDO PRÓXIMO 4x+"
        return buildString {
            append("ROBÔ 5 • SOMA 4x+\n")
            append(String.format(Locale.US, "%.2fx → %.2fx  •  %d RODADAS\n", ciclo.base, ciclo.referenciaFinal, ciclo.rodadas))
            append(String.format(Locale.US, "SOMA ACUMULADA: %.2f MIN", ciclo.somaMinutos))
        }
    }
}
