package com.example.ejemplo1.network

import android.content.Context
import com.android.volley.AuthFailureError
import com.android.volley.DefaultRetryPolicy
import com.android.volley.NetworkError
import com.android.volley.NoConnectionError
import com.android.volley.Request
import com.android.volley.ServerError
import com.android.volley.TimeoutError
import com.android.volley.VolleyError
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley
import org.json.JSONObject
import java.net.URLEncoder

object ApiClient {

    // Backend IoT desplegado en EC2 (Apache + PHP-FPM + MariaDB) con TLS
    // (la instancia redirige HTTP -> HTTPS, por eso se usa el dominio con certificado).
    private const val BASE_URL = "https://34.232.97.236.sslip.io/iot/"
    private const val TIMEOUT_MS = 7000 // Timeout ajustado a 7 segundos maximo

    private fun encode(s: String): String = URLEncoder.encode(s, "UTF-8")

    private fun getErrorMessage(error: VolleyError?): String {
        if (error == null) return "Error de conexión"
        return when (error) {
            is TimeoutError -> "Tiempo de espera agotado. El servidor tardó en responder."
            is NoConnectionError -> "No se pudo conectar con el servidor EC2. Verifica que la instancia esté activa y el servidor en línea."
            is AuthFailureError -> "Error de autenticación con el servidor."
            is ServerError -> "Error en el servidor (${error.networkResponse?.statusCode ?: 500})."
            is NetworkError -> "Error de red. Verifica tu conexión a internet."
            else -> error.message ?: "Error de conexión"
        }
    }

    private fun get(
        context: Context,
        url: String,
        onResult: (JSONObject) -> Unit,
        onError: (String) -> Unit
    ) {
        val request = JsonObjectRequest(
            Request.Method.GET, url, null,
            { onResult(it) },
            { error -> onError(getErrorMessage(error)) }
        ).apply {
            retryPolicy = DefaultRetryPolicy(
                TIMEOUT_MS,
                0, // 0 reintentos para evitar llamadas duplicadas
                DefaultRetryPolicy.DEFAULT_BACKOFF_MULT
            )
        }
        Volley.newRequestQueue(context.applicationContext).add(request)
    }

    private fun post(
        context: Context,
        path: String,
        body: JSONObject,
        onResult: (JSONObject) -> Unit,
        onError: (String) -> Unit
    ) {
        val request = JsonObjectRequest(
            Request.Method.POST, BASE_URL + path, body,
            { onResult(it) },
            { error -> onError(getErrorMessage(error)) }
        ).apply {
            retryPolicy = DefaultRetryPolicy(
                TIMEOUT_MS,
                0, // 0 reintentos para evitar llamadas duplicadas
                DefaultRetryPolicy.DEFAULT_BACKOFF_MULT
            )
        }
        Volley.newRequestQueue(context.applicationContext).add(request)
    }

    fun login(
        context: Context, correo: String, clave: String,
        onResult: (JSONObject) -> Unit, onError: (String) -> Unit
    ) {
        val url = "${BASE_URL}apiconsultausu.php?usuario=${encode(correo)}&clave=${encode(clave)}"
        get(context, url, onResult, onError)
    }

    fun listUsers(
        context: Context, idUsuario: Int,
        onResult: (JSONObject) -> Unit, onError: (String) -> Unit
    ) {
        get(context, "${BASE_URL}consulta.php?id_usuario=$idUsuario", onResult, onError)
    }

    fun insertUser(
        context: Context, idUsuario: Int, nombre: String, apellidos: String, correo: String, clave: String,
        rol: String = "operador", idDepartamento: Int = 0,
        onResult: (JSONObject) -> Unit, onError: (String) -> Unit
    ) {
        val body = JSONObject().apply {
            put("id_usuario", idUsuario)
            put("nombre", nombre)
            put("apellidos", apellidos)
            put("usuario", correo)
            put("correo", correo)
            put("clave", clave)
            put("rol", rol)
            put("id_departamento", idDepartamento)
        }
        post(context, "insertar_usuario.php", body, onResult, onError)
    }

    fun updateUser(
        context: Context, idUsuario: Int, id: Int, nombre: String, apellidos: String, correo: String,
        rol: String? = null, idDepartamento: Int? = null,
        onResult: (JSONObject) -> Unit, onError: (String) -> Unit
    ) {
        val body = JSONObject().apply {
            put("id_usuario", idUsuario)
            put("id", id)
            put("nombre", nombre)
            put("apellidos", apellidos)
            put("correo", correo)
            if (rol != null) put("rol", rol)
            if (idDepartamento != null) put("id_departamento", idDepartamento)
        }
        post(context, "actualizar_usuario.php", body, onResult, onError)
    }

    fun deleteUser(
        context: Context, idUsuario: Int, id: Int,
        onResult: (JSONObject) -> Unit, onError: (String) -> Unit
    ) {
        get(context, "${BASE_URL}eliminar_usuario.php?id_usuario=$idUsuario&id=$id", onResult, onError)
    }

    fun getDepartamentos(
        context: Context,
        onResult: (JSONObject) -> Unit, onError: (String) -> Unit
    ) {
        get(context, "${BASE_URL}departamentos.php", onResult, onError)
    }

    fun requestRecovery(
        context: Context, correo: String,
        onResult: (JSONObject) -> Unit, onError: (String) -> Unit
    ) {
        get(context, "${BASE_URL}solicitar_recuperacion.php?correo=${encode(correo)}", onResult, onError)
    }

    fun verifyCode(
        context: Context, correo: String, codigo: String,
        onResult: (JSONObject) -> Unit, onError: (String) -> Unit
    ) {
        val body = JSONObject().apply {
            put("correo", correo)
            put("codigo", codigo)
        }
        post(context, "verificar_codigo.php", body, onResult, onError)
    }

    fun resetPassword(
        context: Context, correo: String, codigo: String, clave: String,
        onResult: (JSONObject) -> Unit, onError: (String) -> Unit
    ) {
        val body = JSONObject().apply {
            put("correo", correo)
            put("codigo", codigo)
            put("clave", clave)
        }
        post(context, "restablecer_clave.php", body, onResult, onError)
    }

    fun getSensors(
        context: Context,
        onResult: (JSONObject) -> Unit, onError: (String) -> Unit
    ) {
        get(context, "${BASE_URL}consulta_sensores.php", onResult, onError)
    }

    fun syncChange(
        context: Context, body: JSONObject,
        onResult: (JSONObject) -> Unit, onError: (String) -> Unit
    ) {
        post(context, "sync_usuario.php", body, onResult, onError)
    }
}
