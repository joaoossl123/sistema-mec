package com.joaomarcos.sistemamec.util

import java.util.regex.Pattern

object InputValidators {

    private val EMAIL = Pattern.compile(
        "^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}$",
        Pattern.CASE_INSENSITIVE
    )

    fun isValidEmail(email: String): Boolean {
        val t = email.trim()
        if (t.isEmpty()) return true
        return EMAIL.matcher(t).matches()
    }

    fun isValidBrazilPhone(phone: String): Boolean {
        val digits = phone.filter { it.isDigit() }
        return digits.length == 8
    }

    fun normalizeBrazilPhoneDigits(phone: String): String =
        phone.filter { it.isDigit() }
}
