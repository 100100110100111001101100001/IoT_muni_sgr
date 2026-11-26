package com.example.ejemplo1

import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.text.Editable
import android.text.TextWatcher
import android.view.KeyEvent
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import cn.pedant.SweetAlert.SweetAlertDialog
import com.example.ejemplo1.connectivity.NetworkMonitor
import com.example.ejemplo1.network.ApiClient

class VerificarCodigoActivity : AppCompatActivity() {

    private var countDownTimer: CountDownTimer? = null
    private lateinit var codigoBoxes: List<EditText>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_verificar_codigo)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val email = intent.getStringExtra("EMAIL") ?: ""
        findViewById<TextView>(R.id.tvCorreo).text = "Correo: $email"

        codigoBoxes = listOf(
            findViewById(R.id.etCodigo1),
            findViewById(R.id.etCodigo2),
            findViewById(R.id.etCodigo3),
            findViewById(R.id.etCodigo4),
            findViewById(R.id.etCodigo5),
            findViewById(R.id.etCodigo6)
        )
        configurarCodigoBoxes()

        val btnVerificar = findViewById<Button>(R.id.btnVerificar)
        val tvCountdown = findViewById<TextView>(R.id.tvCountdown)
        val btnReenviar = findViewById<Button>(R.id.btnReenviar)

        startCountdown(tvCountdown, btnReenviar)

        btnReenviar.setOnClickListener {
            if (!NetworkMonitor(this).isOnline()) {
                showError("Sin conexión", "No hay conexión a internet. Conéctate a una red e inténtalo de nuevo.")
                return@setOnClickListener
            }

            val pDialog = SweetAlertDialog(this, SweetAlertDialog.PROGRESS_TYPE)
            pDialog.titleText = "Reenviando código..."
            pDialog.setCancelable(false)
            pDialog.show()

            ApiClient.requestRecovery(
                this, email,
                onResult = { resp ->
                    pDialog.dismissWithAnimation()
                    if (resp.optBoolean("success")) {
                        showSuccess("Código enviado", resp.optString("mensaje", "Revisa tu correo"))
                        startCountdown(tvCountdown, btnReenviar)
                    } else {
                        showError("Error", resp.optString("mensaje", "No se pudo reenviar"))
                    }
                },
                onError = { err ->
                    pDialog.dismissWithAnimation()
                    showError("Error de conexión", err)
                }
            )
        }

        btnVerificar.setOnClickListener {
            val codigo = codigoBoxes.joinToString("") { it.text.toString().trim() }
            when {
                codigo.length != 6 ->
                    showError("Error", "El código debe tener 6 dígitos")
                !NetworkMonitor(this).isOnline() ->
                    showError("Sin conexión", "No hay conexión a internet. Conéctate a una red para verificar el código.")
                else -> verificarCodigo(email, codigo)
            }
        }
    }

    /**
     * El código OTP se valida contra el backend ANTES de abrir la pantalla de
     * cambio de contraseña. Sin esta verificación no se puede restablecer la clave.
     */
    private fun verificarCodigo(email: String, codigo: String) {
        val pDialog = SweetAlertDialog(this, SweetAlertDialog.PROGRESS_TYPE)
        pDialog.titleText = "Verificando código..."
        pDialog.setCancelable(false)
        pDialog.show()

        ApiClient.verifyCode(
            this, email, codigo,
            onResult = { resp ->
                pDialog.dismissWithAnimation()
                if (resp.optBoolean("success")) {
                    val intent = Intent(this, RecuperarCrearActivity::class.java)
                    intent.putExtra("EMAIL", email)
                    intent.putExtra("CODIGO", codigo)
                    startActivity(intent)
                } else {
                    showError("Código incorrecto", resp.optString("mensaje", "Código inválido o expirado"))
                    limpiarCodigo()
                }
            },
            onError = { err ->
                pDialog.dismissWithAnimation()
                showError("Error de conexión", err)
            }
        )
    }

    private fun limpiarCodigo() {
        codigoBoxes.forEach { it.setText("") }
        codigoBoxes.firstOrNull()?.requestFocus()
    }

    private fun configurarCodigoBoxes() {
        codigoBoxes.forEachIndexed { index, editText ->
            editText.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    if (s != null && s.length == 1 && index < codigoBoxes.size - 1) {
                        codigoBoxes[index + 1].requestFocus()
                    }
                }
                override fun afterTextChanged(s: Editable?) {}
            })
            editText.setOnKeyListener { _, keyCode, event ->
                if (keyCode == KeyEvent.KEYCODE_DEL && event.action == KeyEvent.ACTION_DOWN &&
                    editText.text.isEmpty() && index > 0
                ) {
                    codigoBoxes[index - 1].requestFocus()
                    true
                } else {
                    false
                }
            }
        }
    }

    private fun startCountdown(tv: TextView, btn: Button) {
        countDownTimer?.cancel()
        btn.isEnabled = false
        countDownTimer = object : CountDownTimer(60_000, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                tv.text = "Puedes reenviar el código en ${millisUntilFinished / 1000}s"
            }

            override fun onFinish() {
                tv.text = ""
                btn.isEnabled = true
            }
        }.start()
    }

    private fun showSuccess(title: String, message: String) {
        SweetAlertDialog(this, SweetAlertDialog.SUCCESS_TYPE)
            .setTitleText(title)
            .setContentText(message)
            .show()
    }

    private fun showError(title: String, message: String) {
        SweetAlertDialog(this, SweetAlertDialog.ERROR_TYPE)
            .setTitleText(title)
            .setContentText(message)
            .show()
    }

    override fun onDestroy() {
        super.onDestroy()
        countDownTimer?.cancel()
    }
}
