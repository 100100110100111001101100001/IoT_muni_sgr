package com.example.ejemplo1.util

import java.text.Normalizer

object TextNormalizer {

    fun normalize(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .trim()
            .lowercase()

    fun contains(haystack: String, needle: String): Boolean =
        normalize(haystack).contains(normalize(needle))
}
