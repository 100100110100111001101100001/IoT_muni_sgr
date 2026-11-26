package com.example.ejemplo1

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.ejemplo1.connectivity.NetworkMonitor
import com.example.ejemplo1.data.AccessSimulator
import com.example.ejemplo1.data.EventoAcceso
import com.example.ejemplo1.data.ResultadoLectura
import com.example.ejemplo1.data.TipoEvento
import com.example.ejemplo1.network.Esp32Api
import com.example.ejemplo1.util.ConnectivityUi
import java.util.Date
import java.util.Locale

/**
 * Simulación del sistema de control de acceso del condominio sobre una placa
 * ESP32-S 30P Expansive Board. Reproduce el comportamiento del firmware:
 *  - Sensor RFID activo -> aro LED verde + barrera arriba (cierre a los 10 s)
 *  - Sensor inválido    -> aro LED rojo + barrera abajo + evento denegado
 *  - Control manual     -> abrir/cerrar barrera desde la app
 * Cada acción se registra en el historial de eventos de acceso.
 */
class ControlAccesoActivity : AppCompatActivity() {

    private lateinit var ledRing: LedRingView
    private lateinit var tvBarrierState: TextView
    private lateinit var tvScanResult: TextView
    private lateinit var tvDeviceName: TextView
    private lateinit var tvDeviceStatus: TextView
    private lateinit var tvFirmware: TextView
    private lateinit var tvIp: TextView
    private lateinit var tvMac: TextView
    private lateinit var tvUptime: TextView
    private lateinit var spinnerSensor: Spinner
    private lateinit var listaEventos: LinearLayout

    private var barreraAbierta = false
    private var autoCloseTimer: CountDownTimer? = null
    private var placaOnline = false
    private var connMonitor: NetworkMonitor? = null

    private val inicioMs = System.currentTimeMillis()
    private val handler = Handler(Looper.getMainLooper())
    private val uptimeRunnable = object : Runnable {
        override fun run() {
            val seg = (System.currentTimeMillis() - inicioMs) / 1000
            val h = seg / 3600
            val m = (seg % 3600) / 60
            val s = seg % 60
            tvUptime.text = String.format(Locale.getDefault(), "Uptime %02d:%02d:%02d", h, m, s)
            handler.postDelayed(this, 1000)
        }
    }

    private val estadoRunnable = object : Runnable {
        override fun run() {
            consultarEstadoPlaca()
            handler.postDelayed(this, 6000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_control_acceso)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.controlRoot)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        connMonitor = ConnectivityUi.bind(this, findViewById(R.id.tvConn))

        ledRing = findViewById(R.id.ledRing)
        tvBarrierState = findViewById(R.id.tvBarrierState)
        tvScanResult = findViewById(R.id.tvScanResult)
        tvDeviceName = findViewById(R.id.tvDeviceName)
        tvDeviceStatus = findViewById(R.id.tvDeviceStatus)
        tvFirmware = findViewById(R.id.tvFirmware)
        tvIp = findViewById(R.id.tvIp)
        tvMac = findViewById(R.id.tvMac)
        tvUptime = findViewById(R.id.tvUptime)
        spinnerSensor = findViewById(R.id.spinnerSensor)
        listaEventos = findViewById(R.id.listaEventos)

        configurarDispositivo()
        configurarSpinner()

        findViewById<Button>(R.id.btnSimular).setOnClickListener { simularLectura() }
        findViewById<Button>(R.id.btnAbrir).setOnClickListener { abrirManual() }
        findViewById<Button>(R.id.btnCerrar).setOnClickListener { cerrarManual() }

        sembrarEventos()
        actualizarBarreraUi()

        handler.post(uptimeRunnable)
        handler.post(estadoRunnable)
    }

    private fun configurarDispositivo() {
        tvDeviceName.text = AccessSimulator.NOMBRE_PLACA
        tvDeviceStatus.text = "Conectando con la placa vía REST (${Esp32Api.baseUrl()})..."
        tvDeviceStatus.setTextColor(Color.parseColor("#FFB300"))
        tvFirmware.text = "FW ${AccessSimulator.FIRMWARE}"
        tvIp.text = "IP ${AccessSimulator.IP}"
        tvMac.text = "MAC ${AccessSimulator.MAC}"
        tvUptime.text = "Uptime 00:00:00"
    }

    /** Consulta /estado del ESP32 por REST. */
    private fun consultarEstadoPlaca() {
        Esp32Api.estado(
            this,
            onResult = { resp ->
                placaOnline = true
                val wifi = resp.optString("wifi", AccessSimulator.WIFI)
                tvDeviceStatus.text = "Placa en línea · REST (${Esp32Api.baseUrl()}) · Wi-Fi $wifi"
                tvDeviceStatus.setTextColor(Color.parseColor("#69F0AE"))
                tvFirmware.text = "FW ${resp.optString("firmware", AccessSimulator.FIRMWARE)}"
                tvIp.text = "IP ${resp.optString("ip", AccessSimulator.IP)}"
                tvMac.text = "MAC ${AccessSimulator.MAC} · AP ${resp.optString("apSsid", "ESP32-ACCESO")}"
                barreraAbierta = resp.optString("barrera", "CERRADA") == "ABIERTA"
                if (autoCloseTimer == null) actualizarBarreraUi()
            },
            onError = { marcarPlacaOffline() }
        )
    }

