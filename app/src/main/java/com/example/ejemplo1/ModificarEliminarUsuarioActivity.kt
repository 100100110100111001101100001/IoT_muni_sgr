package com.example.ejemplo1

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
import com.example.ejemplo1.data.DatabaseHelper
import com.example.ejemplo1.data.LocalUser
import com.example.ejemplo1.data.PendingChange
import com.example.ejemplo1.network.ApiClient
import java.util.UUID

class ModificarEliminarUsuarioActivity : AppCompatActivity() {

    private var userId = 0
    private var userCorreo = ""
    private lateinit var db: DatabaseHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_modificar_eliminar_usuario)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        db = DatabaseHelper(this)
        userId = intent.getIntExtra("USER_ID", 0)
        val nombre = intent.getStringExtra("USER_NOMBRE") ?: ""
        val apellidos = intent.getStringExtra("USER_APELLIDOS") ?: ""
        userCorreo = intent.getStringExtra("USER_CORREO") ?: ""

        val etNombres = findViewById<EditText>(R.id.etModNombres)
        val etApellidos = findViewById<EditText>(R.id.etModApellidos)
        val etEmail = findViewById<EditText>(R.id.etModEmail)
        val btnGuardar = findViewById<Button>(R.id.btnGuardarCambios)
        val btnEliminar = findViewById<Button>(R.id.btnEliminarUsuario)

        etNombres.setText(nombre)
        etApellidos.setText(apellidos)
        etEmail.setText(userCorreo)

        btnGuardar.setOnClickListener {
            val nom = etNombres.text.toString().trim()
            val ape = etApellidos.text.toString().trim()
            val mail = etEmail.text.toString().trim()

            when {
                nom.isEmpty() || ape.isEmpty() || mail.isEmpty() ->
                    showError("Error", "Los campos no pueden estar vacíos")
                !nom.matches(Regex("^[a-zA-Z\\s]+$")) || !ape.matches(Regex("^[a-zA-Z\\s]+$")) ->
                    showError("Error", "Nombres y apellidos solo deben contener letras y espacios")
                !Patterns.EMAIL_ADDRESS.matcher(mail).matches() ->
                    showError("Email Inválido", "Formato de correo incorrecto")
                else -> guardar(nom, ape, mail)
            }
        }

        btnEliminar.setOnClickListener {
            SweetAlertDialog(this, SweetAlertDialog.WARNING_TYPE)
                .setTitleText("¿Estás seguro?")
                .setContentText("Esta acción eliminará al usuario permanentemente")
                .setConfirmText("Sí, eliminar")
                .setCancelText("No, cancelar")
                .setConfirmClickListener { dialog ->
                    dialog.dismissWithAnimation()
                    eliminar()
                }
                .setCancelClickListener { it.dismissWithAnimation() }
                .show()
        }
    }

    private fun guardar(nom: String, ape: String, mail: String) {
        val network = NetworkMonitor(this)
        val pDialog = SweetAlertDialog(this, SweetAlertDialog.PROGRESS_TYPE)
        pDialog.titleText = "Guardando cambios..."
        pDialog.setCancelable(false)
        pDialog.show()

        val claveExistente = db.getLocalUserById(userId)?.clave ?: ""

        if (!network.isOnline()) {
            db.upsertLocalUser(LocalUser(userId, nom, ape, mail, claveExistente))
            db.insertPending(
                PendingChange(
                    uuid = UUID.randomUUID().toString(),
                    accion = "update",
                    id = userId,
                    nombre = nom,
                    apellidos = ape,
                    correo = mail,
                    clave = "",
                    timestamp = System.currentTimeMillis()
                )
            )
            pDialog.dismissWithAnimation()
            showSuccess("Modificado", "Cambio guardado localmente, se sincronizará al conectar")
            return
        }

        ApiClient.updateUser(
            this, userId, nom, ape, mail,
            onResult = { resp ->
                pDialog.dismissWithAnimation()
                if (resp.optBoolean("success")) {
                    db.upsertLocalUser(LocalUser(userId, nom, ape, mail, claveExistente))
                    showSuccess("¡Modificado!", "Los datos han sido actualizados")
                } else {
                    showError("Error", resp.optString("mensaje", "No se pudo actualizar"))
                }
            },
            onError = { err ->
                pDialog.dismissWithAnimation()
                showError("Error de conexión", err)
            }
        )
    }

    private fun eliminar() {
        val network = NetworkMonitor(this)
        val pDialog = SweetAlertDialog(this, SweetAlertDialog.PROGRESS_TYPE)
        pDialog.titleText = "Eliminando..."
        pDialog.setCancelable(false)
        pDialog.show()

        if (!network.isOnline()) {
            db.deleteLocalUser(userId)
            if (userCorreo.isNotEmpty()) db.deleteLocalUserByEmail(userCorreo)
            db.insertPending(
                PendingChange(
                    uuid = UUID.randomUUID().toString(),
                    accion = "delete",
                    id = userId,
                    nombre = "",
                    apellidos = "",
                    correo = userCorreo,
                    clave = "",
                    timestamp = System.currentTimeMillis()
                )
            )
            pDialog.dismissWithAnimation()
            showSuccess("Eliminado", "Eliminación guardada localmente, se sincronizará al conectar")
            return
        }

        ApiClient.deleteUser(
            this, userId,
            onResult = { resp ->
                pDialog.dismissWithAnimation()
                if (resp.optBoolean("success")) {
                    db.deleteLocalUser(userId)
                    if (userCorreo.isNotEmpty()) db.deleteLocalUserByEmail(userCorreo)
                    showSuccess("¡Eliminado!", "El usuario ha sido removido")
                } else {
                    showError("Error", resp.optString("mensaje", "No se pudo eliminar"))
                }
            },
            onError = { err ->
                pDialog.dismissWithAnimation()
                showError("Error de conexión", err)
            }
        )
    }

    private fun showSuccess(title: String, message: String) {
        SweetAlertDialog(this, SweetAlertDialog.SUCCESS_TYPE)
            .setTitleText(title)
            .setContentText(message)
            .setConfirmClickListener { it.dismissWithAnimation(); finish() }
            .show()
    }

    private fun showError(title: String, message: String) {
        SweetAlertDialog(this, SweetAlertDialog.ERROR_TYPE)
            .setTitleText(title)
            .setContentText(message)
            .show()
    }
}
