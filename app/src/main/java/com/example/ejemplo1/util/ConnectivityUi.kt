package com.example.ejemplo1.util

import android.graphics.Color
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.example.ejemplo1.connectivity.NetworkMonitor

/**
 * Barra de conectividad reutilizable: muestra el estado en todo momento y
 * recuerda que, sin internet, los datos se guardan localmente y se sincronizan
 * al reconectar.
 */
object ConnectivityUi {

    fun bind(activity: AppCompatActivity, tv: TextView): NetworkMonitor {
        val monitor = NetworkMonitor(activity)
        monitor.start { online ->
            if (online) {
                tv.text = if (monitor.isWifi()) {
                    "Conectado · Wi-Fi"
                } else if (monitor.isMobile()) {
                    "Conectado · datos móviles"
                } else {
                    "Conectado a internet"
                }
                tv.setBackgroundColor(Color.parseColor("#2E7D32"))
            } else {
                tv.text = "Sin conexión · los datos se guardan localmente y se sincronizan al reconectar"
                tv.setBackgroundColor(Color.parseColor("#C62828"))
            }
            tv.setTextColor(Color.WHITE)
        }
        return monitor
    }
}
