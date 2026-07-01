package com.joaomarcos.sistemamec.data.security

import java.security.MessageDigest

object PasswordHasher {
    fun hash(raw: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