    private fun marcarPlacaOffline() {
        placaOnline = false
        tvDeviceStatus.text = "Placa sin conexión · simulación local (${Esp32Api.baseUrl()})"
        tvDeviceStatus.setTextColor(Color.parseColor("#FFB300"))
    }

    private fun configurarSpinner() {
        val adapter = object : ArrayAdapter<String>(
            this,
            android.R.layout.simple_spinner_item,
            AccessSimulator.opcionesLectura()
        ) {
            private fun pintar(v: View?): View {
                val tv = v as TextView
                tv.setTextColor(Color.WHITE)
                tv.textSize = 14f
                return tv
            }

            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View =
                pintar(super.getView(position, convertView, parent))

            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View =
                pintar(super.getDropDownView(position, convertView, parent))
        }
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerSensor.adapter = adapter
    }

    private fun simularLectura() {
        val uid = AccessSimulator.uidDeOpcion(spinnerSensor.selectedItemPosition)
        val local = AccessSimulator.leer(uid)

        tvScanResult.setTextColor(Color.parseColor("#E1BEE7"))
        tvScanResult.text = "Enviando lectura RFID a la placa vía REST..."

        Esp32Api.leerUid(
            this, uid,
            onResult = { resp ->
                placaOnline = true
                val permitido = resp.optString("resultado") == "PERMITIDO"
                aplicarResultado(uid, local, permitido, "REST")
                consultarEstadoPlaca()
            },
            onError = {
                placaOnline = false
                aplicarResultado(uid, local, local.permitido, "simulación local")
                marcarPlacaOffline()
            }
        )
    }

    private fun aplicarResultado(
        uid: String,
        local: ResultadoLectura,
        permitido: Boolean,
        origen: String
    ) {
        if (permitido) {
            abrirPorLectura()
            registrarEvento(
                TipoEvento.ACCESO_VALIDO, "PERMITIDO", uid,
                local.usuario?.nombre ?: "Sin usuario",
                local.departamento?.descripcion() ?: "Sin departamento",
                "Acceso permitido · $origen"
            )
            tvScanResult.setTextColor(Color.parseColor("#69F0AE"))
            tvScanResult.text = "ACCESO PERMITIDO · $origen"
        } else {
            denegarPorLectura()
            registrarEvento(
                TipoEvento.ACCESO_RECHAZADO, "DENEGADO", uid,
                local.usuario?.nombre ?: "Desconocido",
                local.departamento?.descripcion() ?: "Sin departamento",
                "Acceso denegado · $origen"
            )
            tvScanResult.setTextColor(Color.parseColor("#FF8A80"))
            tvScanResult.text = "ACCESO DENEGADO · $origen"
        }
    }

    /** Lectura válida: aro LED verde y barrera arriba con cierre automático a los 10 s. */
    private fun abrirPorLectura() {
        autoCloseTimer?.cancel()
        barreraAbierta = true
        ledRing.setEstado(LedRingView.Estado.VERDE)
        tvBarrierState.text = "BARRERA ABIERTA"
        tvBarrierState.setTextColor(Color.WHITE)

        autoCloseTimer = object : CountDownTimer(10_000, 1_000) {
            override fun onTick(millisUntilFinished: Long) {
                tvBarrierState.text = "ABIERTA · ${millisUntilFinished / 1000}s"
            }

            override fun onFinish() {
                barreraAbierta = false
                ledRing.setEstado(LedRingView.Estado.IDLE)
                actualizarBarreraUi()
                tvScanResult.setTextColor(Color.parseColor("#E1BEE7"))
                tvScanResult.text = "Barrera cerrada automáticamente (10 s)"
            }
        }.start()
    }

    /** Lectura inválida: aro LED rojo y barrera abajo. */
    private fun denegarPorLectura() {
        autoCloseTimer?.cancel()
        autoCloseTimer = null
        barreraAbierta = false
        ledRing.setEstado(LedRingView.Estado.ROJO)
        actualizarBarreraUi()
    }

    private fun abrirManual() {
        Esp32Api.abrir(
            this,
            onResult = {
                placaOnline = true
                aplicarAperturaManual("REST")
            },
            onError = {
                placaOnline = false
                aplicarAperturaManual("simulación local")
                marcarPlacaOffline()
            }
        )
    }

