package com.example.ejemplo1

import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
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
import com.example.ejemplo1.data.SessionPrefs
import com.example.ejemplo1.network.ApiClient
import com.example.ejemplo1.util.ConnectivityUi
import com.example.ejemplo1.util.PasswordHasher
import com.example.ejemplo1.util.PasswordValidator
import java.util.UUID

class RegistroActivity : AppCompatActivity() {

    private val departamentos = mutableListOf<Pair<Int, String>>()
    private lateinit var prefs: SessionPrefs
    private var gestor = false
    private var connMonitor: NetworkMonitor? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_registro)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        connMonitor = ConnectivityUi.bind(this, findViewById(R.id.tvConn))

        prefs = SessionPrefs(this)
        gestor = prefs.isLoggedIn && prefs.puedeGestionarUsuarios

        val etNombres = findViewById<EditText>(R.id.etNombres)
        val etApellidos = findViewById<EditText>(R.id.etApellidos)
        val etEmail = findViewById<EditText>(R.id.etEmail)
        val etPassword = findViewById<EditText>(R.id.etPassword)
        val etConfirmPassword = findViewById<EditText>(R.id.etConfirmPassword)
        val btnRegistrar = findViewById<Button>(R.id.btnRegistrar)
        val tvBackLogin = findViewById<TextView>(R.id.tvBackLogin)

        val contenedorGestion = findViewById<View>(R.id.contenedorGestion)
        val filaRol = findViewById<View>(R.id.filaRol)
        val filaDepartamento = findViewById<View>(R.id.filaDepartamento)
        val spinnerRol = findViewById<Spinner>(R.id.spinnerRol)
        val spinnerDepartamento = findViewById<Spinner>(R.id.spinnerDepartamento)

        if (gestor) {
            contenedorGestion.visibility = View.VISIBLE
            if (prefs.esSuperadmin) {
                spinnerRol.adapter = ArrayAdapter(
                    this,
                    android.R.layout.simple_spinner_item,
                    listOf("Operador", "Administrador")
                ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
                cargarDepartamentos(spinnerDepartamento)
            } else {
                // Administrador: solo puede crear operadores en su propio departamento.
                filaRol.visibility = View.GONE
                filaDepartamento.visibility = View.GONE
            }
        }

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
                !PasswordValidator.esRobusta(password) ->
                    showError("Password Débil", PasswordValidator.MENSAJE)
                password != confirm ->
                    showError("Error", "Las contraseñas no coinciden")
                else -> {
                    val actorId = if (gestor) prefs.userId else 0
                    val rol = if (gestor && prefs.esSuperadmin) {
                        if (spinnerRol.selectedItemPosition == 1) "admin" else "operador"
                    } else {
                        "operador"
                    }
                    val idDep = when {
                        !gestor -> 0
                        prefs.esSuperadmin -> departamentos.getOrNull(spinnerDepartamento.selectedItemPosition)?.first ?: 0
                        else -> prefs.idDepartamento
                    }
                    if (gestor && prefs.esSuperadmin && idDep <= 0) {
                        showError("Departamento", "Selecciona un departamento válido")
                    } else {
                        doRegister(nombres, apellidos, email, password, actorId, rol, idDep)
                    }
                }
            }
        }

        tvBackLogin.setOnClickListener { finish() }
    }

    private fun cargarDepartamentos(spinner: Spinner) {
        ApiClient.getDepartamentos(
            this,
            onResult = { resp ->
                val arr = resp.optJSONArray("departamentos")
                departamentos.clear()
                val labels = mutableListOf<String>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val id = o.optInt("id")
                        val label = "Torre ${o.optString("torre")} · Depto ${o.optString("numero")}"
                        departamentos.add(id to label)
                        labels.add(label)
                    }
                }
                spinner.adapter = ArrayAdapter(
                    this,
                    android.R.layout.simple_spinner_item,
                    labels
                ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
            },
            onError = { showError("Departamentos", it) }
        )
    }

    private fun doRegister(
        nombres: String,
        apellidos: String,
        email: String,
        password: String,
        actorId: Int,
        rol: String,
        idDep: Int
    ) {
        val pDialog = SweetAlertDialog(this, SweetAlertDialog.PROGRESS_TYPE)
        pDialog.titleText = "Creando cuenta..."
        pDialog.setCancelable(false)
        pDialog.show()

        val db = DatabaseHelper(this)
        val hash = PasswordHasher.hash(email, password)
        val network = NetworkMonitor(this)

        if (!network.isOnline()) {
            // Sin internet: se guarda localmente (con rol/departamento) y se
            // sincronizará automáticamente cuando vuelva la conexión.
            if (db.emailExists(email)) {
                pDialog.dismissWithAnimation()
                showError("Error", "El correo ya está registrado localmente")
                return
            }

            val minId = db.getMinLocalId()
            val localId = if (minId < 0) minId - 1 else -1
            val depLabel = departamentos.firstOrNull { it.first == idDep }?.second ?: ""
            db.upsertLocalUser(
                LocalUser(localId, nombres, apellidos, email, hash, rol, idDep, depLabel)
            )
            db.insertPending(
                PendingChange(
                    uuid = UUID.randomUUID().toString(),
                    accion = "insert",
                    id = localId,
                    nombre = nombres,
                    apellidos = apellidos,
                    correo = email,
                    clave = password,
                    timestamp = System.currentTimeMillis(),
                    rol = rol,
                    departamentoId = idDep,
                    actorId = actorId
                )
            )
            pDialog.dismissWithAnimation()
            showSuccess("Registro local", "Guardado localmente, se sincronizará al reconectar")
            return
        }

        ApiClient.insertUser(
            this, actorId, nombres, apellidos, email, password, rol, idDep,
            onResult = { resp ->
                pDialog.dismissWithAnimation()
                if (resp.optBoolean("success")) {
                    val newId = resp.optInt("id")
                    val newRol = resp.optString("rol", rol)
                    val newDepId = resp.optInt("id_departamento", idDep)
                    val depLabel = departamentos.firstOrNull { it.first == newDepId }?.second ?: ""
                    db.deleteLocalUserByEmail(email)
                    db.upsertLocalUser(
                        LocalUser(newId, nombres, apellidos, email, hash, newRol, newDepId, depLabel)
                    )
                    val mensaje = if (gestor) {
                        "Usuario creado con rol $newRol"
                    } else {
                        "Tu cuenta ha sido creada correctamente"
                    }
                    showSuccess("Registro Exitoso", mensaje)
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

    override fun onDestroy() {
        super.onDestroy()
        connMonitor?.stop()
    }
}
