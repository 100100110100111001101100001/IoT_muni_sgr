package com.example.ejemplo1.util

import java.security.MessageDigest

object PasswordHasher {
    fun hash(email: String, password: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest("$email:$password".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
