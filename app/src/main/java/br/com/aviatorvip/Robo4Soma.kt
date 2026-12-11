package br.com.aviatorvip

import java.util.Locale
import java.math.BigDecimal
import kotlin.math.abs

/**
 * Robô 4 - radar experimental de aproximação da próxima rosa (6x+).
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
        val rosas = valores.indices.filter { valores[it] >= 6.0 }
        val ciclos = mutableListOf<Ciclo>()

        for (p in 0 until rosas.size - 1) {
            val inicio = rosas[p]
            val fim = rosas[p + 1]
            val t0 = tempos.getOrNull(inicio) ?: 0L
            val t1 = tempos.getOrNull(fim) ?: 0L
            if (t0 <= 0L || t1 <= t0) continue

            // A soma usa apenas rodadas conhecidas antes da rosa que fecha o ciclo.
            val somaAExata = somarPartesDecimais(valores, inicio + 1, fim)
            val somaBExata = somaAExata.add(parteDecimalExata(valores[inicio]))
            val somaA = somaAExata.toDouble()
            val somaB = somaBExata.toDouble()
            val minutos = (t1 - t0) / 60000.0
            val erroA = abs(somaA - minutos)
            val erroB = abs(somaB - minutos)

            ciclos += Ciclo(
                rosaInicial = valores[inicio],
                rosaFinal = valores[fim],
                rodadas = (fim - inicio - 1).coerceAtLeast(0),
                somaSemRosa = somaA,
                somaComRosa = somaB,
                minutosReais = minutos,
                erroSemRosa = erroA,
                erroComRosa = erroB,
                acertoSemRosa = erroA <= TOLERANCIA_MIN,
                acertoComRosa = erroB <= TOLERANCIA_MIN
            )
        }

        val atual = rosas.lastOrNull()?.let { inicio ->
            val somaAExata = somarPartesDecimais(valores, inicio + 1, valores.size)
            val somaBExata = somaAExata.add(parteDecimalExata(valores[inicio]))
            val somaA = somaAExata.toDouble()
            val somaB = somaBExata.toDouble()
            val t0 = tempos.getOrNull(inicio) ?: 0L
            val minutos = if (t0 > 0L && agora >= t0) (agora - t0) / 60000.0 else 0.0
            Atual(
                rosaInicial = valores[inicio],
                rodadas = (valores.size - inicio - 1).coerceAtLeast(0),
                somaSemRosa = somaA,
                somaComRosa = somaB,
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
        val a = r.atual ?: return "ROBÔ 4 • RADAR 6x+\nAGUARDANDO ROSA 6x+"
        val ativaA = abs(a.somaSemRosa - a.minutosDecorridos) <= TOLERANCIA_MIN
        val ativaB = abs(a.somaComRosa - a.minutosDecorridos) <= TOLERANCIA_MIN
        val status = when {
            ativaA && ativaB -> "JANELA ATIVA • A + B"
            ativaA -> "JANELA ATIVA • A"
            ativaB -> "JANELA ATIVA • B"
            else -> "FORA DA JANELA"
        }
        val pctA = if (r.total > 0) 100.0 * r.acertosSemRosa / r.total else 0.0
        val pctB = if (r.total > 0) 100.0 * r.acertosComRosa / r.total else 0.0
        val melhor = when {
            r.total == 0 -> "SEM HISTÓRICO"
            pctA > pctB -> "MELHOR: A"
            pctB > pctA -> "MELHOR: B"
            else -> "EMPATE: A / B"
        }
        return buildString {
            append("ROBÔ 4 • RADAR 6x+\n")
            append(String.format(Locale.US, "BASE %.2fx   •   TEMPO %.1f MIN   •   CASAS %d\n",
                a.rosaInicial, a.minutosDecorridos, a.rodadas))
            append(String.format(Locale.US, "SOMA A  %.2f MIN   •   %d%% (%d/%d)\n",
                a.somaSemRosa, pctA.toInt(), r.acertosSemRosa, r.total))
            append(String.format(Locale.US, "SOMA B  %.2f MIN   •   %d%% (%d/%d)\n",
                a.somaComRosa, pctB.toInt(), r.acertosComRosa, r.total))
            append("$status   •   $melhor")
        }
    }

    private fun somarPartesDecimais(valores: List<Double>, inicio: Int, fimExclusivo: Int): BigDecimal {
        var soma = BigDecimal.ZERO
        for (i in inicio until fimExclusivo) {
            soma = soma.add(parteDecimalExata(valores[i]))
        }
        return soma
    }

    private fun parteDecimalExata(valor: Double): BigDecimal {
        if (!valor.isFinite()) return BigDecimal.ZERO
        return BigDecimal.valueOf(valor).remainder(BigDecimal.ONE).abs()
    }
}
