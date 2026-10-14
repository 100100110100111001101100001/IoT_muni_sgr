package com.example.ejemplo1

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.ejemplo1.data.Desarrollador

class DesarrolladorActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_desarrollador)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val container = findViewById<LinearLayout>(R.id.llDevs)
        val inflater = LayoutInflater.from(this)
        desarrolladores().forEach { dev ->
            val item = inflater.inflate(R.layout.item_desarrollador, container, false)
            bind(item, dev)
            container.addView(item)
        }
    }

    /** Equipo del proyecto. Ismael primero, Martín después. */
    private fun desarrolladores(): List<Desarrollador> = listOf(
        Desarrollador(
            nombre = "Ismael Dos Santos",
            rol = "maestro pokemon",
            correo = "ismael.dossantos@inacapmail.cl",
            institucion = "Incapaz",
            carrera = "Carrera: Ingeniería en Ciberseguridad",
            seccion = "Sección: C1-P1",
            github = "100100110100111001101100001"
        ),
        Desarrollador(
            nombre = "Martín Godoy",
            rol = "maestro pokemon",
            correo = "martin.godoy09@inacapmail.cl",
            institucion = "Incapaz",
            carrera = "Carrera: Ingeniería en Ciberseguridad",
            seccion = "Sección: C1-P1",
            github = "https://github.com/ttinviboi"
        )
    )

    private fun bind(view: View, dev: Desarrollador) {
        view.findViewById<TextView>(R.id.tvDevName).text = dev.nombre
        setRow(view.findViewById(R.id.tvDevRole), dev.rol)
        setRow(view.findViewById(R.id.tvEmailInst), dev.correo)
        setRow(view.findViewById(R.id.tvInstitucion), dev.institucion)
        setRow(view.findViewById(R.id.tvCarrera), dev.carrera)
        setRow(view.findViewById(R.id.tvSeccion), dev.seccion)

        val tvGitHub = view.findViewById<TextView>(R.id.tvGitHub)
        val tvLinkedIn = view.findViewById<TextView>(R.id.tvLinkedIn)
        val tvPortafolio = view.findViewById<TextView>(R.id.tvPortafolio)

        wireLink(tvGitHub, dev.github, "https://github.com/")
        wireLink(tvLinkedIn, dev.linkedin, "https://www.linkedin.com/in/")
        wireLink(tvPortafolio, dev.portafolio, "https://")
    }

    private fun setRow(tv: TextView, value: String) {
        if (value.isBlank()) {
            tv.visibility = View.GONE
        } else {
            tv.visibility = View.VISIBLE
            tv.text = value
        }
    }

    private fun wireLink(tv: TextView, value: String, prefix: String) {
        if (value.isBlank()) {
            tv.visibility = View.GONE
            return
        }
        tv.visibility = View.VISIBLE
        tv.setOnClickListener {
            val url = if (value.startsWith("http")) value else prefix + value
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }
}
