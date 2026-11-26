package com.example.ejemplo1.sync

import android.content.Context
import com.example.ejemplo1.data.DatabaseHelper
import com.example.ejemplo1.network.ApiClient
import org.json.JSONObject

class SyncManager(private val context: Context, private val db: DatabaseHelper) {

    fun sync(onDone: (Int) -> Unit = {}) {
        val pending = db.getPending()
        if (pending.isEmpty()) {
            onDone(0)
            return
        }
        syncNext(pending, 0, 0, onDone)
    }

    private fun syncNext(list: List<com.example.ejemplo1.data.PendingChange>, index: Int, synced: Int, onDone: (Int) -> Unit) {
        if (index >= list.size) {
            onDone(synced)
            return
        }
        val p = list[index]
        val body = JSONObject().apply {
            put("uuid", p.uuid)
            put("accion", p.accion)
            put("id", p.id)
            put("nombre", p.nombre)
            put("apellidos", p.apellidos)
            put("usuario", p.correo)
            put("correo", p.correo)
            put("clave", p.clave)
            put("rol", p.rol)
            put("id_departamento", p.departamentoId)
            put("id_usuario", p.actorId)
        }

        ApiClient.syncChange(
            context, body,
            onResult = { resp ->
                // Marcar sincronizado solo tras confirmación del servidor
                if (resp.optBoolean("success")) {
                    db.deletePending(p.uuid)
                    syncNext(list, index + 1, synced + 1, onDone)
                } else {
                    syncNext(list, index + 1, synced, onDone)
                }
            },
            onError = { syncNext(list, index + 1, synced, onDone) }
        )
    }
}
