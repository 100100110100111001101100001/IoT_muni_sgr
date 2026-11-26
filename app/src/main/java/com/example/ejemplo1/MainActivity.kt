package com.example.ejemplo1

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import cn.pedant.SweetAlert.SweetAlertDialog
import com.example.ejemplo1.connectivity.NetworkMonitor
import com.example.ejemplo1.data.DatabaseHelper
import com.example.ejemplo1.data.SessionPrefs
import com.example.ejemplo1.sync.SyncManager
import com.google.android.material.card.MaterialCardView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var network: NetworkMonitor

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val tvWelcome = findViewById<TextView>(R.id.tvWelcome)
        val tvDateTime = findViewById<TextView>(R.id.tvDateTime)
        val tvConnectivity = findViewById<TextView>(R.id.tvConnectivity)

        val prefs = SessionPrefs(this)
        tvWelcome.text = if (prefs.userName.isNotEmpty()) "Bienvenido, ${prefs.userName}" else "Bienvenido"

        val tvRole = findViewById<TextView>(R.id.tvRole)
        val rolTexto = if (prefs.departamento.isNotEmpty()) {
            "${prefs.rolLegible()} · ${prefs.departamento}"
        } else {
            prefs.rolLegible()
        }
        tvRole.text = rolTexto

        // Fecha y hora en tiempo real
        val formatter = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())
        val handler = Handler(Looper.getMainLooper())
        val tick = object : Runnable {
            override fun run() {
                tvDateTime.text = formatter.format(Date())
                handler.postDelayed(this, 1000)
            }
        }
        handler.post(tick)

        // Conectividad + sincronización automática al reconectar
        network = NetworkMonitor(this)
        val db = DatabaseHelper(this)
        val sync = SyncManager(this, db)
        var wasOnline = network.isOnline()

        network.start { online ->
            updateBanner(tvConnectivity)
            // Sincroniza al reconectar y también al abrir la app si quedaron
            // cambios locales pendientes de una sesión sin internet.
            if (online && (!wasOnline || db.pendingCount() > 0)) {
                sync.sync { count ->
                    if (count > 0) {
                        SweetAlertDialog(this, SweetAlertDialog.SUCCESS_TYPE)
                            .setTitleText("Sincronización automática")
                            .setContentText("$count cambio(s) local(es) sincronizado(s) con el servidor")
                            .show()
                    }
                }
            }
            wasOnline = online
        }

        val cardUsuarios = findViewById<MaterialCardView>(R.id.cardUsuarios)
        val cardSensores = findViewById<MaterialCardView>(R.id.cardSensores)
        val cardAcceso = findViewById<MaterialCardView>(R.id.cardAcceso)
        val cardDesarrollador = findViewById<MaterialCardView>(R.id.cardDesarrollador)

        cardUsuarios.setOnClickListener {
            startActivity(Intent(this, GestionUsuariosActivity::class.java))
        }
        cardSensores.setOnClickListener {
            startActivity(Intent(this, SensoresActivity::class.java))
        }
        cardAcceso.setOnClickListener {
            startActivity(Intent(this, ControlAccesoActivity::class.java))
        }
        cardDesarrollador.setOnClickListener {
            startActivity(Intent(this, DesarrolladorActivity::class.java))
        }

        // Los operadores tienen permisos únicamente de observación en gestión.
        if (!prefs.puedeGestionarUsuarios) {
            cardUsuarios.visibility = View.GONE
        }
    }

    private fun updateBanner(tv: TextView) {
        val (text, color) = when {
            !network.isOnline() -> "Sin conexión a internet" to Color.parseColor("#F44336")
            network.isWifi() -> "Conectado por Wi-Fi" to Color.parseColor("#4CAF50")
            network.isMobile() -> "Conectado por datos móviles" to Color.parseColor("#2196F3")
            else -> "Conectividad desconocida" to Color.parseColor("#9E9E9E")
        }
        tv.text = text
        tv.setBackgroundColor(color)
    }

    override fun onDestroy() {
        super.onDestroy()
        network.stop()
    }
}
