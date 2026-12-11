package br.com.aviatorvip

import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Robô 4: soma os multiplicadores completos do primeiro 4x+ ao próximo 4x+,
 * incluindo as duas referências e todos os resultados entre elas.
 * Ao chegar à próxima referência, projeta o horário dela + a soma acumulada.
 */
object Robo4Soma {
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
        horariosRecentes: List<String> = emptyList(),
        agora: Long = System.currentTimeMillis()
    ): Relatorio {
        val valores = resultadosRecentes.asReversed()
        val tempos = temposRecentes.asReversed()
        val horas = horariosRecentes.asReversed()
        var iniciou = false
        var base = 0.0
        var soma = BigDecimal.ZERO
        var rodadas = 0
        var ultimo: Atual? = null

        for (i in valores.indices) {
            val valor = valores[i]
            if (!valor.isFinite() || valor < 0.0) continue
            if (valor >= 4.0) {
                if (iniciou) {
                    // Inclui também o multiplicador da referência final.
                    soma = soma.add(BigDecimal.valueOf(valor))
                    val instante = tempos.getOrNull(i)?.takeIf { it > 0L }
                        ?: parseHorarioLocal(horas.getOrNull(i), agora)
                    val baseTexto = if (instante > 0L) formatarHorario(instante) else "--:--:--"
                    val projetado = if (instante > 0L) {
                        formatarHorario(instante + soma.multiply(BigDecimal("60000")).toLong())
                    } else "--:--:--"
                    ultimo = Atual(base, valor, rodadas, soma.toDouble(), baseTexto, projetado)
                }
                iniciou = true
                base = valor
                // A soma começa incluindo a primeira referência 4x+.
                soma = BigDecimal.valueOf(valor)
                rodadas = 0
            } else if (iniciou) {
                soma = soma.add(BigDecimal.valueOf(valor))
                rodadas++
            }
        }
        return Relatorio(ultimo)
    }

    private fun parseHorarioLocal(horario: String?, agora: Long): Long {
        if (horario.isNullOrBlank() || horario == "--:--:--") return 0L
        return try {
            val parsed = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).apply { isLenient = false }.parse(horario)
                ?: return 0L
            val hora = Calendar.getInstance().apply { timeInMillis = agora }
            val parte = Calendar.getInstance().apply { time = parsed }
            hora.set(Calendar.HOUR_OF_DAY, parte.get(Calendar.HOUR_OF_DAY))
            hora.set(Calendar.MINUTE, parte.get(Calendar.MINUTE))
            hora.set(Calendar.SECOND, parte.get(Calendar.SECOND))
            hora.set(Calendar.MILLISECOND, 0)
            hora.timeInMillis
        } catch (_: Exception) { 0L }
    }

    private fun formatarHorario(instante: Long): String =
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(instante))

    fun formatar(relatorio: Relatorio): String {
        val ciclo = relatorio.ultimoCicloFechado
            ?: return "ROBÔ 4 • SOMA 4x+\nAGUARDANDO PRÓXIMO 4x+"
        return buildString {
            append("ROBÔ 4 • SOMA 4x+\n")
            append(String.format(Locale.US, "%.2fx → %.2fx  •  %d RODADAS\n", ciclo.base, ciclo.referenciaFinal, ciclo.rodadas))
            append(String.format(Locale.US, "SOMA COMPLETA: %.2f MIN  •  BASE: %s\n", ciclo.somaMinutos, ciclo.horarioReferencia))
            append("HORÁRIO PROJETADO: ${ciclo.horarioProjetado}")
        }
    }
}
