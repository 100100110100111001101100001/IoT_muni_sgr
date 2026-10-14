package com.example.ejemplo1

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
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
import com.example.ejemplo1.connectivity.NetworkMonitor
import com.example.ejemplo1.data.DatabaseHelper
import com.example.ejemplo1.data.LocalUser
import com.example.ejemplo1.network.ApiClient
import com.example.ejemplo1.util.TextNormalizer

class ListarUsuariosActivity : AppCompatActivity() {

    private lateinit var lvUsuarios: ListView
    private lateinit var etSearch: EditText
    private lateinit var db: DatabaseHelper

    private val allUsers = mutableListOf<LocalUser>()
    private lateinit var adapter: ArrayAdapter<LocalUser>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_listar_usuarios)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        db = DatabaseHelper(this)
        lvUsuarios = findViewById(R.id.lvUsuarios)
        etSearch = findViewById(R.id.etSearch)

        adapter = UserAdapter(this, allUsers)
        lvUsuarios.adapter = adapter

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filterList(s.toString())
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
            startActivity(intent)
        }

        loadUsers()
    }

    private fun loadUsers() {
        val network = NetworkMonitor(this)
        if (network.isOnline()) {
            ApiClient.listUsers(
                this,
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
                                correo = o.optString("correo")
                            )
                            allUsers.add(user)
                            // cachear localmente para modo offline
                            db.upsertLocalUser(user)
                        }
                    }
                    adapter.notifyDataSetChanged()
                },
                onError = {
                    cargarLocales()
                }
            )
        } else {
            cargarLocales()
        }
    }

    private fun cargarLocales() {
        allUsers.clear()
        allUsers.addAll(db.getLocalUsers())
        adapter.notifyDataSetChanged()
    }

    private fun filterList(query: String) {
        val filtered = if (query.isBlank()) {
            allUsers
        } else {
            allUsers.filter { TextNormalizer.contains("${it.nombre} ${it.apellidos}", query) }
        }
        adapter.clear()
        adapter.addAll(filtered)
        adapter.notifyDataSetChanged()
    }

    override fun onResume() {
        super.onResume()
        // Refrescar al volver de modificar/eliminar
        loadUsers()
    }

    private class UserAdapter(context: Context, users: List<LocalUser>) :
        ArrayAdapter<LocalUser>(context, android.R.layout.simple_list_item_1, users) {

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view = super.getView(position, convertView, parent) as TextView
            val user = getItem(position)
            view.text = "${user?.nombre} ${user?.apellidos}".trim()
            view.textSize = 16f
            view.setPadding(0, 24, 0, 24)
            return view
        }
    }
}
