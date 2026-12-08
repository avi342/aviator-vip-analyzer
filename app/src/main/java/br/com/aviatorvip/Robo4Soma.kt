package br.com.aviatorvip

import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor

/**
 * Robô 4 - radar experimental de aproximação da próxima rosa (10x+).
 *
 * A soma é usada como estimativa de minutos desde a rosa inicial.
 * Método A: soma as casas decimais somente das rodadas posteriores à rosa inicial.
 * Método B: inclui também a casa decimal da rosa inicial.
 * A rosa final NUNCA entra na soma: ela apenas confirma o resultado do teste.
 *
 * O histórico é avaliado em ciclos fechados com tolerância de +/- 1 minuto.
 * No ciclo aberto, as duas estimativas são atualizadas com os resultados já vistos.
 */
object Robo4Soma {
    private const val TOLERANCIA_MIN = 1.0

    data class Ciclo(
        val rosaInicial: Double,
        val rosaFinal: Double,
        val rodadas: Int,
        val somaSemRosa: Double,
        val somaComRosa: Double,
        val minutosReais: Double,
        val erroSemRosa: Double,
        val erroComRosa: Double,
        val acertoSemRosa: Boolean,
        val acertoComRosa: Boolean
    )

    data class Atual(
        val rosaInicial: Double,
        val rodadas: Int,
        val somaSemRosa: Double,
        val somaComRosa: Double,
        val minutosDecorridos: Double
    )

    data class Relatorio(
        val atual: Atual?,
        val ciclos: List<Ciclo>,
        val total: Int,
        val acertosSemRosa: Int,
        val acertosComRosa: Int
    )

    fun analisar(
        resultadosRecentes: List<Double>,
        temposRecentes: List<Long>,
        agora: Long = System.currentTimeMillis()
    ): Relatorio {
        // A tela mantém os resultados do mais novo para o mais antigo.
        val valores = resultadosRecentes.asReversed()
        val tempos = temposRecentes.asReversed()
        val rosas = valores.indices.filter { valores[it] >= 10.0 }
        val ciclos = mutableListOf<Ciclo>()

        for (p in 0 until rosas.size - 1) {
            val inicio = rosas[p]
            val fim = rosas[p + 1]
            val t0 = tempos.getOrNull(inicio) ?: 0L
            val t1 = tempos.getOrNull(fim) ?: 0L
            if (t0 <= 0L || t1 <= t0) continue

            // Somar apenas o que já teria sido conhecido antes da rosa final.
            var semRosa = 0.0
            for (i in inicio + 1 until fim) semRosa += parteDecimal(valores[i])
            val comRosa = semRosa + parteDecimal(valores[inicio])
            val minutos = (t1 - t0) / 60000.0
            val erroA = abs(semRosa - minutos)
            val erroB = abs(comRosa - minutos)

            ciclos += Ciclo(
                rosaInicial = valores[inicio],
                rosaFinal = valores[fim],
                rodadas = (fim - inicio - 1).coerceAtLeast(0),
                somaSemRosa = semRosa,
                somaComRosa = comRosa,
                minutosReais = minutos,
                erroSemRosa = erroA,
                erroComRosa = erroB,
                acertoSemRosa = erroA <= TOLERANCIA_MIN,
                acertoComRosa = erroB <= TOLERANCIA_MIN
            )
        }

        val atual = rosas.lastOrNull()?.let { inicio ->
            var semRosa = 0.0
            for (i in inicio + 1 until valores.size) semRosa += parteDecimal(valores[i])
            val comRosa = semRosa + parteDecimal(valores[inicio])
            val t0 = tempos.getOrNull(inicio) ?: 0L
            val tAtual = tempos.lastOrNull() ?: 0L
            val minutos = if (t0 > 0L && tAtual >= t0) (tAtual - t0) / 60000.0 else 0.0
            Atual(
                rosaInicial = valores[inicio],
                rodadas = (valores.size - inicio - 1).coerceAtLeast(0),
                somaSemRosa = semRosa,
                somaComRosa = comRosa,
                minutosDecorridos = minutos
            )
        }

        return Relatorio(
            atual = atual,
            ciclos = ciclos.takeLast(2).asReversed(),
            total = ciclos.size,
            acertosSemRosa = ciclos.count { it.acertoSemRosa },
            acertosComRosa = ciclos.count { it.acertoComRosa }
        )
    }

