package br.com.aviatorvip

import java.util.Locale
import java.math.BigDecimal
import kotlin.math.abs

/**
 * Robô 5 independente: trata multiplicadores >= 4x como referência rosa.
 * A soma decimal A exclui a referência inicial; B inclui sua parte decimal.
 * A próxima referência >=4x apenas fecha o ciclo e nunca entra na soma.
 */
object Robo5Soma {
    private const val TOLERANCIA_MIN = 1.0

    data class Ciclo(
        val inicio: Double,
        val fim: Double,
        val casas: Int,
        val somaA: Double,
        val somaB: Double,
        val minutosReais: Double,
        val acertoA: Boolean,
        val acertoB: Boolean,
        val abaixoA: Int,
        val totalA: Int,
        val abaixoB: Int,
        val totalB: Int
    )

    data class Atual(
        val base: Double,
        val casas: Int,
        val somaA: Double,
        val somaB: Double,
        val minutos: Double
    )

    data class Relatorio(
        val atual: Atual?,
        val ciclos: Int,
        val acertosA: Int,
        val acertosB: Int,
        val abaixoA: Int,
        val totalA: Int,
        val abaixoB: Int,
        val totalB: Int
    )

    fun analisar(resultadosRecentes: List<Double>, temposRecentes: List<Long>, agora: Long = System.currentTimeMillis()): Relatorio {
        val valores = resultadosRecentes.asReversed()
        val tempos = temposRecentes.asReversed()
        val referencias = valores.indices.filter { valores[it] >= 4.0 }
        var acertosA = 0
        var acertosB = 0
        var ciclosValidos = 0
        var abaixoA = 0
        var totalA = 0
        var abaixoB = 0
        var totalB = 0

        fun somarDecimais(inicio: Int, fim: Int): Pair<Double, Double> {
            // A referência final é excluída da soma: ela apenas valida o ciclo.
            var somaA = BigDecimal.ZERO
            for (i in inicio + 1 until fim) {
                somaA = somaA.add(parteDecimalExata(valores[i]))
            }
            val somaB = somaA.add(parteDecimalExata(valores[inicio]))
            return somaA.toDouble() to somaB.toDouble()
        }

        fun contarJanela(inicio: Int, fim: Int, alvoMin: Double): Pair<Int, Int> {
            val t0 = tempos.getOrNull(inicio) ?: return 0 to 0
            if (t0 <= 0L) return 0 to 0
            val primeiro = t0 + (maxOf(0.0, alvoMin - TOLERANCIA_MIN) * 60000.0).toLong()
            val ultimo = t0 + ((alvoMin + TOLERANCIA_MIN) * 60000.0).toLong()
            var baixos = 0
            var total = 0
            for (i in inicio + 1..fim) {
                val t = tempos.getOrNull(i) ?: continue
                if (t in primeiro..ultimo) {
                    total++
                    if (valores[i] < 2.0) baixos++
                }
            }
            return baixos to total
        }

        for (p in 0 until referencias.size - 1) {
            val inicio = referencias[p]
            val fim = referencias[p + 1]
            val t0 = tempos.getOrNull(inicio) ?: 0L
            val t1 = tempos.getOrNull(fim) ?: 0L
            if (t0 <= 0L || t1 <= t0) continue
            val (a, b) = somarDecimais(inicio, fim)
            val real = (t1 - t0) / 60000.0
            ciclosValidos++
            if (abs(a - real) <= TOLERANCIA_MIN) acertosA++
            if (abs(b - real) <= TOLERANCIA_MIN) acertosB++
            val janelaA = contarJanela(inicio, fim, a)
            val janelaB = contarJanela(inicio, fim, b)
            abaixoA += janelaA.first
            totalA += janelaA.second
            abaixoB += janelaB.first
            totalB += janelaB.second
        }

        val atual = referencias.lastOrNull()?.let { inicio ->
            val t0 = tempos.getOrNull(inicio) ?: 0L
            val (a, b) = somarDecimais(inicio, valores.size)
            val minutos = if (t0 > 0L && agora >= t0) (agora - t0) / 60000.0 else 0.0
            Atual(valores[inicio], (valores.size - inicio - 1).coerceAtLeast(0), a, b, minutos)
        }

        // Acrescenta observações da janela atual, sem duplicar as do histórico fechado.
        if (atual != null) {
            val inicio = referencias.last()
            fun janelaAtual(alvo: Double): Pair<Int, Int> {
                val t0 = tempos.getOrNull(inicio) ?: return 0 to 0
                if (t0 <= 0L) return 0 to 0
                val primeiro = t0 + (maxOf(0.0, alvo - TOLERANCIA_MIN) * 60000.0).toLong()
                val ultimo = minOf(agora, t0 + ((alvo + TOLERANCIA_MIN) * 60000.0).toLong())
                if (ultimo < primeiro) return 0 to 0
                var baixos = 0
                var total = 0
                for (i in inicio + 1 until valores.size) {
                    val t = tempos.getOrNull(i) ?: continue
                    if (t in primeiro..ultimo) {
                        total++
                        if (valores[i] < 2.0) baixos++
                    }
                }
                return baixos to total
            }
            val jaFechadosA = abaixoA to totalA
            val jaFechadosB = abaixoB to totalB
            val atualA = janelaAtual(atual.somaA)
            val atualB = janelaAtual(atual.somaB)
            abaixoA = jaFechadosA.first + atualA.first
            totalA = jaFechadosA.second + atualA.second
            abaixoB = jaFechadosB.first + atualB.first
            totalB = jaFechadosB.second + atualB.second
        }

        return Relatorio(atual, ciclosValidos, acertosA, acertosB, abaixoA, totalA, abaixoB, totalB)
    }

