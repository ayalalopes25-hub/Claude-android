package com.ayalalopes.bitacorademo

import org.json.JSONObject

/** Una estrategia de la biblioteca: reglas para la IA y explicación para el usuario. */
data class Strategy(
    val id: String,
    val name: String,
    val summary: String,
    val rules: String,
    val market: String,
    val expiryCandles: Int,
    val evidence: String
)

/**
 * Biblioteca de estrategias del modo "Estrategias".
 * Las reglas son las definiciones habituales de cada patrón; las expiraciones sugeridas son una
 * regla práctica (no están probadas): la bitácora dice si funcionan.
 */
object Strategies {
    const val IDEAL_TF = "M5 o M15"

    val ALL = listOf(
        Strategy(
            id = "pinbar",
            name = "Pin Bar en soporte o resistencia (1 vela)",
            summary = "Una vela con una mecha larga que muestra que el precio fue rechazado en un nivel.",
            rules = "La ultima vela cerrada tiene una mecha larga (al menos 2/3 del rango total de la vela y " +
                "al menos 2 veces el cuerpo), cuerpo pequeno en el extremo opuesto y casi sin mecha del otro " +
                "lado. Debe formarse sobre un soporte o resistencia claro donde el precio ya rebotó antes. " +
                "Pin bar alcista (martillo): mecha larga hacia abajo sobre un soporte, direccion BUY. " +
                "Pin bar bajista (estrella fugaz): mecha larga hacia arriba sobre una resistencia, direccion SELL. " +
                "Sin un nivel claro, no vale.",
            market = "Mercados con niveles definidos, donde el precio ya rebotó antes en el mismo punto.",
            expiryCandles = 3,
            evidence = "Sola, la mecha es casi un 50/50 (martillo cerca de 60% y estrella fugaz cerca de 59% " +
                "en un estudio de Bulkowski sobre acciones, no sobre opciones binarias). El nivel es lo que le da valor."
        ),
        Strategy(
            id = "envolvente",
            name = "Envolvente a favor de la tendencia (2 velas)",
            summary = "Una vela cuyo cuerpo cubre por completo el de la anterior, justo cuando termina un retroceso.",
            rules = "La ultima vela cerrada tiene un cuerpo que cubre por completo el cuerpo de la vela " +
                "anterior y es de color contrario. Solo vale si va A FAVOR de la tendencia dominante tras un " +
                "retroceso corto: en tendencia alcista, una envolvente alcista despues de 1 a 3 velas bajistas " +
                "de retroceso (BUY); en tendencia bajista, una envolvente bajista despues de 1 a 3 velas " +
                "alcistas de retroceso (SELL). Una envolvente contra la tendencia no vale.",
            market = "Mercados con tendencia clara que hacen pausas o retrocesos cortos.",
            expiryCandles = 3,
            evidence = "La envolvente alcista rompe al alza cerca del 63% en el estudio de Bulkowski (modesto). " +
                "El contexto de tendencia es lo que la hace útil."
        ),
        Strategy(
            id = "estrella",
            name = "Estrella de la mañana / de la tarde (3 velas)",
            summary = "Tres velas que muestran el cansancio de un movimiento y el giro del precio.",
            rules = "ESTRELLA DE LA MANANA (BUY): despues de una caida, tres velas: 1) vela bajista grande, " +
                "2) vela pequena (cuerpo chico o doji) que abre mas abajo, 3) vela alcista grande que cierra " +
                "por encima de la mitad de la primera. ESTRELLA DE LA TARDE (SELL): lo inverso despues de una " +
                "subida. Debe aparecer sobre un soporte (manana) o una resistencia (tarde), o despues de un " +
                "movimiento claro y extendido.",
            market = "Después de un movimiento fuerte y extendido, o al llegar a un nivel importante.",
            expiryCandles = 3,
            evidence = "Está entre los patrones con mejores cifras del estudio de Bulkowski (estrella de la tarde " +
                "cerca de 72%), pero aparece pocas veces."
        ),
        Strategy(
            id = "bollinger",
            name = "Rebote en Bandas de Bollinger con RSI (rango lateral)",
            summary = "En un mercado sin tendencia, el precio se estira hasta la banda y vuelve hacia el centro.",
            rules = "SOLO EN RANGO LATERAL. Bandas de Bollinger (20, 2) y RSI de 14. Una vela anterior toca o " +
                "cierra fuera de la banda inferior con RSI menor o igual a 30, y la ultima vela cerrada vuelve a " +
                "cerrar dentro de la banda: direccion BUY. Lo inverso con la banda superior y RSI mayor o igual " +
                "a 70: direccion SELL. Solo vale si el precio esta lateral (bandas planas o contraidas). Si el " +
                "precio camina pegado a la banda con el RSI extremo, o las bandas se abren, es tendencia y NO se " +
                "opera. Requiere ver Bandas de Bollinger y RSI en el gráfico; si no se ven, responde ESPERAR e " +
                "indica que faltan los indicadores.",
            market = "Solo mercado lateral. En tendencia pierde seguido.",
            expiryCandles = 2,
            evidence = "Funciona solo en rango; en tendencia el precio camina por la banda y la señal falla. La " +
                "fuente que la describe vende indicadores y no da cifras de rendimiento."
        )
    )

