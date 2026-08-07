package com.joaomarcos.sistemamec.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Cliente REST do Sistema Mec. Fala com o backend Node/Express (banco SQL),
 * o mesmo consumido pela Web e pelo App Local.
 */
class ApiClient(private val config: ServerConfig) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val json = "application/json; charset=utf-8".toMediaType()

    class ApiException(message: String) : Exception(message)

    private fun url(path: String): String {
        val base = config.baseUrl
        if (base.isBlank()) throw ApiException("Configure o endereço do servidor primeiro.")
        return base + path
    }

    private fun buildRequest(method: String, path: String, bodyJson: String?): Request {
        val builder = Request.Builder().url(url(path))
        config.token?.let { if (it.isNotBlank()) builder.header("Authorization", "Bearer $it") }
        when (method) {
            "GET" -> builder.get()
            "DELETE" -> builder.delete()
            "POST" -> builder.post((bodyJson ?: "{}").toRequestBody(json))
            "PUT" -> builder.put((bodyJson ?: "{}").toRequestBody(json))
        }
        return builder.build()
    }

    /** Executa e devolve o corpo como texto, lançando ApiException em erro. */
    private suspend fun exec(method: String, path: String, bodyJson: String? = null): String =
        withContext(Dispatchers.IO) {
            try {
                client.newCall(buildRequest(method, path, bodyJson)).execute().use { resp ->
                    val text = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        val msg = runCatching { JSONObject(text).optString("error") }.getOrNull()
                        throw ApiException(if (!msg.isNullOrBlank()) msg else "Erro ${resp.code}")
                    }
                    text
                }
            } catch (e: ApiException) {
                throw e
            } catch (e: Exception) {
                throw ApiException("Falha de conexão: ${e.message}")
            }
        }

    private suspend fun getObject(path: String) = JSONObject(exec("GET", path))
    private suspend fun getArray(path: String) = JSONArray(exec("GET", path))

    // ---------------- Auth ----------------
    suspend fun health(): Boolean = try {
        JSONObject(exec("GET", "/api/health")).optBoolean("ok", false)
    } catch (e: Exception) {
        false
    }

    /** Faz login e retorna o token; também guarda no ServerConfig. */
    suspend fun login(email: String, senha: String): String {
        val res = JSONObject(exec("POST", "/api/auth/login",
            JSONObject().put("email", email).put("senha", senha).toString()))
        val token = res.getString("token")
        config.token = token
        config.userName = res.optJSONObject("user")?.optString("nome")
        return token
    }

    suspend fun register(nome: String, email: String, senha: String): String {
        val res = JSONObject(exec("POST", "/api/auth/register",
            JSONObject().put("nome", nome).put("email", email).put("senha", senha).toString()))
        val token = res.getString("token")
        config.token = token
        config.userName = res.optJSONObject("user")?.optString("nome")
        return token
    }

    // ---------------- Clientes ----------------
    suspend fun getClientes(): JSONArray = getArray("/api/clientes")

    suspend fun createCliente(nome: String, telefone: String, email: String, obs: String): Int {
        val body = JSONObject()
            .put("nome", nome).put("telefone", telefone)
            .put("email", email).put("observacao", obs).toString()
        return JSONObject(exec("POST", "/api/clientes", body)).getInt("id")
    }

    // ---------------- Veículos ----------------
    suspend fun getVeiculos(): JSONArray = getArray("/api/veiculos")

    suspend fun createVeiculo(
        clienteId: Int, marca: String, modelo: String, placa: String, ano: String, cor: String,
    ): Int {
        val body = JSONObject()
            .put("cliente_id", clienteId).put("marca", marca).put("modelo", modelo)
            .put("placa", placa).put("ano", ano).put("cor", cor).toString()
        return JSONObject(exec("POST", "/api/veiculos", body)).getInt("id")
    }

    // ---------------- Ordens de serviço ----------------
    suspend fun getOrdens(): JSONArray = getArray("/api/ordens")
    suspend fun getOrdem(id: Int): JSONObject = getObject("/api/ordens/$id")

    suspend fun createOrdem(
        clienteId: Int, veiculoId: Int, data: String, status: String, descricao: String,
    ): Int {
        val body = JSONObject()
            .put("cliente_id", clienteId).put("veiculo_id", veiculoId)
            .put("data", data).put("status", status).put("descricao", descricao).toString()
        return JSONObject(exec("POST", "/api/ordens", body)).getInt("id")
    }

    suspend fun addServico(osId: Int, descricao: String, valor: Double) {
        val body = JSONObject().put("descricao", descricao).put("valor", valor).toString()
        exec("POST", "/api/ordens/$osId/servicos", body)
    }

    suspend fun addPeca(osId: Int, descricao: String, quantidade: Double, valor: Double) {
        val body = JSONObject()
            .put("descricao", descricao).put("quantidade", quantidade).put("valor", valor).toString()
        exec("POST", "/api/ordens/$osId/pecas", body)
    }

    // ---------------- Vistoria / Checklist ----------------
    suspend fun createVistoria(
        osId: Int, veiculoId: Int, tipo: String, km: String, nivel: String,
        observacoes: String, responsavel: String, itens: List<Triple<String, String, String>>,
    ): Int {
        val arr = JSONArray()
        itens.forEach { (item, estado, obs) ->
            arr.put(JSONObject().put("item", item).put("estado", estado).put("observacao", obs))
        }
        val body = JSONObject()
            .put("os_id", osId).put("veiculo_id", veiculoId).put("tipo", tipo)
            .put("quilometragem", km).put("nivel_combustivel", nivel)
            .put("observacoes", observacoes).put("responsavel", responsavel)
            .put("itens", arr).toString()
        return JSONObject(exec("POST", "/api/vistorias", body)).getInt("id")
    }

    // ---------------- Aprovação do cliente ----------------
    /** Gera o link de aprovação da OS no servidor. Retorna { link, mensagem, telefone }. */
    suspend fun enviarAprovacao(osId: Int): JSONObject =
        JSONObject(exec("POST", "/api/ordens/$osId/aprovacao/enviar"))

    // ---------------- Gestão ----------------
    suspend fun getDashboard(): JSONObject = getObject("/api/gestao/dashboard")

    // ---------------- Catálogo (produtos e serviços) ----------------
    suspend fun getCatalogoProdutos(): JSONArray = getArray("/api/catalogo/produtos")
    suspend fun getCatalogoServicos(): JSONArray = getArray("/api/catalogo/servicos")

    // ---------------- Sincronização (offline-first por código) ----------------
    /** Reserva um bloco de códigos no servidor. Retorna (inicio, fim). */
    suspend fun reservarCodigos(entidade: String, quantidade: Int): Pair<Long, Long> {
        val body = JSONObject().put("entidade", entidade).put("quantidade", quantidade).toString()
        val res = JSONObject(exec("POST", "/api/sync/reservar", body))
        return Pair(res.getLong("inicio"), res.getLong("fim"))
    }

    /** Envia clientes/veículos/ordens de uma vez (upsert por código, idempotente). */
    suspend fun syncPush(payload: JSONObject): JSONObject =
        JSONObject(exec("POST", "/api/sync/push", payload.toString()))

    suspend fun syncCliente(o: JSONObject): JSONObject =
        JSONObject(exec("POST", "/api/sync/cliente", o.toString()))

    suspend fun syncVeiculo(o: JSONObject): JSONObject =
        JSONObject(exec("POST", "/api/sync/veiculo", o.toString()))

    suspend fun syncOrdem(o: JSONObject): JSONObject =
        JSONObject(exec("POST", "/api/sync/ordem", o.toString()))
}
