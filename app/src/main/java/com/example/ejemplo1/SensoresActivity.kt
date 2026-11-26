package com.example.ejemplo1

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import cn.pedant.SweetAlert.SweetAlertDialog
import com.bumptech.glide.Glide
import com.example.ejemplo1.connectivity.NetworkMonitor
import com.example.ejemplo1.network.ApiClient
import com.example.ejemplo1.util.ConnectivityUi
import com.google.android.material.card.MaterialCardView

class SensoresActivity : AppCompatActivity() {

    private lateinit var ivPokemon: ImageView
    private lateinit var tvHumValue: TextView
    private lateinit var tvTempValue: TextView
    private lateinit var tvPokemonName: TextView
    private lateinit var tvHeight: TextView
    private lateinit var tvWeight: TextView
    private lateinit var tvHabitat: TextView
    private lateinit var sensorRoot: ConstraintLayout
    private lateinit var infoCard: MaterialCardView

    private var sensorTemp: Double? = null
    private var sensorHum: Double? = null
    private var gengarActive = false
    private var connMonitor: NetworkMonitor? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_sensores)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.sensorRoot)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        connMonitor = ConnectivityUi.bind(this, findViewById(R.id.tvConn))

        ivPokemon = findViewById(R.id.ivPokemon)
        tvHumValue = findViewById(R.id.tvHumValue)
        tvTempValue = findViewById(R.id.tvTempValue)
        tvPokemonName = findViewById(R.id.tvPokemonName)
        tvHeight = findViewById(R.id.tvHeight)
        tvWeight = findViewById(R.id.tvWeight)
        tvHabitat = findViewById(R.id.tvHabitat)
        sensorRoot = findViewById(R.id.sensorRoot)
        infoCard = findViewById(R.id.infoCard)

        val btnGastly = findViewById<Button>(R.id.btnGastly)
        val btnHaunter = findViewById<Button>(R.id.btnHaunter)
        val btnGengar = findViewById<Button>(R.id.btnGengar)

        findViewById<Button>(R.id.btnLinterna).setOnClickListener {
            startActivity(Intent(this, FlashlightActivity::class.java))
        }
        findViewById<Button>(R.id.btnAmpolleta).setOnClickListener {
            startActivity(Intent(this, LightBulbActivity::class.java))
        }

        updateEvolution("92", "Gastly #092", "85%", "15°C", "1.3 m", "0.1 kg", "Cementerios", "#4A148C")

        btnGastly.setOnClickListener {
            updateEvolution("92", "Gastly #092", "85%", "15°C", "1.3 m", "0.1 kg", "Cementerios", "#4A148C")
        }
        btnHaunter.setOnClickListener {
            updateEvolution("93", "Haunter #093", "70%", "12°C", "1.6 m", "0.1 kg", "Cuevas", "#311B92")
        }
        btnGengar.setOnClickListener {
            updateEvolution("94", "Gengar #094", "60%", "7°C", "1.5 m", "40.5 kg", "Zonas Urbanas", "#1A237E")
            showGengarWarning()
        }

        // Consumo real de la API de sensores (no crashea si falla)
        loadSensores()
    }

    private fun loadSensores() {
        ApiClient.getSensors(
            this,
            onResult = { resp ->
                val arr = resp.optJSONArray("sensores")
                if (arr != null && arr.length() > 0) {
                    val first = arr.getJSONObject(0)
                    sensorHum = first.optDouble("humedad", 0.0)
                    sensorTemp = first.optDouble("temperatura", 0.0)
                    renderSensores()
                }
            },
            onError = { err ->
                SweetAlertDialog(this, SweetAlertDialog.WARNING_TYPE)
                    .setTitleText("Sin conexión")
                    .setContentText("No se pudieron cargar los sensores: $err")
                    .show()
            }
        )
    }

    /**
     * Muestra la lectura real del sensor. Si Gengar está seleccionado se aplica el
     * efecto de la advertencia: absorbe el calor del entorno y baja 5°C el ambiente.
     */
    private fun renderSensores() {
        sensorHum?.let { tvHumValue.text = "$it%" }
        sensorTemp?.let { temp ->
            val efectiva = if (gengarActive) temp - 5.0 else temp
            tvTempValue.text = "$efectiva°C"
        }
    }

    private fun updateEvolution(id: String, name: String, hum: String, temp: String, height: String, weight: String, habitat: String, colorHex: String) {
        gengarActive = id == "94"
        renderSensores()
        val resId = when (id) {
            "93" -> R.drawable.haunter
            "94" -> R.drawable.gengar
            else -> R.drawable.gastly
        }
        Glide.with(this).asGif().load(resId).into(ivPokemon)

        tvPokemonName.text = name
        tvHeight.text = "Altura: $height"
        tvWeight.text = "Peso: $weight"
        tvHabitat.text = "Hábitat: $habitat"

        val color = Color.parseColor(colorHex)
        sensorRoot.setBackgroundColor(color)
        infoCard.setCardBackgroundColor(adjustAlpha(color, 0.8f))
    }

    private fun adjustAlpha(color: Int, factor: Float): Int {
        val alpha = Math.round(Color.alpha(color) * factor)
        val red = Color.red(color)
        val green = Color.green(color)
        val blue = Color.blue(color)
        return Color.argb(alpha, red, green, blue)
    }

    private fun showGengarWarning() {
        SweetAlertDialog(this@SensoresActivity, SweetAlertDialog.WARNING_TYPE)
            .setTitleText("¡Atención!")
            .setContentText("La presencia de Gengar absorbe el calor del entorno, reduciendo la temperatura ambiente en 5°C")
            .setConfirmText("Entendido")
            .show()
    }

    override fun onDestroy() {
        super.onDestroy()
        connMonitor?.stop()
    }
}