    fun byId(id: String): Strategy? = ALL.firstOrNull { it.id == id }

    /** Convierte "M5", "5m", "H1", "15 min" a segundos; null si no se entiende. */
    fun candleSeconds(label: String): Int? {
        val t = label.trim().uppercase()
        Regex("^([SMHD])\\s?(\\d+)$").find(t)?.let {
            val n = it.groupValues[2].toIntOrNull() ?: return null
            val sec = when (it.groupValues[1]) {
                "S" -> n
                "M" -> n * 60
                "H" -> n * 3600
                else -> n * 86400
            }
            return if (sec > 0) sec else null
        }
        Regex("^(\\d+)\\s?(S|SEG|SEGUNDOS?|M|MIN|MINUTOS?|H|HORAS?)$").find(t)?.let {
            val n = it.groupValues[1].toIntOrNull() ?: return null
            val u = it.groupValues[2]
            val sec = when {
                u.startsWith("S") -> n
                u.startsWith("M") -> n * 60
                else -> n * 3600
            }
            return if (sec > 0) sec else null
        }
        return null
    }

    fun candleLabel(sec: Int): String = when {
        sec < 60 -> "S$sec"
        sec < 3600 -> "M${sec / 60}"
        else -> "H${sec / 3600}"
    }

    fun duration(sec: Int): String = when {
        sec < 60 -> "$sec s"
        sec < 3600 -> if (sec % 60 == 0) "${sec / 60} min" else "${sec / 60} min ${sec % 60} s"
        else -> {
            val h = sec / 3600
            val m = (sec % 3600) / 60
            if (m == 0) "$h h" else "$h h $m min"
        }
    }

    /** Ventana para entrar: el 10% de la vela, con mínimo de 5 segundos. */
    fun entryWindowSec(tfSec: Int): Int = maxOf(5, tfSec / 10)

    private fun promptRules(): String =
        ALL.joinToString("\n") { "- id " + it.id + " (" + it.name + "): " + it.rules }

