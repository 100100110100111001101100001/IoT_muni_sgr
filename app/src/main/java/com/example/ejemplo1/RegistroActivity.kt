package com.example.ejemplo1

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
import com.example.ejemplo1.data.PendingChange
import com.example.ejemplo1.network.ApiClient
import com.example.ejemplo1.util.PasswordHasher
import java.util.UUID

class RegistroActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_registro)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val etNombres = findViewById<EditText>(R.id.etNombres)
        val etApellidos = findViewById<EditText>(R.id.etApellidos)
        val etEmail = findViewById<EditText>(R.id.etEmail)
        val etPassword = findViewById<EditText>(R.id.etPassword)
        val etConfirmPassword = findViewById<EditText>(R.id.etConfirmPassword)
        val btnRegistrar = findViewById<Button>(R.id.btnRegistrar)
        val tvBackLogin = findViewById<TextView>(R.id.tvBackLogin)

        btnRegistrar.setOnClickListener {
            val nombres = etNombres.text.toString().trim()
            val apellidos = etApellidos.text.toString().trim()
            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString().trim()
            val confirm = etConfirmPassword.text.toString().trim()

            when {
                nombres.isEmpty() || apellidos.isEmpty() || email.isEmpty() || password.isEmpty() || confirm.isEmpty() ->
                    showError("Error", "Todos los campos son obligatorios")
                !nombres.matches(Regex("^[a-zA-Z\\s]+$")) || !apellidos.matches(Regex("^[a-zA-Z\\s]+$")) ->
                    showError("Error", "Nombres y apellidos solo deben contener letras y espacios")
                !validarEmail(email) ->
                    showError("Email Inválido", "Por favor, ingrese un correo válido")
                !validarPasswordRobusta(password) ->
                    showError("Password Débil", "La contraseña debe tener al menos 8 caracteres, 1 mayúscula, 1 minúscula, 1 número y 1 carácter especial")
                password != confirm ->
                    showError("Error", "Las contraseñas no coinciden")
                else -> doRegister(nombres, apellidos, email, password)
            }
        }

        tvBackLogin.setOnClickListener { finish() }
    }

    private fun doRegister(nombres: String, apellidos: String, email: String, password: String) {
        val pDialog = SweetAlertDialog(this, SweetAlertDialog.PROGRESS_TYPE)
        pDialog.titleText = "Creando cuenta..."
        pDialog.setCancelable(false)
        pDialog.show()

        val db = DatabaseHelper(this)
        val hash = PasswordHasher.hash(email, password)
        val network = NetworkMonitor(this)

        if (!network.isOnline()) {
            // Validador local en modo offline
            if (db.emailExists(email)) {
                pDialog.dismissWithAnimation()
                showError("Error", "El correo ya está registrado localmente")
                return
            }

            // Offline: guardar local + registrar pendiente de sincronizar
            val minId = db.getMinLocalId()
            val localId = if (minId < 0) minId - 1 else -1
            db.upsertLocalUser(LocalUser(localId, nombres, apellidos, email, hash))
            db.insertPending(
                PendingChange(
                    uuid = UUID.randomUUID().toString(),
                    accion = "insert",
                    id = localId,
                    nombre = nombres,
                    apellidos = apellidos,
                    correo = email,
                    clave = password,
                    timestamp = System.currentTimeMillis()
                )
            )
            pDialog.dismissWithAnimation()
            showSuccess("Registro Exitoso", "Guardado localmente, se sincronizará al conectar")
            return
        }

        ApiClient.insertUser(
            this, nombres, apellidos, email, password,
            onResult = { resp ->
                pDialog.dismissWithAnimation()
                if (resp.optBoolean("success")) {
                    db.deleteLocalUserByEmail(email)
                    db.upsertLocalUser(LocalUser(resp.optInt("id"), nombres, apellidos, email, hash))
                    showSuccess("Registro Exitoso", "Tu cuenta ha sido creada correctamente")
                } else {
                    showError("Error", resp.optString("mensaje", "No se pudo registrar"))
                }
            },
            onError = { err ->
                pDialog.dismissWithAnimation()
                showError("Error de conexión", err)
            }
        )
    }

    private fun showSuccess(title: String, message: String) {
        val d = SweetAlertDialog(this, SweetAlertDialog.SUCCESS_TYPE)
        d.titleText = title
        d.contentText = message
        d.confirmText = "Aceptar"
        d.setConfirmClickListener {
            it.dismissWithAnimation()
            finish()
        }
        d.show()
    }

    private fun showError(title: String, message: String) {
        SweetAlertDialog(this, SweetAlertDialog.ERROR_TYPE)
            .setTitleText(title)
            .setContentText(message)
            .show()
    }

    private fun validarEmail(email: String): Boolean =
        Patterns.EMAIL_ADDRESS.matcher(email).matches()

    private fun validarPasswordRobusta(password: String): Boolean {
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
