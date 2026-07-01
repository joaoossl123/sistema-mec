package com.joaomarcos.sistemamec.data.vehicle

import android.content.Context
import android.net.Uri
import com.joaomarcos.sistemamec.data.security.TlsPlatformBootstrap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionSpec
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

/**
 * Consulta marca/modelo/ano/cor via página pública do Ke Placa (scraping HTML).
 * Os dados dependem do site; uso apenas para preenchimento assistido no app.
 */
class KeplacaPlateLookupService(context: Context) : PlateLookupService {
    private val appContext = context.applicationContext

    companion object {
        private const val BASE = "https://www.keplaca.com/placa"

        private val chromeUa =
            "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

        @Volatile
        private var sharedHttpClient: OkHttpClient? = null

        private val httpClientLock = Any()

        private fun httpClient(appContext: Context): OkHttpClient {
            sharedHttpClient?.let { return it }
            synchronized(httpClientLock) {
                sharedHttpClient?.let { return it }
                sharedHttpClient =
                    TlsPlatformBootstrap.newOkHttpBuilder(appContext)
                        .connectTimeout(25, TimeUnit.SECONDS)
                        .readTimeout(25, TimeUnit.SECONDS)
                        .writeTimeout(25, TimeUnit.SECONDS)
                        .followRedirects(true)
                        .followSslRedirects(true)
                        .retryOnConnectionFailure(true)
                        .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.COMPATIBLE_TLS))
                        .build()
                return sharedHttpClient!!
            }
        }

        private fun normalizeLabel(raw: String): String =
            raw.lowercase(Locale.ROOT).trim().removeSuffix(":").trim()

        private fun metaOg(doc: Document, prop: String): String? =
            doc.selectFirst("meta[property=\"$prop\"]")?.attr("content")?.trim()?.takeIf { it.isNotBlank() }

        private fun parseFromMeta(doc: Document): PlateLookupResult? {
            val desc = metaOg(doc, "og:description") ?: return null
            val vehicleCor =
                Pattern.compile(
                    "corresponde a carro\\s+(.+?)\\s+de cor\\s+(.+?)\\s+registrado",
                    Pattern.CASE_INSENSITIVE or Pattern.DOTALL,
                ).matcher(desc)
            if (!vehicleCor.find()) return null
            val vehicleChunk = vehicleCor.group(1)?.trim().orEmpty()
            val cor = vehicleCor.group(2)?.trim().orEmpty()
            if (vehicleChunk.isBlank()) return null

            val yearTail = Pattern.compile("(.+?)\\s+(\\d{4})$").matcher(vehicleChunk)
            val marcaModelo: String
            val ano: String
            if (yearTail.find()) {
                marcaModelo = yearTail.group(1)?.trim().orEmpty()
                ano = yearTail.group(2)?.trim().orEmpty()
            } else {
                marcaModelo = vehicleChunk
                ano = ""
            }
            val marcaModeloParts = marcaModelo.split(" - ", limit = 2)
            val marca = marcaModeloParts.getOrElse(0) { marcaModelo }.trim()
            val modelo = marcaModeloParts.getOrElse(1) { "" }.trim()
            if (marca.isBlank() && modelo.isBlank()) return null
            return PlateLookupResult(marca = marca, modelo = modelo.ifBlank { marca }, ano = ano, cor = cor)
        }

        private fun parseDetailTable(doc: Document): PlateLookupResult? {
            val table = doc.selectFirst("table.fipeTablePriceDetail") ?: return null
            val map = LinkedHashMap<String, String>()
            for (row in table.select("tr")) {
                val cells = row.select("td")
                if (cells.size < 2) continue
                val key = normalizeLabel(cells[0].text())
                val value = cells[1].text().trim()
                if (key.isNotBlank() && value.isNotBlank()) {
                    map[key] = value
                }
            }
            val marca = map["marca"].orEmpty()
            val modelo = map["modelo"].orEmpty()
            val ano = map["ano"].orEmpty().ifBlank { map["ano modelo"].orEmpty() }
            val cor = map["cor"].orEmpty()
            if (marca.isBlank() && modelo.isBlank()) return null
            return PlateLookupResult(
                marca = marca,
                modelo = modelo,
                ano = ano,
                cor = cor,
            )
        }
    }

    override suspend fun lookup(placa: String): PlateLookupResult? =
        withContext(Dispatchers.IO) { lookupWithDetails(placa).result }

    suspend fun lookupWithDetails(placa: String): PlateLookupOutcome = withContext(Dispatchers.IO) {
        val normalizada = placa.trim().uppercase(Locale.ROOT).replace("-", "")
        if (normalizada.isBlank() || !isPlacaFormatoBr(normalizada)) {
            return@withContext PlateLookupOutcome(null, "Informe uma placa válida (ex.: ABC1234 ou ABC1D23).")
        }

        val url = Uri.parse(BASE).buildUpon().appendPath(normalizada).build().toString()
        val request =
            Request.Builder()
                .url(url)
                .header("User-Agent", chromeUa)
                .header("Accept", "text/html,application/xhtml+xml,*/*;q=0.8")
                .header("Accept-Language", "pt-BR,pt;q=0.9,en;q=0.8")
                .get()
                .build()

        val html =
            try {
                httpClient(appContext).newCall(request).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    when {
                        resp.code != 200 ->
                            return@withContext PlateLookupOutcome(
                                null,
                                "Consulta indisponível (HTTP ${resp.code}). Tente novamente.",
                            )
                        body.contains("cf-error-details", ignoreCase = true) ||
                            body.contains("<title>Attention Required!", ignoreCase = true) ->
                            return@withContext PlateLookupOutcome(
                                null,
                                "O site de consulta bloqueou o acesso automático. Tente mais tarde ou informe os dados manualmente.",
                            )
                        else -> body
                    }
                }
            } catch (e: Exception) {
                val detail = e.message?.let { "${e.javaClass.simpleName}: $it" } ?: e.javaClass.simpleName
                return@withContext PlateLookupOutcome(
                    null,
                    "Falha de rede ao consultar a placa: $detail",
                )
            }

        val doc = Jsoup.parse(html)

        val fromTable = parseDetailTable(doc)
        val result =
            fromTable?.takeIf { it.marca.isNotBlank() || it.modelo.isNotBlank() }
                ?: parseFromMeta(doc)

        if (result == null) {
            return@withContext PlateLookupOutcome(
                null,
                "Placa não encontrada ou página sem dados do veículo.",
            )
        }
        if (result.marca.isBlank() && result.modelo.isBlank()) {
            PlateLookupOutcome(null, "Não foi possível extrair marca/modelo desta página.")
        } else {
            PlateLookupOutcome(result, null)
        }
    }

    private fun isPlacaFormatoBr(placa: String): Boolean {
        if (placa.length != 7) return false
        val mercosul = Pattern.compile("^[A-Z]{3}[0-9][A-Z][0-9]{2}$")
        val antiga = Pattern.compile("^[A-Z]{3}[0-9]{4}$")
        return mercosul.matcher(placa).matches() || antiga.matcher(placa).matches()
    }
}
