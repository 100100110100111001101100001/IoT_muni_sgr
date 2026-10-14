package com.example.ejemplo1.data

data class LocalUser(
    val id: Int,
    val nombre: String,
    val apellidos: String,
    val correo: String,
    val clave: String = ""
)

data class PendingChange(
    val uuid: String,
    val accion: String,
    val id: Int,
    val nombre: String,
    val apellidos: String,
    val correo: String,
    val clave: String,
    val timestamp: Long
)
