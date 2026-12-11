package br.com.aviatorvip

import java.math.BigDecimal
import java.util.Locale

/**
 * Robô 4: soma acumulada dos multiplicadores completos entre duas referências 6x+.
 * A referência inicial e a referência final não entram na soma.
 * O valor só é apresentado quando chega a próxima referência 6x+.
 */
object Robo4Soma {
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
            if (valor >= 6.0) {
                if (aguardandoFechamento) {
                    ultimo = Atual(base, valor, rodadas, soma.toDouble())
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
            ?: return "ROBÔ 4 • SOMA 6x+\nAGUARDANDO PRÓXIMO 6x+"
        return buildString {
            append("ROBÔ 4 • SOMA 6x+\n")
            append(String.format(Locale.US, "%.2fx → %.2fx  •  %d RODADAS\n", ciclo.base, ciclo.referenciaFinal, ciclo.rodadas))
            append(String.format(Locale.US, "SOMA ACUMULADA: %.2f MIN", ciclo.somaMinutos))
        }
    }
}
