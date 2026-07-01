package com.joaomarcos.sistemamec.util

import java.util.Locale
import java.util.regex.Pattern

object PlacaOcrHelper {

    private val MERCOSUL = Pattern.compile("[A-Z]{3}[0-9][A-Z][0-9]{2}")
    private val ANTIGA = Pattern.compile("[A-Z]{3}[0-9]{4}")

    fun fromOcrText(raw: String): String? {
        val letters = raw.uppercase(Locale.ROOT)
        val compact = letters.filter { it.isLetterOrDigit() }

        MERCOSUL.matcher(compact).run {
            if (find()) return group()
        }
        ANTIGA.matcher(compact).run {
            if (find()) return group()
        }
        return null
    }
}
