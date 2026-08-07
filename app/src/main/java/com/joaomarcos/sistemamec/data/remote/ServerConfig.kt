package com.joaomarcos.sistemamec.data.remote

import android.content.Context

/**
 * Guarda o endereço do servidor (backend SQL) e o token de sessão da API.
 * É o que liga o app Android ao mesmo banco usado pela Web e pelo App Local.
 *
 * Dicas de endereço:
 *  - Emulador Android -> use http://10.0.2.2:3000 (aponta para o PC que roda o servidor)
 *  - Celular físico na mesma rede -> use http://IP_DO_PC:3000 (ex.: http://192.168.0.10:3000)
 */
class ServerConfig(context: Context) {
    private val prefs = context.getSharedPreferences("server_prefs", Context.MODE_PRIVATE)

    var baseUrl: String
        get() = prefs.getString(KEY_BASE_URL, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_BASE_URL, normalize(value)).apply()

    var token: String?
        get() = prefs.getString(KEY_TOKEN, null)
        set(value) = prefs.edit().putString(KEY_TOKEN, value).apply()

    var userName: String?
        get() = prefs.getString(KEY_USER, null)
        set(value) = prefs.edit().putString(KEY_USER, value).apply()

    val isConfigured: Boolean get() = baseUrl.isNotBlank()
    val isLoggedIn: Boolean get() = !token.isNullOrBlank()

    fun clearSession() {
        prefs.edit().remove(KEY_TOKEN).remove(KEY_USER).apply()
    }

    // ---- Pool de códigos reservados por entidade (para sincronização offline) ----
    /** Próximo código disponível do bloco reservado (0 = precisa reservar). */
    fun poolNext(entidade: String): Long = prefs.getLong("pool_${entidade}_next", 0L)

    /** Último código do bloco reservado. */
    fun poolEnd(entidade: String): Long = prefs.getLong("pool_${entidade}_end", -1L)

    fun setPool(entidade: String, next: Long, end: Long) {
        prefs.edit()
            .putLong("pool_${entidade}_next", next)
            .putLong("pool_${entidade}_end", end)
            .apply()
    }

    private fun normalize(url: String): String {
        var u = url.trim()
        if (u.isBlank()) return ""
        if (!u.startsWith("http://") && !u.startsWith("https://")) u = "http://$u"
        return u.trimEnd('/')
    }

    companion object {
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_TOKEN = "api_token"
        private const val KEY_USER = "api_user"
    }
}
