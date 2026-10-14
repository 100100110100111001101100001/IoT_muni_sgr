package com.example.ejemplo1

import android.content.Intent
import android.os.Bundle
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
import com.example.ejemplo1.network.ApiClient
import com.example.ejemplo1.util.PasswordHasher

class RecuperarCrearActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_recuperar_crear)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val email = intent.getStringExtra("EMAIL") ?: ""
        val codigo = intent.getStringExtra("CODIGO") ?: ""
        findViewById<TextView>(R.id.tvCorreo).text = "Correo: $email"

        val etNuevaClave = findViewById<EditText>(R.id.etNuevaClave)
        val etRepetirClave = findViewById<EditText>(R.id.etRepetirClave)
        val btnCrearClave = findViewById<Button>(R.id.btnCrearClave)

        btnCrearClave.setOnClickListener {
            val password = etNuevaClave.text.toString().trim()
            val confirm = etRepetirClave.text.toString().trim()

            when {
                password.isEmpty() || confirm.isEmpty() ->
                    showError("Error", "Todos los campos son obligatorios")
                !validarPasswordRobusta(password) ->
                    showError("Password Débil", "La contraseña debe tener al menos 8 caracteres, 1 mayúscula, 1 minúscula, 1 número y 1 carácter especial")
                password != confirm ->
                    showError("Error", "Las contraseñas no coinciden")
                else -> restablecer(email, codigo, password)
            }
        }
    }

    private fun restablecer(email: String, codigo: String, password: String) {
        if (!NetworkMonitor(this).isOnline()) {
            showError("Sin conexión", "No hay conexión a internet. Conéctate a una red e inténtalo de nuevo.")
            return
        }

        val pDialog = SweetAlertDialog(this, SweetAlertDialog.PROGRESS_TYPE)
        pDialog.titleText = "Actualizando contraseña..."
        pDialog.setCancelable(false)
        pDialog.show()

        ApiClient.resetPassword(
            this, email, codigo, password,
            onResult = { resp ->
                pDialog.dismissWithAnimation()
                if (resp.optBoolean("success")) {
                    val db = DatabaseHelper(this)
                    val localUser = db.getLocalUserByEmail(email)
                    if (localUser != null) {
                        val newHash = PasswordHasher.hash(email, password)
                        db.upsertLocalUser(localUser.copy(clave = newHash))
                    }

                    val ok = SweetAlertDialog(this, SweetAlertDialog.SUCCESS_TYPE)
                    ok.titleText = "¡Éxito!"
                    ok.contentText = resp.optString("mensaje", "Contraseña actualizada")
                    ok.confirmText = "Aceptar"
                    ok.setConfirmClickListener { d ->
                        d.dismissWithAnimation()
                        val intent = Intent(this, Login::class.java)
                        intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        startActivity(intent)
                        finish()
                    }
                    ok.show()
                } else {
                    showError("Error", resp.optString("mensaje", "No se pudo restablecer"))
                }
            },
            onError = { err ->
                pDialog.dismissWithAnimation()
                showError("Error de conexión", err)
            }
        )
    }

    private fun showError(title: String, message: String) {
        SweetAlertDialog(this, SweetAlertDialog.ERROR_TYPE)
            .setTitleText(title)
            .setContentText(message)
            .show()
    }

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
