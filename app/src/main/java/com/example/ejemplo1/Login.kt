package com.example.ejemplo1

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import cn.pedant.SweetAlert.SweetAlertDialog
import com.example.ejemplo1.connectivity.NetworkMonitor
import com.example.ejemplo1.data.DatabaseHelper
import com.example.ejemplo1.data.LocalUser
import com.example.ejemplo1.data.SessionPrefs
import com.example.ejemplo1.network.ApiClient
import com.example.ejemplo1.util.PasswordHasher

class Login : AppCompatActivity() {

    private lateinit var user: EditText
    private lateinit var cla: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_login)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        user = findViewById(R.id.user)
        cla = findViewById(R.id.cla)
        val btningresar = findViewById<Button>(R.id.btningresar)
        val regis = findViewById<TextView>(R.id.regis)
        val sinCla = findViewById<TextView>(R.id.sin_cla)

        findViewById<TextView>(R.id.txt).text = "PENKAPP"

        regis.setOnClickListener {
            startActivity(Intent(this, RegistroActivity::class.java))
        }
        sinCla.setOnClickListener {
            startActivity(Intent(this, RecuperarSolicitudActivity::class.java))
        }

        btningresar.setOnClickListener {
            val email = user.text.toString().trim()
            val password = cla.text.toString().trim()

            when {
                email.isEmpty() || password.isEmpty() ->
                    showError("Error", "Por favor, completa todos los campos")
                !validarEmail(email) ->
                    showError("Email Inválido", "Por favor, ingresa un correo válido")
                !validarPassword(password) ->
                    showError("Password Inválido", "La contraseña debe tener al menos 8 caracteres, 1 mayúscula, 1 minúscula, 1 número y 1 carácter especial")
                else -> doLogin(email, password)
            }
        }
    }

    private fun doLogin(email: String, password: String) {
        val db = DatabaseHelper(this)
        val hash = PasswordHasher.hash(email, password)
        val local = db.getLocalUserByEmail(email)

        // Cuenta con credenciales guardadas localmente → validar sin internet
        if (local != null && local.clave.isNotEmpty()) {
            if (local.clave == hash) {
                entrar(email, local.nombre, local.apellidos)
            } else {
                showError("Error", "Credenciales inválidas")
            }
            return
        }

        // Cuenta nueva → requiere internet
        val network = NetworkMonitor(this)
        if (!network.isOnline()) {
            showError("Sin conexión", "Esta cuenta no está registrada localmente; se requiere internet")
            return
        }

        val pDialog = SweetAlertDialog(this, SweetAlertDialog.PROGRESS_TYPE)
        pDialog.titleText = "Verificando credenciales..."
        pDialog.setCancelable(false)
        pDialog.show()

        ApiClient.login(
            this, email, password,
            onResult = { resp ->
                pDialog.dismissWithAnimation()
                if (resp.optBoolean("success")) {
                    val u = resp.optJSONObject("usuario")
                    val nombre = u?.optString("nombre") ?: ""
                    val apellidos = u?.optString("apellidos") ?: ""
                    val id = u?.optInt("id") ?: 0
                    // cachear para futuros accesos offline
                    db.upsertLocalUser(LocalUser(id, nombre, apellidos, email, hash))
                    entrar(email, nombre, apellidos)
                } else {
                    showError("Error", resp.optString("mensaje", "Credenciales inválidas"))
                }
            },
            onError = { err ->
                pDialog.dismissWithAnimation()
                showError("Error de conexión", err)
            }
        )
    }

    private fun entrar(email: String, nombre: String, apellidos: String) {
        val prefs = SessionPrefs(this)
        prefs.isLoggedIn = true
        prefs.userEmail = email
        prefs.userName = "$nombre $apellidos".trim().ifEmpty { email }

        val ok = SweetAlertDialog(this, SweetAlertDialog.SUCCESS_TYPE)
        ok.titleText = "¡Bienvenido!"
        ok.contentText = "Inicio de sesión exitoso"
        ok.confirmText = "Aceptar"
        ok.setConfirmClickListener { d ->
            d.dismissWithAnimation()
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }
        ok.show()
    }

    private fun showError(title: String, message: String) {
        SweetAlertDialog(this, SweetAlertDialog.ERROR_TYPE)
            .setTitleText(title)
            .setContentText(message)
            .show()
    }

    private fun validarEmail(email: String): Boolean =
        Patterns.EMAIL_ADDRESS.matcher(email).matches()

    private fun validarPassword(password: String): Boolean {
        if (password.length < 8) return false
        var may = false
        var min = false
        var num = false
        var sim = false
        for (c in password) {
            if (c.isUpperCase()) may = true
            else if (c.isLowerCase()) min = true
            else if (c.isDigit()) num = true
            else sim = true
        }
        return may && min && num && sim
    }
}
