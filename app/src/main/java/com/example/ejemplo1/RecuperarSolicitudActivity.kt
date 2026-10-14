package com.example.ejemplo1

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.widget.Button
import android.widget.EditText
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import cn.pedant.SweetAlert.SweetAlertDialog
import com.example.ejemplo1.connectivity.NetworkMonitor
import com.example.ejemplo1.network.ApiClient

class RecuperarSolicitudActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_recuperar_solicitud)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val etEmail = findViewById<EditText>(R.id.etEmailRecuperar)
        val btnRecuperar = findViewById<Button>(R.id.btnRecuperar)

        btnRecuperar.setOnClickListener {
            val email = etEmail.text.toString().trim()

            when {
                email.isEmpty() ->
                    showError("Error", "Ingrese su correo electrónico")
                !Patterns.EMAIL_ADDRESS.matcher(email).matches() ->
                    showError("Email Inválido", "Por favor, ingrese un correo válido")
                else -> solicitarCodigo(email)
            }
        }
    }

    private fun solicitarCodigo(email: String) {
        if (!NetworkMonitor(this).isOnline()) {
            showError("Sin conexión", "No hay conexión a internet. Conéctate a una red e inténtalo de nuevo.")
            return
        }

        val pDialog = SweetAlertDialog(this, SweetAlertDialog.PROGRESS_TYPE)
        pDialog.titleText = "Enviando código..."
        pDialog.setCancelable(false)
        pDialog.show()

        ApiClient.requestRecovery(
            this, email,
            onResult = { resp ->
                pDialog.dismissWithAnimation()
                if (resp.optBoolean("success")) {
                    val ok = SweetAlertDialog(this, SweetAlertDialog.SUCCESS_TYPE)
                    ok.titleText = "Código enviado"
                    ok.contentText = resp.optString("mensaje", "Revisa tu correo")
                    ok.confirmText = "Aceptar"
                    ok.setConfirmClickListener { d ->
                        d.dismissWithAnimation()
                        val intent = Intent(this, VerificarCodigoActivity::class.java)
                        intent.putExtra("EMAIL", email)
                        startActivity(intent)
                        finish()
                    }
                    ok.show()
                } else {
                    showError("Error", resp.optString("mensaje", "No se pudo enviar el código"))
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
}
