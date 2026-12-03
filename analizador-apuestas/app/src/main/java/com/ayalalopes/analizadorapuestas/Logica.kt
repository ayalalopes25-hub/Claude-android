package com.ayalalopes.analizadorapuestas

import kotlin.math.abs
import kotlin.math.sqrt

data class Apuesta(
    val id: Int,
    val fecha: String,
    val partido: String,
    val cuota: Double,
    val prob: Double,      // % estimado por el usuario
    val stake: Double,
    val resultado: String  // "", "G" o "P"
)

/** Probabilidad (%) necesaria para no perder dinero con esa cuota. */
fun probMinima(cuota: Double) = 100.0 / cuota

/** Valor esperado por unidad apostada: (prob * cuota) - 1. */
fun valorEsperado(probPct: Double, cuota: Double) = probPct / 100.0 * cuota - 1.0

data class Resumen(
    val n: Int,
    val acierto: Double,
    val minimaMedia: Double,
    val probEstimadaMedia: Double,
    val beneficio: Double,
    val roi: Double,
    val pValor: Double
)

fun resumir(apuestas: List<Apuesta>): Resumen? {
    val r = apuestas.filter { it.resultado == "G" || it.resultado == "P" }
    val n = r.size
    if (n == 0) return null
    val ganadas = r.count { it.resultado == "G" }
    val minimaMedia = r.sumOf { 1.0 / it.cuota } / n
    val estMedia = r.sumOf { it.prob } / n / 100.0
    val apostado = r.sumOf { it.stake }
    val beneficio = r.sumOf { if (it.resultado == "G") it.stake * (it.cuota - 1) else -it.stake }
    val varianza = r.sumOf { (1 / it.cuota) * (1 - 1 / it.cuota) }
    val z = if (varianza > 0) (ganadas - minimaMedia * n) / sqrt(varianza) else 0.0
    return Resumen(
        n, ganadas.toDouble() / n, minimaMedia, estMedia, beneficio,
        if (apostado > 0) beneficio / apostado else 0.0, pBilateral(z)
    )
}

/** p-valor bilateral normal; erfc de Abramowitz-Stegun (sin dependencias). */
private fun pBilateral(z: Double): Double {
    val x = abs(z) / sqrt(2.0)
    val t = 1.0 / (1.0 + 0.3275911 * x)
    val poly = t * (0.254829592 + t * (-0.284496736 + t * (1.421413741 + t * (-1.453152027 + t * 1.061405429))))
    return poly * Math.exp(-x * x)
}