    fun formatar(r: Relatorio): String {
        val sb = StringBuilder()
        sb.append("ROBÔ 4 • RADAR DA PRÓXIMA ROSA 10x+\n")
        val a = r.atual
        if (a == null) {
            sb.append("AGUARDANDO ROSA 10x+ PARA INICIAR\n")
        } else {
            sb.append(String.format(Locale.US, "INÍCIO: %.2fx  •  %d rodadas\n", a.rosaInicial, a.rodadas))
            sb.append(String.format(Locale.US, "TEMPO DECORRIDO: %.1f min\n", a.minutosDecorridos))
            sb.append(String.format(Locale.US, "A • SEM ROSA INICIAL: %.2f min\n", a.somaSemRosa))
            sb.append(String.format(Locale.US, "B • COM ROSA INICIAL: %.2f min\n", a.somaComRosa))
            sb.append(statusJanela("A", a.somaSemRosa, a.minutosDecorridos))
            sb.append(statusJanela("B", a.somaComRosa, a.minutosDecorridos))
        }

        sb.append("\nDESEMPENHO HISTÓRICO • TOLERÂNCIA ±1 MIN\n")
        if (r.total == 0) {
            sb.append("Aguardando ciclos fechados com horários válidos.\n")
        } else {
            val pctA = 100.0 * r.acertosSemRosa / r.total
            val pctB = 100.0 * r.acertosComRosa / r.total
            sb.append(String.format(Locale.US, "A • SEM ROSA: %d/%d (%.0f%%)\n", r.acertosSemRosa, r.total, pctA))
            sb.append(String.format(Locale.US, "B • COM ROSA: %d/%d (%.0f%%)\n", r.acertosComRosa, r.total, pctB))
        }

        sb.append("\nÚLTIMOS 2 CICLOS • ROSA FINAL SÓ CONFIRMA\n")
        if (r.ciclos.isEmpty()) {
            sb.append("Ainda não há ciclos completos.\n")
        } else {
            r.ciclos.forEachIndexed { index, c ->
                sb.append(String.format(Locale.US, "%d) %.2fx → %.2fx • real %.1f min\n", index + 1, c.rosaInicial, c.rosaFinal, c.minutosReais))
                sb.append(String.format(Locale.US, "   A %.2f (%s) • B %.2f (%s)\n",
                    c.somaSemRosa, resultado(c.acertoSemRosa, c.erroSemRosa),
                    c.somaComRosa, resultado(c.acertoComRosa, c.erroComRosa)))
            }
        }
        sb.append("A soma não prevê resultado garantido; é um teste estatístico.")
        return sb.toString()
    }

    private fun statusJanela(nome: String, alvo: Double, decorrido: Double): String {
        val diferenca = alvo - decorrido
        return when {
            decorrido == 0.0 -> "$nome • aguardando horários válidos\n"
            abs(diferenca) <= TOLERANCIA_MIN -> String.format(Locale.US, "$nome • JANELA ±1 MIN ATIVA (alvo %.2f)\n", alvo)
            diferenca > TOLERANCIA_MIN -> String.format(Locale.US, "$nome • faltam %.1f min para a janela\n", diferenca - TOLERANCIA_MIN)
            else -> "$nome • janela estimada passou\n"
        }
    }

    private fun resultado(acerto: Boolean, erro: Double): String =
        String.format(Locale.US, "%s, erro %.1f min", if (acerto) "ACERTO" else "ERRO", erro)

    private fun parteDecimal(valor: Double): Double {
        // Preserva duas casas decimais do multiplicador.
        val centavos = kotlin.math.round(valor * 100.0).toLong()
        val inteiro = floor(valor).toLong()
        return (centavos - inteiro * 100L) / 100.0
    }
}
