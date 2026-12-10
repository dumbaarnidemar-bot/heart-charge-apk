package com.dumbaar.heartcharge

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var styleButtons: Map<String, Button>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }

        val prefs = getSharedPreferences("heartcharge_prefs", Context.MODE_PRIVATE)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(Color.BLACK)
            setPadding(56, 72, 56, 56)
        }

        val title = TextView(this).apply {
            text = "NEON CHARGE"
            textSize = 26f
            setTextColor(Color.parseColor("#FF2A2A"))
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }

        statusText = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 20, 0, 32)
        }

        val themeLabel = TextView(this).apply {
            text = "ELIGE EL DISEÑO DE CARGA"
            textSize = 13f
            setTextColor(Color.parseColor("#888888"))
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 8, 0, 12)
        }

        val btnHeart = createStyledButton("Corazón de Cuero Neón", "#1A1A1A") {
            selectTheme("heart")
        }
        val btnGear = createStyledButton("Engranaje Mecánico", "#1A1A1A") {
            selectTheme("gear")
        }
        val btnEye = createStyledButton("Ojo Hiperrealista", "#1A1A1A") {
            selectTheme("eye")
        }
        styleButtons = mapOf("heart" to btnHeart, "gear" to btnGear, "eye" to btnEye)

        val soundSwitch = Switch(this).apply {
            text = "Sonido eléctrico al conectar cable"
            setTextColor(Color.WHITE)
            textSize = 15f
            isChecked = prefs.getBoolean("sound_enabled", true)
            setPadding(16, 28, 16, 28)
            setOnCheckedChangeListener { _, isChecked ->
                prefs.edit().putBoolean("sound_enabled", isChecked).apply()
                if (isChecked) SoundEngine.playPlugInSound()
            }
        }

        val btnOverlay = createStyledButton("1. Permitir mostrar sobre bloqueo", "#222222") {
            if (!Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            } else {
                Toast.makeText(this, "Permiso ya concedido", Toast.LENGTH_SHORT).show()
            }
        }

        val btnStart = createStyledButton("2. Activar servicio automático", "#B81414") {
            val serviceIntent = Intent(this, ChargingService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent)
            } else {
                startService(serviceIntent)
            }
            updateStatus()
            Toast.makeText(this, "Servicio activo. Conecta el cargador.", Toast.LENGTH_SHORT).show()
        }

        val btnPreview = createStyledButton("Probar animación y sonido ahora", "#2B0B0B") {
            startActivity(Intent(this, ChargingActivity::class.java))
        }

        root.addView(title)
        root.addView(statusText)
        root.addView(themeLabel)
        root.addView(btnHeart)
        root.addView(btnGear)
        root.addView(btnEye)
        root.addView(soundSwitch)
        root.addView(btnOverlay)
        root.addView(btnStart)
        root.addView(btnPreview)
        setContentView(root)

        refreshThemeSelection(prefs.getString("selected_theme", "heart") ?: "heart")
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun selectTheme(themeKey: String) {
        getSharedPreferences("heartcharge_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("selected_theme", themeKey)
            .apply()
        refreshThemeSelection(themeKey)
    }

    private fun refreshThemeSelection(activeKey: String) {
        styleButtons.forEach { (key, button) ->
            if (key == activeKey) {
                button.setBackgroundColor(Color.parseColor("#8F1111"))
            } else {
                button.setBackgroundColor(Color.parseColor("#18181B"))
            }
        }
    }

    private fun updateStatus() {
        val overlayOk = Settings.canDrawOverlays(this)
        statusText.text = if (overlayOk) {
            "Permiso sobre bloqueo: LISTO"
        } else {
            "Activa el paso #1 para mostrar sobre pantalla bloqueada"
        }
    }

    private fun createStyledButton(label: String, bgHex: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 14f
            setBackgroundColor(Color.parseColor(bgHex))
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 10, 0, 10)
            }
            layoutParams = params
            setPadding(28, 30, 28, 30)
            setOnClickListener { onClick() }
        }
    }
}

