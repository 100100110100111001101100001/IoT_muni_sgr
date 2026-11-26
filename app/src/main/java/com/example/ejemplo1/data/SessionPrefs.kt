package com.example.ejemplo1.data

import android.content.Context

class SessionPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)

    var isLoggedIn: Boolean
        get() = prefs.getBoolean("is_logged_in", false)
        set(value) = prefs.edit().putBoolean("is_logged_in", value).apply()

    var userEmail: String
        get() = prefs.getString("user_email", "") ?: ""
        set(value) = prefs.edit().putString("user_email", value).apply()

    var userName: String
        get() = prefs.getString("user_name", "") ?: ""
        set(value) = prefs.edit().putString("user_name", value).apply()

    var userId: Int
        get() = prefs.getInt("user_id", 0)
        set(value) = prefs.edit().putInt("user_id", value).apply()

    var userRole: String
        get() = prefs.getString("user_role", "operador") ?: "operador"
        set(value) = prefs.edit().putString("user_role", value).apply()

    var idDepartamento: Int
        get() = prefs.getInt("id_departamento", 0)
        set(value) = prefs.edit().putInt("id_departamento", value).apply()

    var departamento: String
        get() = prefs.getString("departamento", "") ?: ""
        set(value) = prefs.edit().putString("departamento", value).apply()

    val esSuperadmin: Boolean get() = userRole == "superadmin"
    val esAdmin: Boolean get() = userRole == "admin"
    val esOperador: Boolean get() = userRole == "operador"

    /** Solo superadmin y admin pueden gestionar usuarios. */
    val puedeGestionarUsuarios: Boolean get() = esSuperadmin || esAdmin

    fun rolLegible(): String = when (userRole) {
        "superadmin" -> "Superadmin"
        "admin" -> "Administrador"
        else -> "Operador (solo observación)"
    }

    fun clear() = prefs.edit().clear().apply()
}
