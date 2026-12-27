package com.ayalalopes.bitacorademo

/**
 * Modo LOCAL: lee las velas verdes y rojas de la captura y aplica reglas fijas.
 * Sin API, sin clave y sin Internet. No usa clases de Android para poder probarlo aparte.
 */
object Local {
    data class Candle(
        val x: Int, val width: Int, val green: Boolean,
        val high: Int, val bodyTop: Int, val bodyBottom: Int, val low: Int
    ) {
        val range get() = maxOf(1, low - high)
        val body get() = maxOf(1, bodyBottom - bodyTop)
        val upper get() = bodyTop - high
        val lower get() = low - bodyBottom
        /** Centro del cuerpo con el eje hacia arriba (mayor = precio más alto). */
        val mid get() = -(bodyTop + bodyBottom) / 2.0
    }

    data class Result(val verdict: String, val dir: String, val pattern: String, val detail: String, val up: Int = 50)

    private fun colorOf(p: Int): Int {
        val r = (p shr 16) and 255
        val g = (p shr 8) and 255
        val b = p and 255
        val max = maxOf(r, g, b)
        val d = max - minOf(r, g, b)
        if (max < 90 || d * 100 < max * 45) return 0
        val hue = when (max) {
            r -> (60 * (g - b) / d + 360) % 360
            g -> 60 * (b - r) / d + 120
            else -> 60 * (r - g) / d + 240
        }
        return if (hue in 90..185) 1 else if (hue <= 20 || hue >= 340) 2 else 0
    }

    /** Busca las velas en píxeles ARGB. Devuelve la fila de velas de izquierda a derecha. */
    fun findCandles(px: IntArray, w: Int, h: Int): List<Candle> {
        val mask = ByteArray(w * h) { colorOf(px[it]).toByte() }
        val found = ArrayList<Candle>()
        val stack = IntArray(w * h)
        for (start in mask.indices) {
            val color = mask[start].toInt()
            if (color == 0) continue
            var n = 0
            stack[n++] = start
            mask[start] = 0
            val rows = HashMap<Int, IntArray>() // fila -> [izquierda, derecha]
            while (n > 0) {
                val i = stack[--n]
                val x = i % w
                val y = i / w
                val row = rows.getOrPut(y) { intArrayOf(x, x) }
                if (x < row[0]) row[0] = x
                if (x > row[1]) row[1] = x
                for (dy in -1..1) for (dx in -1..1) {
                    val nx = x + dx
                    val ny = y + dy
                    if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue
                    val j = ny * w + nx
                    if (mask[j].toInt() == color) {
                        mask[j] = 0
                        stack[n++] = j
                    }
                }
            }
            val width = rows.values.maxOf { it[1] - it[0] + 1 }
            val top = rows.keys.minOrNull()!!
            val bottom = rows.keys.maxOrNull()!!
            if (width < 5 || bottom - top < 2) continue
            val wide = rows.filter { it.value[1] - it.value[0] + 1 >= width * 0.6 }
            val bodyTop = wide.keys.minOrNull()!!
            val widest = wide.values.first()
            found.add(
                Candle(
                    (widest[0] + widest[1]) / 2, width, color == 1,
                    top, bodyTop, wide.keys.maxOrNull()!! + 1, bottom + 1
                )
            )
        }
        if (found.size < 3) return emptyList()
        // Las velas comparten ancho; botones y etiquetas quedan fuera.
        val usual = found.map { c -> found.count { similar(it.width, c.width) } to c.width }
            .maxByOrNull { it.first }!!.second
        val same = found.filter { similar(it.width, usual) }.sortedBy { it.x }
        // Se queda con la fila continua más larga (velas sin grandes huecos).
        val groups = ArrayList<MutableList<Candle>>()
        for (c in same) {
            val last = groups.lastOrNull()
            if (last != null && c.x - last.last().x <= usual * 4) last.add(c)
            else groups.add(mutableListOf(c))
        }
        return groups.maxByOrNull { it.size }.orEmpty()
    }

    private fun similar(a: Int, b: Int) = a >= b * 0.75 && a <= b * 1.33

