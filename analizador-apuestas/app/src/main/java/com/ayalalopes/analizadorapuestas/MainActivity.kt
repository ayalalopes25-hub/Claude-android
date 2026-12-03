package com.ayalalopes.analizadorapuestas

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private val verde = Color.rgb(27, 128, 60)
    private val rojo = Color.rgb(198, 40, 40)
    private lateinit var contenido: LinearLayout
    private var pestana = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val raiz = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val barra = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("Analizar", "Registro", "Resumen").forEachIndexed { i, t ->
            barra.addView(Button(this).apply {
                text = t
                setOnClickListener { pestana = i; dibujar() }
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        raiz.addView(barra)

        contenido = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(24))
        }
        raiz.addView(ScrollView(this).apply { addView(contenido) })
        setContentView(raiz)
        dibujar()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun dibujar() {
        contenido.removeAllViews()
        when (pestana) {
            0 -> vistaAnalizar()
            1 -> vistaRegistro()
            else -> vistaResumen()
        }
    }

    private fun texto(t: String, size: Float = 15f, color: Int = Color.DKGRAY, negrita: Boolean = false) =
        TextView(this).apply {
            text = t
            textSize = size
            setTextColor(color)
            if (negrita) setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(4), 0, dp(4))
        }

    private fun campo(pista: String, numerico: Boolean) = EditText(this).apply {
        hint = pista
        inputType = if (numerico) InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        else InputType.TYPE_CLASS_TEXT
    }

    private fun num(e: EditText) = e.text.toString().replace(',', '.').toDoubleOrNull()

    // ---------------- Analizar ----------------
    private fun vistaAnalizar() {
        contenido.addView(texto("Calculadora de valor", 20f, negrita = true))
        val partido = campo("Partido (opcional)", false)
        val cuota = campo("Cuota (ej. 2.10)", true)
        val prob = campo("Tu probabilidad estimada en % (ej. 55)", true)
        val salida = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val btn = Button(this).apply {
            text = "Analizar"
            setOnClickListener {
                salida.removeAllViews()
                val c = num(cuota)
                val p = num(prob)
                if (c == null || p == null || c <= 1.0 || p <= 0 || p >= 100) {
                    salida.addView(texto("Cuota debe ser > 1 y probabilidad entre 0 y 100.", color = rojo))
                    return@setOnClickListener
                }
                val ev = valorEsperado(p, c)
                val color = if (ev > 0) verde else rojo
                val etiqueta = partido.text.toString().ifBlank { "Apuesta" }
                salida.addView(texto(etiqueta, 17f, negrita = true))
                salida.addView(texto(if (ev > 0) "VALOR POSITIVO" else "NO RENTABLE", 22f, color, true))
                salida.addView(texto("Tu probabilidad: %.1f%%".format(p), color = color))
                salida.addView(texto("Probabilidad mínima para no perder: %.1f%%".format(probMinima(c))))
                salida.addView(texto("EV por unidad apostada: %+.1f%%".format(ev * 100), color = color))
                salida.addView(texto("Tu probabilidad es una estimación. Solo vale si tu historial real la respalda (pestaña Resumen).", 13f))
            }
        }
        contenido.addView(partido); contenido.addView(cuota); contenido.addView(prob)
        contenido.addView(btn); contenido.addView(salida)
    }

    // ---------------- Registro ----------------
    private fun vistaRegistro() {
        contenido.addView(texto("Nueva apuesta", 20f, negrita = true))
        val partido = campo("Partido", false)
        val cuota = campo("Cuota", true)
        val prob = campo("Tu probabilidad estimada (%)", true)
        val stake = campo("Monto apostado (por defecto 1)", true)
        contenido.addView(partido); contenido.addView(cuota); contenido.addView(prob); contenido.addView(stake)
        contenido.addView(Button(this).apply {
            text = "Guardar apuesta"
            setOnClickListener {
                val c = num(cuota)
                val p = num(prob)
                val nombre = partido.text.toString().trim()
                if (nombre.isEmpty() || c == null || p == null || c <= 1.0 || p <= 0 || p >= 100) {
                    AlertDialog.Builder(this@MainActivity)
                        .setMessage("Completa partido, cuota (>1) y probabilidad (0-100).")
                        .setPositiveButton("OK", null).show()
                    return@setOnClickListener
                }
                val lista = leer().toMutableList()
                val id = (lista.maxOfOrNull { it.id } ?: 0) + 1
                val hoy = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                lista.add(Apuesta(id, hoy, nombre, c, p, num(stake) ?: 1.0, ""))
                guardar(lista)
                dibujar()
            }
        })

        contenido.addView(texto("Historial (toca una apuesta pendiente para cerrarla)", 16f, negrita = true))
        val lista = leer().reversed()
        if (lista.isEmpty()) contenido.addView(texto("Sin apuestas todavía."))
        lista.forEach { a ->
            val estado = when (a.resultado) { "G" -> "GANADA"; "P" -> "PERDIDA"; else -> "PENDIENTE" }
            val color = when (a.resultado) { "G" -> verde; "P" -> rojo; else -> Color.GRAY }
            val fila = texto(
                "#${a.id} ${a.partido}\ncuota %.2f | prob %.0f%% | monto %.2f | $estado".format(a.cuota, a.prob, a.stake),
                color = color
            )
            fila.setPadding(0, dp(8), 0, dp(8))
            fila.setOnClickListener { opciones(a) }
            contenido.addView(fila)
        }
    }

    private fun opciones(a: Apuesta) {
        AlertDialog.Builder(this)
            .setTitle("#${a.id} ${a.partido}")
            .setItems(arrayOf("Ganada", "Perdida", "Pendiente", "Borrar")) { _, i ->
                val lista = leer().toMutableList()
                val idx = lista.indexOfFirst { it.id == a.id }
                if (idx >= 0) {
                    when (i) {
                        0 -> lista[idx] = a.copy(resultado = "G")
                        1 -> lista[idx] = a.copy(resultado = "P")
                        2 -> lista[idx] = a.copy(resultado = "")
                        else -> lista.removeAt(idx)
                    }
                    guardar(lista)
                    dibujar()
                }
            }.show()
    }

    // ---------------- Resumen ----------------
    private fun vistaResumen() {
        contenido.addView(texto("Rendimiento real", 20f, negrita = true))
        val r = resumir(leer())
        if (r == null) {
            contenido.addView(texto("Aún no hay apuestas resueltas. Registra apuestas y márcalas como ganadas o perdidas."))
            return
        }
        val col = if (r.beneficio > 0) verde else rojo
        contenido.addView(texto("Apuestas resueltas: ${r.n}"))
        contenido.addView(texto("Acierto real: %.1f%%".format(r.acierto * 100)))
        contenido.addView(texto("Acierto necesario (equilibrio): %.1f%%".format(r.minimaMedia * 100)))
        contenido.addView(texto("Tu prob. estimada media: %.1f%% (sobreestimas si supera tu acierto real)".format(r.probEstimadaMedia * 100)))
        contenido.addView(texto("Beneficio: %+.2f".format(r.beneficio), 20f, col, true))
        contenido.addView(texto("ROI: %+.1f%%".format(r.roi * 100), 18f, col, true))
        contenido.addView(texto("p-valor (¿mejor que el equilibrio?): %.3f".format(r.pValor)))
        val (msg, c) = when {
            r.n < 100 -> "Muestra pequeña (${r.n}). Con menos de ~100-200 apuestas el resultado es ruido, no conclusión." to Color.rgb(160, 110, 0)
            r.pValor < 0.05 && r.acierto > r.minimaMedia -> "Hay evidencia estadística de ventaja. Mantén el registro." to verde
            else -> "No hay evidencia de ventaja sobre el punto de equilibrio." to rojo
        }
        contenido.addView(texto(msg, 15f, c, true))
    }

    // ---------------- Almacenamiento ----------------
    private fun leer(): List<Apuesta> {
        val raw = getSharedPreferences("apuestas", MODE_PRIVATE).getString("lista", "[]") ?: "[]"
        val arr = JSONArray(raw)
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Apuesta(
                o.getInt("id"), o.getString("fecha"), o.getString("partido"),
                o.getDouble("cuota"), o.getDouble("prob"), o.getDouble("stake"), o.getString("resultado")
            )
        }
    }

    private fun guardar(lista: List<Apuesta>) {
        val arr = JSONArray()
        lista.forEach {
            arr.put(JSONObject().apply {
                put("id", it.id); put("fecha", it.fecha); put("partido", it.partido)
                put("cuota", it.cuota); put("prob", it.prob); put("stake", it.stake)
                put("resultado", it.resultado)
            })
        }
        getSharedPreferences("apuestas", MODE_PRIVATE).edit().putString("lista", arr.toString()).apply()
    }
}
