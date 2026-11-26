package com.example.ejemplo1.data

data class LocalUser(
    val id: Int,
    val nombre: String,
    val apellidos: String,
    val correo: String,
    val clave: String = "",
    val rol: String = "operador",
    val idDepartamento: Int = 0,
    val departamento: String = ""
)

data class PendingChange(
    val uuid: String,
    val accion: String,
    val id: Int,
    val nombre: String,
    val apellidos: String,
    val correo: String,
    val clave: String,
    val timestamp: Long,
    val rol: String = "operador",
    val departamentoId: Int = 0,
    val actorId: Int = 0
)

data class Desarrollador(
    val nombre: String,
    val rol: String,
    val correo: String,
    val institucion: String,
    val carrera: String,
    val seccion: String,
    val github: String = "",
    val linkedin: String = "",
    val portafolio: String = ""
)