    private fun aplicarAperturaManual(origen: String) {
        autoCloseTimer?.cancel()
        autoCloseTimer = null
        barreraAbierta = true
        ledRing.setEstado(LedRingView.Estado.AZUL)
        tvBarrierState.text = "BARRERA ABIERTA"
        tvBarrierState.setTextColor(Color.WHITE)
        tvScanResult.setTextColor(Color.parseColor("#82B1FF"))
        tvScanResult.text = "Apertura manual ($origen) enviada al ESP32-S"
        registrarEvento(
            TipoEvento.APERTURA_MANUAL, "PERMITIDO", "APP",
            administrador(), "Torre A · Depto 101", "Comando manual · $origen"
        )
    }

    private fun cerrarManual() {
        Esp32Api.cerrar(
            this,
            onResult = {
                placaOnline = true
                aplicarCierreManual("REST")
            },
            onError = {
                placaOnline = false
                aplicarCierreManual("simulación local")
                marcarPlacaOffline()
            }
        )
    }

    private fun aplicarCierreManual(origen: String) {
        autoCloseTimer?.cancel()
        autoCloseTimer = null
        barreraAbierta = false
        ledRing.setEstado(LedRingView.Estado.IDLE)
        actualizarBarreraUi()
        tvScanResult.setTextColor(Color.parseColor("#E1BEE7"))
        tvScanResult.text = "Cierre manual ($origen) enviado al ESP32-S"
        registrarEvento(
            TipoEvento.CIERRE_MANUAL, "PERMITIDO", "APP",
            administrador(), "Torre A · Depto 101", "Comando manual · $origen"
        )
    }

    private fun actualizarBarreraUi() {
        if (barreraAbierta) {
            tvBarrierState.text = "BARRERA ABIERTA"
            tvBarrierState.setTextColor(Color.WHITE)
        } else {
            tvBarrierState.text = "BARRERA CERRADA"
            tvBarrierState.setTextColor(Color.parseColor("#FF8A80"))
        }
    }

    private fun administrador(): String =
        AccessSimulator.usuarios.firstOrNull { it.rol == "Administrador" }?.nombre ?: "Administrador"

    private fun registrarEvento(
        tipo: TipoEvento,
        resultado: String,
        uid: String,
        usuario: String,
        departamento: String,
        detalle: String
    ) {
        renderEvento(
            EventoAcceso(tipo, resultado, uid, usuario, departamento, detalle, Date())
        )
    }

    private fun renderEvento(evento: EventoAcceso) {
        val view = layoutInflater.inflate(R.layout.item_evento_acceso, listaEventos, false)
        val color = when (evento.tipo) {
            TipoEvento.ACCESO_VALIDO -> "#4CAF50"
            TipoEvento.ACCESO_RECHAZADO -> "#F44336"
            TipoEvento.APERTURA_MANUAL -> "#2196F3"
            TipoEvento.CIERRE_MANUAL -> "#FFB300"
        }
        val dot = view.findViewById<View>(R.id.viewDot)
        dot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor(color))
        }
        view.findViewById<TextView>(R.id.tvEventoTitulo).text =
            "${evento.tipo.etiqueta} · ${evento.resultado}"
        view.findViewById<TextView>(R.id.tvEventoDetalle).text =
            "${evento.usuario} · ${evento.departamento} · UID ${evento.uid}"
        view.findViewById<TextView>(R.id.tvEventoHora).text = evento.horaFormateada()

        while (listaEventos.childCount >= 40) {
            listaEventos.removeViewAt(listaEventos.childCount - 1)
        }
        listaEventos.addView(view, 0)
    }

    /** Datos iniciales para que el historial no aparezca vacío. */
    private fun sembrarEventos() {
        val base = System.currentTimeMillis() - 8 * 60_000
        renderEvento(
            EventoAcceso(
                TipoEvento.ACCESO_VALIDO, "PERMITIDO", "A1:B2:C3:4D",
                "Daniel Restrepo", "Torre A · Depto 101", "Ingreso por tarjeta", Date(base)
            )
        )
        renderEvento(
            EventoAcceso(
                TipoEvento.ACCESO_RECHAZADO, "DENEGADO", "9F:8E:7D:6C",
                "Daniel Restrepo", "Torre A · Depto 101", "Sensor bloqueado",
                Date(base + 2 * 60_000)
            )
        )
        renderEvento(
            EventoAcceso(
                TipoEvento.APERTURA_MANUAL, "PERMITIDO", "APP",
                "Daniel Restrepo", "Torre A · Depto 101", "Comando remoto desde la app",
                Date(base + 4 * 60_000)
            )
        )
        renderEvento(
            EventoAcceso(
                TipoEvento.ACCESO_VALIDO, "PERMITIDO", "E5:F6:07:8A",
                "Sofía Muñoz", "Torre A · Depto 101", "Ingreso por llavero",
                Date(base + 6 * 60_000)
            )
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        autoCloseTimer?.cancel()
        handler.removeCallbacks(uptimeRunnable)
        handler.removeCallbacks(estadoRunnable)
        connMonitor?.stop()
    }
}