    /**
     * [all] incluye la vela en formación (la última), que no se evalúa.
     * [hourColombia] es la hora en Colombia (0-23).
     */
    fun decide(all: List<Candle>, hourColombia: Int): Result =
        rules(all, hourColombia).copy(up = upScore(all))

    /**
     * Puntaje de compra de 30 a 70 (venta = 100 - compra), siempre disponible.
     * Resume hacia dónde apuntan las velas; no es la probabilidad de ganar.
     */
    private fun upScore(all: List<Candle>): Int {
        if (all.size < 9) return 50
        val closed = all.dropLast(1)
        val c = closed.last()
        val recent = closed.takeLast(10)
        val net = recent.last().mid - recent.first().mid
        val path = recent.zipWithNext { a, b -> Math.abs(b.mid - a.mid) }.sum()
        val trend = if (path > 0) net / path else 0.0 // -1 a 1
        val last3 = closed.takeLast(3)
        val push = last3.sumOf { if (it.green) it.body else -it.body }.toDouble() / last3.sumOf { it.range }
        val wick = (c.lower - c.upper).toDouble() / c.range // rechazo abajo favorece compra
        return Math.round(50 + trend * 10 + push * 6 + wick * 4).toInt().coerceIn(30, 70)
    }

    private fun rules(all: List<Candle>, hourColombia: Int): Result {
        if (all.size < 9) return Result("ESPERAR", "", "Pocas velas", "Deja al menos 10 velas visibles.")
        val closed = all.dropLast(1)
        val c = closed.last()
        val recent = closed.takeLast(10)

        val net = recent.last().mid - recent.first().mid
        val path = recent.zipWithNext { a, b -> Math.abs(b.mid - a.mid) }.sum()
        val avgBody = recent.map { it.body }.average()
        val trend = if (path > 0 && Math.abs(net) / path >= 0.5 && Math.abs(net) >= avgBody * 1.5) {
            if (net > 0) "BUY" else "SELL"
        } else ""
        val trendName = when (trend) { "BUY" -> "alcista"; "SELL" -> "bajista"; else -> "sin dirección" }

        val body = c.body.toDouble() / c.range
        val long = c.body * 2
        val pattern: String
        val signal: String
        when {
            body <= 0.10 -> { pattern = "Doji (duda)"; signal = "" }
            c.lower >= long && c.upper <= c.body -> { pattern = "Martillo"; signal = "BUY" }
            c.upper >= long && c.lower <= c.body -> { pattern = "Estrella fugaz"; signal = "SELL" }
            c.upper + c.lower > long -> { pattern = "Mecha gigante"; signal = "" }
            body >= 0.70 -> {
                pattern = if (c.green) "Marubozu verde" else "Marubozu rojo"
                signal = if (c.green) "BUY" else "SELL"
            }
            else -> { pattern = "Vela sin patrón"; signal = "" }
        }

        if (pattern == "Mecha gigante") return Result("EVITAR", "", pattern, "Cambia de par.")
        if (hourColombia >= 23 || hourColombia < 2)
            return Result("EVITAR", "", pattern, "Horario 11pm-2am (Colombia): no operar.")
        if (trend.isEmpty()) return Result("EVITAR", "", pattern, "Serrucho o sin dirección.")
        if (signal.isEmpty()) return Result("ESPERAR", "", pattern, "Tendencia $trendName, sin señal en la vela.")
        if (signal != trend) return Result("ESPERAR", "", pattern, "Va contra la tendencia $trendName.")

        val before = closed.dropLast(5).takeLast(20).map { it.range }.average()
        val bigCandles = closed.takeLast(5).map { it.range }.average() >= before * 0.9
        val goodHour = hourColombia in 8..10 || hourColombia in 13..15
        // Dirección y mecha ya se cumplen aquí; falta al menos una de las otras dos.
        if (!bigCandles && !goodHour)
            return Result("ESPERAR", "", pattern, "Velas chiquitas y fuera de hora clave.")
        val points = 2 + (if (bigCandles) 1 else 0) + (if (goodHour) 1 else 0)
        return Result("OPERAR", signal, pattern, "Tendencia $trendName · $points de 4 filtros. Revisa noticias.")
    }
}
