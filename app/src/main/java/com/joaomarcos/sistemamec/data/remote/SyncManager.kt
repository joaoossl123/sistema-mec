package com.joaomarcos.sistemamec.data.remote

import android.content.Context
import com.joaomarcos.sistemamec.data.db.AppDatabase
import org.json.JSONArray
import org.json.JSONObject

/**
 * Sincroniza os dados locais (Room) com o servidor SQL central.
 *
 * Modelo offline-first: cada cliente/veículo/OS ganha um CÓDIGO global único
 * (reservado em blocos do servidor pela tabela "sequencia"). Como o servidor
 * faz upsert por código, sincronizar várias vezes NÃO duplica registros —
 * o app funciona offline e, ao pegar rede, envia tudo com segurança.
 */
class SyncManager(context: Context) {

    private val db = AppDatabase.getInstance(context)
    private val config = ServerConfig(context)
    private val api = ApiClient(config)

    data class Resultado(
        val clientes: Int = 0,
        val veiculos: Int = 0,
        val ordens: Int = 0,
        val servicos: Int = 0,
        val pecas: Int = 0,
        val vistorias: Int = 0,
    )

    private companion object {
        const val BLOCO = 50 // quantos códigos reservar por vez
    }

    /**
     * Devolve o próximo código do bloco reservado localmente; quando o bloco
     * acaba (ou nunca existiu), reserva um novo no servidor (precisa de rede).
     */
    private suspend fun proximoCodigo(entidade: String): Long {
        val next = config.poolNext(entidade)
        val end = config.poolEnd(entidade)
        if (next <= 0L || next > end) {
            val (inicio, fim) = api.reservarCodigos(entidade, BLOCO)
            config.setPool(entidade, inicio + 1, fim)
            return inicio
        }
        config.setPool(entidade, next + 1, end)
        return next
    }

    /** Garante um código para um registro; se já tem, mantém. Senão reserva e persiste. */
    private suspend fun ensureCodigo(entidade: String, atual: Long, persist: suspend (Long) -> Unit): Long {
        if (atual > 0L) return atual
        val codigo = proximoCodigo(entidade)
        persist(codigo)
        return codigo
    }

    /**
     * Envia TODOS os dados locais para o servidor (upsert por código).
     * Idempotente: rodar de novo não cria duplicatas.
     */
    suspend fun enviarTudo(): Resultado {
        val clientes = db.clienteDao().getAll()
        val veiculos = db.veiculoDao().getAll()
        val ordens = db.ordemServicoDao().getAll()

        val codCliente = HashMap<Int, Long>()
        val codVeiculo = HashMap<Int, Long>()

        val arrClientes = JSONArray()
        clientes.forEach { c ->
            val codigo = ensureCodigo("cliente", c.codigo) { db.clienteDao().setCodigo(c.id, it) }
            codCliente[c.id] = codigo
            arrClientes.put(
                JSONObject()
                    .put("codigo", codigo).put("nome", c.nome).put("telefone", c.telefone)
                    .put("email", c.email).put("observacao", c.observacao)
            )
        }

        val arrVeiculos = JSONArray()
        var qVei = 0
        veiculos.forEach { v ->
            val cliCod = codCliente[v.clienteId] ?: return@forEach
            val codigo = ensureCodigo("veiculo", v.codigo) { db.veiculoDao().setCodigo(v.id, it) }
            codVeiculo[v.id] = codigo
            arrVeiculos.put(
                JSONObject()
                    .put("codigo", codigo).put("cliente_codigo", cliCod)
                    .put("marca", v.marca).put("modelo", v.modelo).put("placa", v.placa)
                    .put("ano", v.ano).put("cor", v.cor)
            )
            qVei++
        }

        val arrOrdens = JSONArray()
        var qOs = 0
        var qServ = 0
        var qPeca = 0
        ordens.forEach { os ->
            val cliCod = codCliente[os.clienteId] ?: return@forEach
            val veiCod = codVeiculo[os.veiculoId] ?: return@forEach
            val codigo = ensureCodigo("ordem_servico", os.codigo) { db.ordemServicoDao().setCodigo(os.id, it) }

            val servicos = JSONArray()
            db.servicoDao().getByOs(os.id).forEach { s ->
                servicos.put(JSONObject().put("descricao", s.descricao).put("valor", s.valor)); qServ++
            }
            val pecas = JSONArray()
            db.pecaDao().getByOs(os.id).forEach { p ->
                pecas.put(JSONObject().put("descricao", p.descricao).put("quantidade", p.quantidade).put("valor", p.valor)); qPeca++
            }
            arrOrdens.put(
                JSONObject()
                    .put("codigo", codigo).put("cliente_codigo", cliCod).put("veiculo_codigo", veiCod)
                    .put("data", os.data).put("status", os.status).put("descricao", os.descricao)
                    .put("pago", os.pago).put("servicos", servicos).put("pecas", pecas)
            )
            qOs++
        }

        val payload = JSONObject()
            .put("clientes", arrClientes)
            .put("veiculos", arrVeiculos)
            .put("ordens", arrOrdens)
        api.syncPush(payload)

        return Resultado(clientes.size, qVei, qOs, qServ, qPeca, 0)
    }

    /**
     * Publica UMA OS local no servidor (upsert por código) e retorna o id da OS
     * no servidor — usado para gerar o link de aprovação. Não duplica.
     */
    suspend fun publicarOs(osIdLocal: Int): Int {
        val os = db.ordemServicoDao().getById(osIdLocal)
            ?: throw ApiClient.ApiException("OS não encontrada.")
        val cliente = db.clienteDao().getById(os.clienteId)
            ?: throw ApiClient.ApiException("Cliente da OS não encontrado.")
        val veiculo = db.veiculoDao().getById(os.veiculoId)
            ?: throw ApiClient.ApiException("Veículo da OS não encontrado.")

        val cliCod = ensureCodigo("cliente", cliente.codigo) { db.clienteDao().setCodigo(cliente.id, it) }
        val veiCod = ensureCodigo("veiculo", veiculo.codigo) { db.veiculoDao().setCodigo(veiculo.id, it) }
        val osCod = ensureCodigo("ordem_servico", os.codigo) { db.ordemServicoDao().setCodigo(os.id, it) }

        api.syncCliente(
            JSONObject()
                .put("codigo", cliCod).put("nome", cliente.nome).put("telefone", cliente.telefone)
                .put("email", cliente.email).put("observacao", cliente.observacao)
        )
        api.syncVeiculo(
            JSONObject()
                .put("codigo", veiCod).put("cliente_codigo", cliCod)
                .put("marca", veiculo.marca).put("modelo", veiculo.modelo).put("placa", veiculo.placa)
                .put("ano", veiculo.ano).put("cor", veiculo.cor)
        )

        val servicos = JSONArray()
        db.servicoDao().getByOs(os.id).forEach { s ->
            servicos.put(JSONObject().put("descricao", s.descricao).put("valor", s.valor))
        }
        val pecas = JSONArray()
        db.pecaDao().getByOs(os.id).forEach { p ->
            pecas.put(JSONObject().put("descricao", p.descricao).put("quantidade", p.quantidade).put("valor", p.valor))
        }

        val row = api.syncOrdem(
            JSONObject()
                .put("codigo", osCod).put("cliente_codigo", cliCod).put("veiculo_codigo", veiCod)
                .put("data", os.data).put("status", os.status).put("descricao", os.descricao)
                .put("pago", os.pago).put("servicos", servicos).put("pecas", pecas)
        )
        return row.getInt("id")
    }
}
