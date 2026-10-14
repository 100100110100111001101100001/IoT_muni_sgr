package com.example.ejemplo1

import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class LightBulbActivity : AppCompatActivity() {

    private var isOn = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_light_bulb)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val iv = findViewById<ImageView>(R.id.ivBulb)
        val tv = findViewById<TextView>(R.id.tvEstado)
        val btn = findViewById<Button>(R.id.btnToggle)

        btn.setOnClickListener {
            isOn = !isOn
            iv.setImageResource(if (isOn) R.drawable.circle_on else R.drawable.circle_off)
            tv.text = if (isOn) "ENCENDIDA" else "APAGADA"
            btn.text = if (isOn) "Apagar" else "Encender"
        }
    }
}
