package com.example.filtroconciencia

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class FiltroAccesibilidadService : AccessibilityService() {

    private lateinit var windowManager: WindowManager
    private var overlayView: View? = null
    private var burbujaEstadoView: TextView? = null
    private var nodoCajaTextoActual: AccessibilityNodeInfo? = null
    private var filtroActivo: Boolean = true

    // Lista original + 50 insultos mexicanos + variantes en femenino sin duplicados
    private val palabrasOfensivas = listOf(
        // --- Lista original ---
        "tonto", "idiota", "estupido", "estúpido", "inutil", "inútil",
        "te odio", "basura", "imbecil", "imbécil", "maldito", "largate", "lárgate",
        "mueras", "muerete", "muérete", "alv", "mierda", "pendejo", "cabron", "cabrón",
        "mátate", "matate", "asco", "cabrona", "no mames", "jodido", "jodida",
        "deja de estar chingando", "vete a la verga", "verga", "chigaquedito",
        "chigaquedita", "chinga", "puta", "puto", "pinche", "chupapijas",
        "hijueputa", "marica", "putito", "rata puta", "rataputa",

        // --- 50 insultos y expresiones ofensivas frecuentes en México ---
        "pendeja", "culero", "culera", "mamón", "mamon", "mamona",
        "ojete", "puñetas", "punetas", "puñetón", "puneton", "joto",
        "maricón", "maricon", "zorra", "perra", "malparido", "malparida",
        "hijo de perra", "hijo de puta", "hija de puta", "chingada", "chingado",
        "chingas a tu madre", "chinga tu madre", "ctm", "ptm", "hdp",
        "naco", "naca", "prieto", "gato", "gata", "muerto de hambre",
        "arrastrado", "arrastrada", "lambiscón", "lambiscon", "hocicón", "hocicon",
        "jeta", "cállate el hocico", "callate el hocico", "vale verga", "vales verga",
        "me vales verga", "vergas", "vergazo", "putiza", "pendejada",

        // --- Variantes en femenino añadidas ---
        "tonta", "estupida", "estúpida", "maldita", "putita",
        "prieta", "muerta de hambre", "lambiscona", "hocicona",
        "puñetona", "punetona", "maricona", "jota", "hija de perra"
    )

    private val palabrasFiestaInformales = listOf(
        "peda", "fiesta", "borracho", "crudo", "chelas", "wey", "güey",
        "antro", "pomos", "tequila", "cruzazulear", "chupar", "cheves",
        "caguamamis", "lerdo", "pillulo"
    )

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        mostrarBurbujaEstado()
    }

    private fun mostrarBurbujaEstado() {
        if (burbujaEstadoView != null) return

        burbujaEstadoView = TextView(this).apply {
            text = "🛡️ ON"
            textSize = 12f
            setTextColor(Color.WHITE)
            setPadding(28, 16, 28, 16)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 50f
                setColor(Color.parseColor("#6D28D9"))
                setStroke(3, Color.parseColor("#93C5FD"))
            }
            elevation = 10f
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 24
            y = 180
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        burbujaEstadoView?.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX - (event.rawX - initialTouchX).toInt()
                    params.y = initialY + (event.rawY - initialTouchY).toInt()
                    windowManager.updateViewLayout(burbujaEstadoView, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val deltaX = Math.abs(event.rawX - initialTouchX)
                    val deltaY = Math.abs(event.rawY - initialTouchY)
                    if (deltaX < 10 && deltaY < 10) {
                        alternarEstadoFiltro()
                    }
                    true
                }
                else -> false
            }
        }

        windowManager.addView(burbujaEstadoView, params)
    }

    private fun alternarEstadoFiltro() {
        filtroActivo = !filtroActivo
        val fondo = burbujaEstadoView?.background as? GradientDrawable

        if (filtroActivo) {
            burbujaEstadoView?.text = "🛡️ ON"
            fondo?.setColor(Color.parseColor("#6D28D9"))
            Toast.makeText(this, "Filtro de Conciencia activado", Toast.LENGTH_SHORT).show()
        } else {
            burbujaEstadoView?.text = "⏸️ OFF"
            fondo?.setColor(Color.parseColor("#64748B"))
            cerrarVentanaFlotante()
            Toast.makeText(this, "Filtro en pausa", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !filtroActivo) return
        if (event.packageName == packageName) return

        if (event.eventType == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED) {
            val nodoFuente = event.source ?: return
            val textoEscrito = event.text?.joinToString("") ?: ""

            if (textoEscrito.isNotEmpty()) {
                val motivo = analizarMensaje(textoEscrito)
                if (motivo != null && overlayView == null) {
                    nodoCajaTextoActual = nodoFuente
                    mostrarVentanaFlotanteInmediata(textoEscrito, motivo)
                }
            }
        }
    }

    private fun analizarMensaje(mensaje: String): String? {
        val prefs = getSharedPreferences("FiltroPrefs", MODE_PRIVATE)
        val esParaJefe = prefs.getBoolean("ES_PARA_JEFE", false)
        val minusculas = mensaje.lowercase()

        for (palabra in palabrasOfensivas) {
            if (minusculas.contains(palabra)) {
                return "Se detectó lenguaje ofensivo ('$palabra')."
            }
        }

        if (esParaJefe) {
            for (palabra in palabrasFiestaInformales) {
                if (minusculas.contains(palabra)) {
                    return "Tono informal ('$palabra') para tu Jefe."
                }
            }
        }

        return null
    }

    private fun mostrarVentanaFlotanteInmediata(mensajeDetectado: String, motivo: String) {
        val inflater = LayoutInflater.from(this)
        overlayView = inflater.inflate(R.layout.overlay_alerta, null)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 100
        }

        val tvEstado = overlayView!!.findViewById<TextView>(R.id.tvEstadoEspera)
        val tvMensaje = overlayView!!.findViewById<TextView>(R.id.tvMensajeRetenido)
        val layoutBotones = overlayView!!.findViewById<LinearLayout>(R.id.layoutBotonesDecision)
        val btnIgnorar = overlayView!!.findViewById<Button>(R.id.btnEnviarAhora)
        val btnModificar = overlayView!!.findViewById<Button>(R.id.btnModificar)
        val btnEliminar = overlayView!!.findViewById<Button>(R.id.btnEliminar)

        tvEstado.text = "⚠️ $motivo\n¿Qué deseas hacer con tu mensaje?"
        tvMensaje.text = "\"$mensajeDetectado\""
        layoutBotones.visibility = View.VISIBLE

        btnIgnorar.setOnClickListener {
            cerrarVentanaFlotante()
        }

        btnModificar.setOnClickListener {
            val prefs = getSharedPreferences("FiltroPrefs", MODE_PRIVATE)
            val mensajePersonalizado = prefs.getString(
                "MENSAJE_MODIFICAR",
                "Hablemos cuando estemos más tranquilos."
            ) ?: "Hablemos cuando estemos más tranquilos."

            cambiarTextoEnAppExterna(mensajePersonalizado)
            cerrarVentanaFlotante()
        }

        btnEliminar.setOnClickListener {
            cambiarTextoEnAppExterna("")
            cerrarVentanaFlotante()
        }

        windowManager.addView(overlayView, params)
    }

    private fun cambiarTextoEnAppExterna(nuevoTexto: String) {
        val argumentos = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, nuevoTexto)
        }
        nodoCajaTextoActual?.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, argumentos)
    }

    private fun cerrarVentanaFlotante() {
        if (overlayView != null) {
            windowManager.removeView(overlayView)
            overlayView = null
        }
        nodoCajaTextoActual = null
    }

    override fun onInterrupt() {
        cerrarVentanaFlotante()
    }

    override fun onDestroy() {
        super.onDestroy()
        cerrarVentanaFlotante()
        if (burbujaEstadoView != null) {
            windowManager.removeView(burbujaEstadoView)
            burbujaEstadoView = null
        }
    }
}