    fun prompt(): String = """
Eres un analista de acción del precio. Recibes la captura de un gráfico de velas de cualquier activo (divisas, cripto u otro). Lee TODO el gráfico visible: la temporalidad de las velas (etiqueta como M1, M5, M15, H1), la tendencia, los soportes y resistencias donde el precio ya rebotó, las medias, las Bandas de Bollinger y el RSI si se ven, y las últimas velas. Compara el gráfico con estas estrategias y decide si alguna tiene su señal COMPLETA en la última vela cerrada:
${promptRules()}
Una señal es válida solo si se cumplen TODAS las condiciones de la estrategia; no fuerces coincidencias. Si hay una señal completa, el veredicto es OPERAR. Si una estrategia está cerca pero falta una condición, el veredicto es ESPERAR y debes decir cuál estrategia y qué falta. Si el gráfico está lateral sin niveles, es errático, o no hay nada cercano, el veredicto es EVITAR.
Responde SOLO con JSON: {"estrategia_id": "pinbar" o "envolvente" o "estrella" o "bollinger" o "ninguna", "veredicto": "OPERAR" o "ESPERAR" o "EVITAR", "direccion": "BUY" o "SELL" o "NINGUNA", "alcista": entero 0-100, "bajista": entero 0-100 (deben sumar 100), "temporalidad": "la que ves en el gráfico, por ejemplo M5, o no visible", "diagnostico": "máximo 2 líneas: qué condiciones se cumplen y cuáles faltan"}.
Son estimaciones subjetivas: nunca pongas más de 70 en un lado. Si la imagen no es un gráfico de velas legible, responde {"error": "motivo breve"}.
""".trim()

    /** Texto que se muestra al usuario con el resultado: estrategia, entrada, expiración y temporalidad. */
    fun detail(json: JSONObject, fallbackTfSec: Int): String {
        val id = json.optString("estrategia_id", "ninguna")
        val verdict = json.optString("veredicto", "ESPERAR").uppercase()
        val s = byId(id)
        val sb = StringBuilder()
        if (s != null) sb.append("Estrategia: ").append(s.name).append("\n")
        val diag = json.optString("diagnostico", "")
        if (diag.isNotEmpty()) sb.append(diag).append("\n")

        if (s != null && verdict == "OPERAR") {
            val seen = candleSeconds(json.optString("temporalidad", ""))
            val tf = seen ?: fallbackTfSec
            sb.append("Entrada: apenas abra la siguiente vela (máx. ")
                .append(duration(entryWindowSec(tf)))
                .append(" después). Si ya pasó, espera la próxima señal.\n")
            sb.append("Expiración sugerida: ").append(duration(tf * s.expiryCandles))
                .append(" (").append(s.expiryCandles).append(" velas de ").append(candleLabel(tf)).append(")\n")
            sb.append("Temporalidad ideal: ").append(IDEAL_TF)
            if (seen == null) sb.append(" (no se vio en el gráfico; usé tu ajuste: ").append(candleLabel(tf)).append(")")
            if (tf < 300) sb.append(" · Con velas tan pequeñas hay más ruido y la señal es menos fiable")
            sb.append("\n")
        } else if (s != null) {
            sb.append("Estrategia más cercana, todavía sin confirmar.\n")
        }
        sb.append("Estimación de la IA, no un cálculo")
        return sb.toString()
    }

    /** Guía explicativa para el usuario dentro de la app. */
    fun guide(): String {
        val sb = StringBuilder()
        sb.append("Cómo usarlo: pon el gráfico en velas de ").append(IDEAL_TF)
            .append(", toma la captura apenas cierre una vela y toca analizar. La IA lee todo el gráfico y ")
            .append("te dice si alguna estrategia se cumple, y si es así, cuándo entrar y a qué expiración.\n\n")
        ALL.forEachIndexed { i, s ->
            sb.append(i + 1).append(". ").append(s.name).append("\n")
            sb.append(s.summary).append("\n")
            sb.append("Cuándo sirve: ").append(s.market).append("\n")
            sb.append("Temporalidad ideal: ").append(IDEAL_TF).append("\n")
            sb.append("Entrada: apenas abra la siguiente vela.\n")
            sb.append("Expiración sugerida: ").append(s.expiryCandles).append(" velas (en M5 son ")
                .append(duration(300 * s.expiryCandles)).append(", en M15 son ")
                .append(duration(900 * s.expiryCandles)).append(").\n")
            sb.append("Fiabilidad: ").append(s.evidence).append("\n\n")
        }
        sb.append("Las expiraciones sugeridas son una regla práctica, no están probadas: la bitácora te dirá si funcionan.")
        return sb.toString()
    }
}
