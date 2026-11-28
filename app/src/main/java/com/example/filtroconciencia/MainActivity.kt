package com.example.filtroconciencia

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat

class MainActivity : AppCompatActivity() {

    private lateinit var tvEstadoOverlay: TextView
    private lateinit var tvEstadoAccesibilidad: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        pedirPermisoNotificaciones()

        val scrollPrincipal = findViewById<ScrollView>(R.id.scrollPrincipal)
        tvEstadoOverlay = findViewById(R.id.tvEstadoOverlay)
        tvEstadoAccesibilidad = findViewById(R.id.tvEstadoAccesibilidad)
        val btnPermisoOverlay = findViewById<Button>(R.id.btnPermisoOverlay)
        val btnPermisoAccesibilidad = findViewById<Button>(R.id.btnPermisoAccesibilidad)

        val rgDestinatario = findViewById<RadioGroup>(R.id.rgDestinatario)
        val rbJefe = findViewById<RadioButton>(R.id.rbJefe)
        val rbFamiliar = findViewById<RadioButton>(R.id.rbFamiliar)

        val etMensajeAlternativo = findViewById<EditText>(R.id.etMensajeAlternativo)
        val btnGuardarMensaje = findViewById<Button>(R.id.btnGuardarMensaje)

        val prefs = getSharedPreferences("FiltroPrefs", Context.MODE_PRIVATE)
        val esParaJefeGuardado = prefs.getBoolean("ES_PARA_JEFE", false)

        if (esParaJefeGuardado) rbJefe.isChecked = true else rbFamiliar.isChecked = true

        // Cargar el mensaje personalizado (o el predeterminado)
        val mensajePredeterminado = "Hablemos cuando estemos más tranquilos."
        val mensajeGuardado = prefs.getString("MENSAJE_MODIFICAR", mensajePredeterminado)
        etMensajeAlternativo.setText(mensajeGuardado)

        // Desplazar automáticamente hacia abajo cuando el usuario toca la caja de texto
        val desplazarAlFondo = {
            scrollPrincipal.postDelayed({
                scrollPrincipal.fullScroll(View.FOCUS_DOWN)
            }, 250)
        }

        etMensajeAlternativo.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) desplazarAlFondo()
        }

        etMensajeAlternativo.setOnClickListener {
            desplazarAlFondo()
        }

        rgDestinatario.setOnCheckedChangeListener { _, checkedId ->
            val esParaJefe = (checkedId == R.id.rbJefe)
            prefs.edit().putBoolean("ES_PARA_JEFE", esParaJefe).apply()
        }

        btnGuardarMensaje.setOnClickListener {
            val nuevoTexto = etMensajeAlternativo.text.toString().trim()
            if (nuevoTexto.isNotEmpty()) {
                prefs.edit().putString("MENSAJE_MODIFICAR", nuevoTexto).apply()
                Toast.makeText(this, "✅ Mensaje guardado correctamente", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Escribe un mensaje válido", Toast.LENGTH_SHORT).show()
            }
        }

        btnPermisoOverlay.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
        }

        btnPermisoAccesibilidad.setOnClickListener {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            startActivity(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        actualizarEstadoPermisos()
    }

    private fun actualizarEstadoPermisos() {
        if (Settings.canDrawOverlays(this)) {
            tvEstadoOverlay.text = "✅ Superposición en pantalla: Activa"
            tvEstadoOverlay.setTextColor(Color.parseColor("#2563EB"))
        } else {
            tvEstadoOverlay.text = "❌ Superposición en pantalla: Desactivada"
            tvEstadoOverlay.setTextColor(Color.parseColor("#BE123C"))
        }

        if (estaServicioAccesibilidadActivo()) {
            tvEstadoAccesibilidad.text = "✅ Servicio de lectura: Activo"
            tvEstadoAccesibilidad.setTextColor(Color.parseColor("#6D28D9"))
        } else {
            tvEstadoAccesibilidad.text = "❌ Servicio de lectura: Desactivado"
            tvEstadoAccesibilidad.setTextColor(Color.parseColor("#BE123C"))
        }
    }

    private fun estaServicioAccesibilidadActivo(): Boolean {
        val servicioEsperado = "$packageName/${FiltroAccesibilidadService::class.java.canonicalName}"
        val serviciosActivos = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(serviciosActivos)
        while (splitter.hasNext()) {
            if (splitter.next().equals(servicioEsperado, ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    private fun pedirPermisoNotificaciones() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    101
                )
            }
        }
    }
}