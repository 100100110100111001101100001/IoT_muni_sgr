package com.example.ejemplo1.network

import android.content.Context
import com.android.volley.DefaultRetryPolicy
import com.android.volley.Request
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Cliente REST del ESP32-S 30P. La placa expone un servidor HTTP:
 *   GET /estado   -> JSON con Wi-Fi, IP, barrera y última lectura
 *   GET /abrir    -> apertura manual (servo)
 *   GET /cerrar   -> cierre manual (servo)
 *   GET /uid?uid= -> simula/registra una lectura RFID
 *
 * La IP por defecto es la del AP propio de la placa ("ESP32-ACCESO").
 * Si la placa se une al hotspot del teléfono, cambia BASE_URL por la IP
 * que aparezca en el monitor Serie.
 */
object Esp32Api {

    private const val BASE_URL = "http://192.168.4.1"
    private const val TIMEOUT_MS = 4000

    fun baseUrl(): String = BASE_URL

    private fun get(
        context: Context,
        path: String,
        onResult: (JSONObject) -> Unit,
        onError: (String) -> Unit
    ) {
        val request = JsonObjectRequest(
            Request.Method.GET, BASE_URL + path, null,
            { onResult(it) },
            { error -> onError(error.message ?: "Sin respuesta de la placa") }
        ).apply {
            retryPolicy = DefaultRetryPolicy(TIMEOUT_MS, 0, 1f)
        }
        Volley.newRequestQueue(context.applicationContext).add(request)
    }

    fun estado(context: Context, onResult: (JSONObject) -> Unit, onError: (String) -> Unit) =
        get(context, "/estado", onResult, onError)

    fun abrir(context: Context, onResult: (JSONObject) -> Unit, onError: (String) -> Unit) =
        get(context, "/abrir", onResult, onError)

    fun cerrar(context: Context, onResult: (JSONObject) -> Unit, onError: (String) -> Unit) =
        get(context, "/cerrar", onResult, onError)

    fun leerUid(
        context: Context,
        uid: String,
        onResult: (JSONObject) -> Unit,
        onError: (String) -> Unit
    ) {
        val encoded = URLEncoder.encode(uid, "UTF-8")
        get(context, "/uid?uid=$encoded", onResult, onError)
    }
}
