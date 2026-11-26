package com.example.ejemplo1.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Simulación de datos del sistema de control de acceso IoT para un condominio.
 *
 * Representa la placa ESP32-S 30P (Expansive Board, compatible NodeMCU V3) y su
 * lógica de validación RFID, sin necesidad de hardware físico. La app envía la
 * "lectura" del sensor y la placa simulada responde igual que el firmware real:
 * llavero/tarjeta válido -> LED verde + barrera arriba; inválido -> LED rojo.
 */
enum class SensorEstado { ACTIVO, INACTIVO, PERDIDO, BLOQUEADO }

enum class TipoSensor(val etiqueta: String) {
    TARJETA("Tarjeta"),
    LLAVERO("Llavero")
}

enum class TipoEvento(val etiqueta: String) {
    ACCESO_VALIDO("Acceso permitido"),
    ACCESO_RECHAZADO("Acceso denegado"),
    APERTURA_MANUAL("Apertura manual (app)"),
    CIERRE_MANUAL("Cierre manual (app)")
}

data class Departamento(
    val id: Int,
    val numero: String,
    val torre: String
) {
    fun descripcion(): String = "Torre $torre · Depto $numero"
}

data class UsuarioAcceso(
    val id: Int,
    val nombre: String,
    val rol: String,
    val idDepartamento: Int
)

data class SensorRfid(
    val uid: String,
    val tipo: TipoSensor,
    val estado: SensorEstado,
    val idUsuario: Int,
    val idDepartamento: Int
)

data class ResultadoLectura(
    val permitido: Boolean,
    val mensaje: String,
    val sensor: SensorRfid?,
    val usuario: UsuarioAcceso?,
    val departamento: Departamento?
)

data class EventoAcceso(
    val tipo: TipoEvento,
    val resultado: String,
    val uid: String,
    val usuario: String,
    val departamento: String,
    val detalle: String,
    val fecha: Date = Date()
) {
    fun horaFormateada(): String =
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(fecha)
}

object AccessSimulator {

    /** UID que no existe en la base simulada (tarjeta/llavero desconocido). */
    const val UID_DESCONOCIDO = "FF:FF:FF:FF"

    val departamentos = listOf(
        Departamento(1, "101", "A"),
        Departamento(2, "204", "B")
    )

    val usuarios = listOf(
        UsuarioAcceso(1, "Daniel Restrepo", "Administrador", 1),
        UsuarioAcceso(2, "Sofía Muñoz", "Operador", 1),
        UsuarioAcceso(3, "Jorge Cortés", "Operador", 1),
        UsuarioAcceso(4, "Camila Rojas", "Administrador", 2)
    )

    val sensores = listOf(
        SensorRfid("A1:B2:C3:4D", TipoSensor.TARJETA, SensorEstado.ACTIVO, 1, 1),
        SensorRfid("E5:F6:07:8A", TipoSensor.LLAVERO, SensorEstado.ACTIVO, 2, 1),
        SensorRfid("44:55:66:77", TipoSensor.LLAVERO, SensorEstado.ACTIVO, 4, 2),
        SensorRfid("55:66:77:88", TipoSensor.TARJETA, SensorEstado.INACTIVO, 3, 1),
        SensorRfid("9F:8E:7D:6C", TipoSensor.TARJETA, SensorEstado.BLOQUEADO, 1, 1),
        SensorRfid("11:22:33:44", TipoSensor.LLAVERO, SensorEstado.PERDIDO, 2, 1)
    )

    fun sensorPorUid(uid: String): SensorRfid? =
        sensores.firstOrNull { it.uid.equals(uid, ignoreCase = true) }

    fun usuarioDe(sensor: SensorRfid): UsuarioAcceso? =
        usuarios.firstOrNull { it.id == sensor.idUsuario }

    fun departamentoDe(sensor: SensorRfid): Departamento? =
        departamentos.firstOrNull { it.id == sensor.idDepartamento }

    fun etiquetaSensor(sensor: SensorRfid): String {
        val usuario = usuarioDe(sensor)?.nombre ?: "Sin usuario"
        return "${sensor.tipo.etiqueta} · $usuario (${sensor.estado.name.lowercase()})"
    }

    /** Opciones mostradas en el lector RFID simulado (incluye una tarjeta desconocida). */
    fun opcionesLectura(): List<String> =
        sensores.map { etiquetaSensor(it) } + "Tarjeta desconocida (sin registrar)"

    fun uidDeOpcion(posicion: Int): String =
        sensores.getOrNull(posicion)?.uid ?: UID_DESCONOCIDO

    /** Lógica de validación que en el prototipo real corre en el ESP32-S. */
    fun leer(uid: String): ResultadoLectura {
        val sensor = sensorPorUid(uid)
            ?: return ResultadoLectura(
                permitido = false,
                mensaje = "Sensor no registrado en la base de datos",
                sensor = null,
                usuario = null,
                departamento = null
            )

        val usuario = usuarioDe(sensor)
        val departamento = departamentoDe(sensor)
        val permitido = sensor.estado == SensorEstado.ACTIVO
        val mensaje = when (sensor.estado) {
            SensorEstado.ACTIVO -> "Acceso permitido: barrera levantada"
            SensorEstado.INACTIVO -> "Sensor inactivo: acceso denegado"
            SensorEstado.PERDIDO -> "Sensor marcado como perdido: acceso denegado"
            SensorEstado.BLOQUEADO -> "Sensor bloqueado: acceso denegado"
        }
        return ResultadoLectura(permitido, mensaje, sensor, usuario, departamento)
    }

    // ---- Telemetría simulada de la placa ----
    const val NOMBRE_PLACA = "ESP32-S 30P Expansive Board"
    const val FIRMWARE = "v1.4.2-esp32s"
    const val IP = "192.168.43.100"
    const val MAC = "84:0D:8E:AF:30:1C"
    const val WIFI = "redmi 15"
    const val RSSI = "-54 dBm"
    const val PINES = "NodeMCU V3 · 30 pines"
}
