package com.joaomarcos.sistemamec.data.security

import android.content.Context
import okhttp3.OkHttpClient
import org.conscrypt.Conscrypt
import java.security.Provider
import java.security.Security
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * Corrige [javax.net.ssl.SSLHandshakeException: Trust anchor for certification path not found]
 * em emuladores: o OkHttp precisa de [sslSocketFactory] + [X509TrustManager] do Conscrypt,
 * não basta registrar o [java.security.Provider] sozinho.
 */
object TlsPlatformBootstrap {
    private val lock = Any()
    @Volatile
    private var providerInserted = false

    private fun registeredConscryptProvider(): Provider? {
        val fresh = Conscrypt.newProvider()
        val name = fresh.name
        Security.getProvider(name)?.let { return it }
        synchronized(lock) {
            Security.getProvider(name)?.let { return it }
            if (!providerInserted) {
                runCatching { Security.insertProviderAt(fresh, 1) }
                providerInserted = true
            }
            return Security.getProvider(name)
        }
    }

    fun installConscryptProviderEarly(@Suppress("UNUSED_PARAMETER") context: Context) {
        registeredConscryptProvider()
    }

    fun newOkHttpBuilder(context: Context): OkHttpClient.Builder {
        installConscryptProviderEarly(context)
        val builder = OkHttpClient.Builder()
        val provider = registeredConscryptProvider() ?: return builder
        runCatching {
            val trustManager = Conscrypt.getDefaultX509TrustManager()
            val sslContext = SSLContext.getInstance("TLS", provider)
            sslContext.init(null, arrayOf<TrustManager>(trustManager), null)
            builder.sslSocketFactory(sslContext.socketFactory, trustManager)
        }
        return builder
    }
}