    fun formatar(r: Relatorio): String {
        val a = r.atual ?: return "ROBÔ 5 • RADAR 4x+\nAGUARDANDO REFERÊNCIA 4x+"
        val ativaA = abs(a.somaA - a.minutos) <= TOLERANCIA_MIN
        val ativaB = abs(a.somaB - a.minutos) <= TOLERANCIA_MIN
        val status = when {
            ativaA && ativaB -> "JANELA ATIVA • A + B"
            ativaA -> "JANELA ATIVA • A"
            ativaB -> "JANELA ATIVA • B"
            else -> "AGUARDANDO JANELA"
        }
        val pctA = if (r.ciclos > 0) 100.0 * r.acertosA / r.ciclos else 0.0
        val pctB = if (r.ciclos > 0) 100.0 * r.acertosB / r.ciclos else 0.0
        val melhor = when {
            r.ciclos == 0 -> "SEM HISTÓRICO"
            pctA > pctB -> "MELHOR: A"
            pctB > pctA -> "MELHOR: B"
            else -> "EMPATE: A / B"
        }
        val baixoA = if (r.totalA > 0) 100.0 * r.abaixoA / r.totalA else 0.0
        val baixoB = if (r.totalB > 0) 100.0 * r.abaixoB / r.totalB else 0.0
        return buildString {
            append("ROBÔ 5 • RADAR 4x+\n")
            append(String.format(Locale.US, "BASE %.2fx   •   TEMPO %.1f MIN   •   CASAS %d\n", a.base, a.minutos, a.casas))
            append(String.format(Locale.US, "SOMA A  %.2f MIN   •   %d%% (%d/%d)\n", a.somaA, pctA.toInt(), r.acertosA, r.ciclos))
            append(String.format(Locale.US, "SOMA B  %.2f MIN   •   %d%% (%d/%d)\n", a.somaB, pctB.toInt(), r.acertosB, r.ciclos))
            append("$status   •   $melhor\n")
            append(String.format(Locale.US, "< 2x NA JANELA   A %.1f%% (%d/%d)   •   B %.1f%% (%d/%d)",
                baixoA, r.abaixoA, r.totalA, baixoB, r.abaixoB, r.totalB))
        }
    }

    private fun parteDecimalExata(valor: Double): BigDecimal {
        if (!valor.isFinite()) return BigDecimal.ZERO
        return BigDecimal.valueOf(valor).remainder(BigDecimal.ONE).abs()
    }
}
