package com.joaomarcos.sistemamec.data.security

import android.content.Context
import java.security.MessageDigest

class ApiConfigManager(context: Context) {
    private val prefs = context.getSharedPreferences("api_config_prefs", Context.MODE_PRIVATE)

    data class QuotaInfo(
        val limiteDiario: Int,
        val usoDiario: Int,
    ) {
        val restantes: Int get() = (limiteDiario - usoDiario).coerceAtLeast(0)
    }

    fun saveToken(token: String) {
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .apply()
    }

    fun getToken(): String = prefs.getString(KEY_TOKEN, "").orEmpty()

    fun hasConfigAccessPassword(): Boolean = prefs.contains(KEY_CONFIG_ACCESS_HASH)

    fun setConfigAccessPassword(rawPassword: String) {
        prefs.edit().putString(KEY_CONFIG_ACCESS_HASH, hash(rawPassword)).apply()
    }

    fun validateConfigAccessPassword(rawPassword: String): Boolean {
        val savedHash = prefs.getString(KEY_CONFIG_ACCESS_HASH, "").orEmpty()
        if (savedHash.isBlank()) return false
        return savedHash == hash(rawPassword)
    }

    fun saveQuotaInfo(limiteDiario: Int, usoDiario: Int) {
        prefs.edit()
            .putInt(KEY_LIMIT_DAILY, limiteDiario.coerceAtLeast(0))
            .putInt(KEY_USAGE_DAILY, usoDiario.coerceAtLeast(0))
            .apply()
    }

    fun getQuotaInfo(): QuotaInfo {
        return QuotaInfo(
            limiteDiario = prefs.getInt(KEY_LIMIT_DAILY, 0),
            usoDiario = prefs.getInt(KEY_USAGE_DAILY, 0),
        )
    }

    companion object {
        private const val KEY_TOKEN = "api_token"
        private const val KEY_LIMIT_DAILY = "quota_limit_daily"
        private const val KEY_USAGE_DAILY = "quota_usage_daily"
        private const val KEY_CONFIG_ACCESS_HASH = "config_access_hash"

        private fun hash(raw: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
