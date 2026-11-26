package com.example.ejemplo1.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class DatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    companion object {
        const val DB_NAME = "ejemplo1_iot.db"
        const val DB_VERSION = 4
        const val TABLE_USERS = "usuarios_local"
        const val TABLE_PENDING = "pending_changes"
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE $TABLE_USERS (" +
                "id INTEGER PRIMARY KEY, " +
                "nombre TEXT NOT NULL, " +
                "apellidos TEXT NOT NULL, " +
                "correo TEXT NOT NULL, " +
                "clave TEXT NOT NULL DEFAULT '', " +
                "rol TEXT NOT NULL DEFAULT 'operador', " +
                "id_departamento INTEGER NOT NULL DEFAULT 0, " +
                "departamento TEXT NOT NULL DEFAULT '')"
        )
        db.execSQL(
            "CREATE TABLE $TABLE_PENDING (" +
                "uuid TEXT PRIMARY KEY, " +
                "accion TEXT NOT NULL, " +
                "id INTEGER, " +
                "nombre TEXT, " +
                "apellidos TEXT, " +
                "correo TEXT, " +
                "clave TEXT, " +
                "timestamp INTEGER NOT NULL, " +
                "rol TEXT NOT NULL DEFAULT 'operador', " +
                "id_departamento INTEGER NOT NULL DEFAULT 0, " +
                "actor_id INTEGER NOT NULL DEFAULT 0)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_USERS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_PENDING")
        onCreate(db)
    }

    // ---- Usuarios locales ----

    fun upsertLocalUser(user: LocalUser) {
        // No pisar el hash guardado si el nuevo valor viene vacío (p. ej. al listar)
        val existing = getLocalUserById(user.id)
        val claveToStore = if (user.clave.isEmpty() && existing != null) existing.clave else user.clave
        val values = ContentValues().apply {
            put("id", user.id)
            put("nombre", user.nombre)
            put("apellidos", user.apellidos)
            put("correo", user.correo)
            put("clave", claveToStore)
            put("rol", user.rol)
            put("id_departamento", user.idDepartamento)
            put("departamento", user.departamento)
        }
        writableDatabase.insertWithOnConflict(TABLE_USERS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getLocalUsers(): List<LocalUser> {
        val list = mutableListOf<LocalUser>()
        val cursor = readableDatabase.query(TABLE_USERS, null, null, null, null, null, "nombre ASC")
        cursor.use {
            while (it.moveToNext()) list.add(userFromCursor(it))
        }
        return list
    }

    fun getLocalUserByEmail(email: String): LocalUser? {
        val cursor = readableDatabase.query(
            TABLE_USERS, null, "correo = ?", arrayOf(email), null, null, null
        )
        cursor.use {
            return if (it.moveToFirst()) userFromCursor(it) else null
        }
    }

    fun getLocalUserById(id: Int): LocalUser? {
        val cursor = readableDatabase.query(
            TABLE_USERS, null, "id = ?", arrayOf(id.toString()), null, null, null
        )
        cursor.use {
            return if (it.moveToFirst()) userFromCursor(it) else null
        }
    }

    fun emailExists(email: String): Boolean = getLocalUserByEmail(email) != null

    fun getMinLocalId(): Int {
        val cursor = readableDatabase.rawQuery("SELECT MIN(id) FROM $TABLE_USERS", null)
        return cursor.use {
            if (it.moveToFirst() && !it.isNull(0)) it.getInt(0) else 0
        }
    }

    fun deleteLocalUser(id: Int) {
        writableDatabase.delete(TABLE_USERS, "id = ?", arrayOf(id.toString()))
    }

    fun deleteLocalUserByEmail(email: String) {
        writableDatabase.delete(TABLE_USERS, "correo = ?", arrayOf(email))
    }

    private fun userFromCursor(c: Cursor): LocalUser = LocalUser(
        id = c.getInt(c.getColumnIndexOrThrow("id")),
        nombre = c.getString(c.getColumnIndexOrThrow("nombre")),
        apellidos = c.getString(c.getColumnIndexOrThrow("apellidos")),
        correo = c.getString(c.getColumnIndexOrThrow("correo")),
        clave = c.getString(c.getColumnIndexOrThrow("clave")),
        rol = c.getString(c.getColumnIndexOrThrow("rol")),
        idDepartamento = c.getInt(c.getColumnIndexOrThrow("id_departamento")),
        departamento = c.getString(c.getColumnIndexOrThrow("departamento"))
    )

    // ---- Cambios pendientes ----

    fun insertPending(p: PendingChange) {
        val values = ContentValues().apply {
            put("uuid", p.uuid)
            put("accion", p.accion)
            put("id", p.id)
            put("nombre", p.nombre)
            put("apellidos", p.apellidos)
            put("correo", p.correo)
            put("clave", p.clave)
            put("timestamp", p.timestamp)
            put("rol", p.rol)
            put("id_departamento", p.departamentoId)
            put("actor_id", p.actorId)
        }
        writableDatabase.insert(TABLE_PENDING, null, values)
    }

    fun getPending(): List<PendingChange> {
        val list = mutableListOf<PendingChange>()
        val cursor = readableDatabase.query(TABLE_PENDING, null, null, null, null, null, "timestamp ASC")
        cursor.use {
            while (it.moveToNext()) {
                list.add(
                    PendingChange(
                        uuid = it.getString(it.getColumnIndexOrThrow("uuid")),
                        accion = it.getString(it.getColumnIndexOrThrow("accion")),
                        id = it.getInt(it.getColumnIndexOrThrow("id")),
                        nombre = it.getString(it.getColumnIndexOrThrow("nombre")),
                        apellidos = it.getString(it.getColumnIndexOrThrow("apellidos")),
                        correo = it.getString(it.getColumnIndexOrThrow("correo")),
                        clave = it.getString(it.getColumnIndexOrThrow("clave")),
                        timestamp = it.getLong(it.getColumnIndexOrThrow("timestamp")),
                        rol = it.getString(it.getColumnIndexOrThrow("rol")),
                        departamentoId = it.getInt(it.getColumnIndexOrThrow("id_departamento")),
                        actorId = it.getInt(it.getColumnIndexOrThrow("actor_id"))
                    )
                )
            }
        }
        return list
    }

    fun deletePending(uuid: String) {
        writableDatabase.delete(TABLE_PENDING, "uuid = ?", arrayOf(uuid))
    }

    fun pendingCount(): Int {
        val cursor = readableDatabase.rawQuery("SELECT COUNT(*) FROM $TABLE_PENDING", null)
        return cursor.use {
            it.moveToFirst()
            it.getInt(0)
        }
    }
}
