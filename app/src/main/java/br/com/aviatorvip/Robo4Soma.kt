package br.com.aviatorvip

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Robô 4: soma somente a parte decimal dos resultados entre dois eventos 10x+.
 * Recebe resultados e horários em ordem mais recente -> mais antigo.
 * Não altera nem interfere nos motores dos demais robôs.
 */
object Robo4Soma {
    data class Ciclo(
        val rosaInicial: Double,
        val rosaFinal: Double,
        val rodadas: Int,
        val somaDecimal: Double,
        val minutos: Double
    )

    data class Atual(
        val rosaInicial: Double,
        val rodadas: Int,
        val somaDecimal: Double,
        val minutos: Double
    )

    data class Relatorio(
        val atual: Atual?,
        val ciclos: List<Ciclo>,
        val mediaSoma: Double?,
        val mediaMinutos: Double?
    )

    fun analisar(
        resultadosRecentes: List<Double>,
        temposRecentes: List<Long>,
        agora: Long = System.currentTimeMillis()
    ): Relatorio {
        val valores = resultadosRecentes.asReversed()
        val tempos = temposRecentes.asReversed()
        val indicesRosa = valores.indices.filter { valores[it] >= 10.0 }
        val ciclos = mutableListOf<Ciclo>()

        for (p in 0 until indicesRosa.size - 1) {
            val inicio = indicesRosa[p]
            val fim = indicesRosa[p + 1]
            var soma = 0.0
            for (i in inicio + 1 until fim) {
                soma += parteDecimal(valores[i])
            }
            val t0 = tempos.getOrNull(inicio) ?: 0L
            val t1 = tempos.getOrNull(fim) ?: 0L
            val minutos = if (t0 > 0L && t1 > t0) (t1 - t0) / 60000.0 else 0.0
            ciclos += Ciclo(
                rosaInicial = valores[inicio],
                rosaFinal = valores[fim],
                rodadas = (fim - inicio - 1).coerceAtLeast(0),
                somaDecimal = soma,
                minutos = minutos
            )
        }

        val atual = indicesRosa.lastOrNull()?.let { inicio ->
            var soma = 0.0
            for (i in inicio + 1 until valores.size) soma += parteDecimal(valores[i])
            val t0 = tempos.getOrNull(inicio) ?: 0L
            val minutos = if (t0 > 0L && agora > t0) (agora - t0) / 60000.0 else 0.0
            Atual(valores[inicio], (valores.size - inicio - 1).coerceAtLeast(0), soma, minutos)
        }

        val validos = ciclos.filter { it.minutos > 0.0 }
        return Relatorio(
            atual = atual,
            ciclos = ciclos.takeLast(8).asReversed(),
            mediaSoma = validos.takeLast(30).takeIf { it.isNotEmpty() }?.map { it.somaDecimal }?.average(),
            mediaMinutos = validos.takeLast(30).takeIf { it.isNotEmpty() }?.map { it.minutos }?.average()
        )
    }

    fun formatar(relatorio: Relatorio): String {
        val sb = StringBuilder()
        sb.append("ROBÔ 4 • SOMA DECIMAL\n")
        val atual = relatorio.atual
        if (atual == null) {
            sb.append("Aguardando a primeira rosa 10x+ para iniciar o ciclo.\n")
        } else {
            sb.append(String.format(Locale.US, "INÍCIO %.2fx  •  %d rodadas\n", atual.rosaInicial, atual.rodadas))
            sb.append(String.format(Locale.US, "SOMA ATUAL: %.2f  •  TEMPO: %.1f min\n", atual.somaDecimal, atual.minutos))
            sb.append("A soma é apenas das casas decimais das rodadas após a rosa inicial.\n")
        }
        sb.append("\nÚLTIMOS CICLOS FECHADOS (rosa 10x+ até rosa 10x+)\n")
        if (relatorio.ciclos.isEmpty()) {
            sb.append("Ainda não há ciclos completos.\n")
        } else {
            relatorio.ciclos.forEachIndexed { index, ciclo ->
                sb.append(String.format(
                    Locale.US,
                    "%d) soma %.2f  •  %.1f min  •  %d rodadas\n",
                    index + 1, ciclo.somaDecimal, ciclo.minutos, ciclo.rodadas
                ))
            }
        }
        if (relatorio.mediaSoma != null && relatorio.mediaMinutos != null) {
            sb.append(String.format(
                Locale.US,
                "\nMÉDIA HISTÓRICA: soma %.2f  •  intervalo %.1f min",
                relatorio.mediaSoma, relatorio.mediaMinutos
            ))
        } else {
            sb.append("\nAguardando ciclos com horários válidos para calcular médias.")
        }
        sb.append("\nA soma não prevê horário nem garante a próxima rosa; serve para comparar o histórico.")
        return sb.toString()
    }

    private fun parteDecimal(valor: Double): Double = valor - kotlin.math.floor(valor)
}
