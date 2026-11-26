package com.example.ejemplo1.util

/**
 * Validador único de robustez de contraseña usado por Login, Registro y
 * Recuperación de clave: mínimo 8 caracteres, 1 mayúscula, 1 minúscula,
 * 1 número y 1 carácter especial.
 */
object PasswordValidator {

    const val MENSAJE =
        "La contraseña debe tener al menos 8 caracteres, 1 mayúscula, 1 minúscula, 1 número y 1 carácter especial"

    fun esRobusta(password: String): Boolean {
        if (password.length < 8) return false
        var mayuscula = false
        var minuscula = false
        var numero = false
        var especial = false
        for (c in password) {
            when {
                c.isUpperCase() -> mayuscula = true
                c.isLowerCase() -> minuscula = true
                c.isDigit() -> numero = true
                else -> especial = true
            }
        }
        return mayuscula && minuscula && numero && especial
    }
}
