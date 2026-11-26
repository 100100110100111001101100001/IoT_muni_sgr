package com.example.ejemplo1

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ListView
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
import com.example.ejemplo1.util.ConnectivityUi
import com.example.ejemplo1.util.TextNormalizer

class ListarUsuariosActivity : AppCompatActivity() {

    private lateinit var lvUsuarios: ListView
    private lateinit var etSearch: EditText
    private lateinit var tvCount: TextView
    private lateinit var tvEmpty: TextView
    private lateinit var db: DatabaseHelper
    private var connMonitor: NetworkMonitor? = null

    // Lista maestra (nunca se filtra en sitio) y lista visible por el adapter.
    private val allUsers = mutableListOf<LocalUser>()
    private val displayed = mutableListOf<LocalUser>()
    private lateinit var adapter: UserAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_listar_usuarios)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        if (!SessionPrefs(this).puedeGestionarUsuarios) {
            SweetAlertDialog(this, SweetAlertDialog.ERROR_TYPE)
                .setTitleText("Acceso restringido")
                .setContentText("Solo administradores pueden ver la gestión de usuarios.")
                .setConfirmClickListener {
                    it.dismissWithAnimation()
                    finish()
                }
                .show()
            return
        }

        connMonitor = ConnectivityUi.bind(this, findViewById(R.id.tvConn))

        db = DatabaseHelper(this)
        lvUsuarios = findViewById(R.id.lvUsuarios)
        etSearch = findViewById(R.id.etSearch)
        tvCount = findViewById(R.id.tvCount)
        tvEmpty = findViewById(R.id.tvEmpty)

        adapter = UserAdapter(this, displayed)
        lvUsuarios.adapter = adapter

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                applyFilter(s.toString())
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        lvUsuarios.setOnItemClickListener { _, _, position, _ ->
            val user = adapter.getItem(position) ?: return@setOnItemClickListener
            val intent = Intent(this, ModificarEliminarUsuarioActivity::class.java)
            intent.putExtra("USER_ID", user.id)
            intent.putExtra("USER_NOMBRE", user.nombre)
            intent.putExtra("USER_APELLIDOS", user.apellidos)
            intent.putExtra("USER_CORREO", user.correo)
            intent.putExtra("USER_ROL", user.rol)
            intent.putExtra("USER_DEP", user.departamento)
            startActivity(intent)
        }

        loadUsers()
    }

    private fun loadUsers() {
        val network = NetworkMonitor(this)
        if (network.isOnline()) {
            val prefs = SessionPrefs(this)
            ApiClient.listUsers(
                this, prefs.userId,
                onResult = { resp ->
                    allUsers.clear()
                    val arr = resp.optJSONArray("usuarios")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val o = arr.getJSONObject(i)
                            val user = LocalUser(
                                id = o.getInt("id"),
                                nombre = o.optString("nombre"),
                                apellidos = o.optString("apellidos"),
                                correo = o.optString("correo"),
                                rol = o.optString("rol", "operador"),
                                idDepartamento = o.optInt("id_departamento", 0),
                                departamento = o.optString("departamento", "")
                            )
                            allUsers.add(user)
                            // cachear localmente para modo offline
                            db.upsertLocalUser(user)
                        }
                    }
                    applyFilter(etSearch.text.toString())
                },
                onError = { cargarLocales() }
            )
        } else {
            cargarLocales()
        }
    }

    private fun cargarLocales() {
        allUsers.clear()
        allUsers.addAll(db.getLocalUsers())
        applyFilter(etSearch.text.toString())
    }

    /** Filtra desde la lista maestra hacia la lista que muestra el adapter. */
    private fun applyFilter(query: String) {
        displayed.clear()
        if (query.isBlank()) {
            displayed.addAll(allUsers)
        } else {
            displayed.addAll(
                allUsers.filter {
                    TextNormalizer.contains("${it.nombre} ${it.apellidos} ${it.correo}", query)
                }
            )
        }
        adapter.notifyDataSetChanged()
        tvCount.text = if (displayed.size == 1) "1 usuario" else "${displayed.size} usuarios"
        tvEmpty.visibility = if (displayed.isEmpty()) View.VISIBLE else View.GONE
    }

    override fun onResume() {
        super.onResume()
        // Refrescar al volver de modificar/eliminar
        loadUsers()
    }

    override fun onDestroy() {
        super.onDestroy()
        connMonitor?.stop()
    }

    private class UserAdapter(context: Context, users: MutableList<LocalUser>) :
        ArrayAdapter<LocalUser>(context, android.R.layout.simple_list_item_1, users) {

        private val inflater = LayoutInflater.from(context)

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view = convertView ?: inflater.inflate(R.layout.item_usuario, parent, false)
            val user = getItem(position)

            val tvNombre = view.findViewById<TextView>(R.id.tvNombre)
            val tvCorreo = view.findViewById<TextView>(R.id.tvCorreo)
            val tvRolDepto = view.findViewById<TextView>(R.id.tvRolDepto)

            val nombreCompleto = "${user?.nombre.orEmpty()} ${user?.apellidos.orEmpty()}".trim()
            tvNombre.text = nombreCompleto.ifEmpty { "(sin nombre)" }
            tvCorreo.text = user?.correo.orEmpty().ifEmpty { "sin correo registrado" }

            val rol = when (user?.rol) {
                "superadmin" -> "Superadmin"
                "admin" -> "Administrador"
                else -> "Operador (solo observación)"
            }
            val dep = user?.departamento.orEmpty()
            tvRolDepto.text = if (dep.isEmpty()) rol else "$rol · $dep"

            return view
        }
    }
}
