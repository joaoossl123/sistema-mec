package com.joaomarcos.sistemamec.ui.os

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.joaomarcos.sistemamec.R
import com.joaomarcos.sistemamec.data.db.AppDatabase
import com.joaomarcos.sistemamec.data.entity.VistoriaEntity
import com.joaomarcos.sistemamec.data.entity.VistoriaItemEntity
import com.joaomarcos.sistemamec.data.remote.ApiClient
import com.joaomarcos.sistemamec.data.remote.ServerConfig
import com.joaomarcos.sistemamec.ui.common.setupAppToolbar
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Checklist de vistoria do veículo — usado na ENTRADA e na SAÍDA da oficina.
 * Salva localmente (Room) e, se logado no servidor, também envia para o SQL central.
 */
class VistoriaActivity : AppCompatActivity() {

    private lateinit var db: AppDatabase
    private var osId = 0
    private var veiculoId = 0
    private var tipo = "ENTRADA"

    private val linhas = mutableListOf<LinhaItem>()

    private class LinhaItem(
        val nome: String,
        val obs: EditText,
        val btnOk: Button,
        val btnAvaria: Button,
        val btnNa: Button,
    ) {
        var estado = "OK"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_vistoria)
        setupAppToolbar(R.string.vistoria_titulo)

        db = AppDatabase.getInstance(this)
        osId = intent.getIntExtra("os_id", 0)
        veiculoId = intent.getIntExtra("veiculo_id", 0)
        tipo = intent.getStringExtra("tipo") ?: "ENTRADA"

        val cabecalho = findViewById<TextView>(R.id.txtVistoriaCabecalho)
        cabecalho.text = getString(
            if (tipo == "SAIDA") R.string.vistoria_cabecalho_saida else R.string.vistoria_cabecalho_entrada,
            osId,
        )

        val spinnerNivel = findViewById<Spinner>(R.id.spinnerNivel)
        spinnerNivel.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item, NIVEIS,
        )

        val container = findViewById<LinearLayout>(R.id.containerItens)
        ITENS_PADRAO.forEach { nome -> container.addView(criarLinha(nome)) }

        findViewById<Button>(R.id.btnSalvarVistoria).setOnClickListener {
            salvar(
                km = findViewById<EditText>(R.id.inputKm).text.toString().trim(),
                nivel = spinnerNivel.selectedItem?.toString().orEmpty(),
                responsavel = findViewById<EditText>(R.id.inputResponsavel).text.toString().trim(),
                observacoes = findViewById<EditText>(R.id.inputObservacoes).text.toString().trim(),
            )
        }
    }

    private fun criarLinha(nome: String): ViewGroup {
        val bloco = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 12, 0, 12)
        }
        val titulo = TextView(this).apply {
            text = nome
            setTextColor(Color.parseColor("#1F2937"))
            textSize = 15f
        }
        val linhaBotoes = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.START
        }
        val obs = EditText(this).apply {
            hint = getString(R.string.vistoria_item_obs)
            textSize = 13f
        }

        val btnOk = criarBotaoEstado(getString(R.string.vistoria_estado_ok))
        val btnAvaria = criarBotaoEstado(getString(R.string.vistoria_estado_avaria))
        val btnNa = criarBotaoEstado(getString(R.string.vistoria_estado_na))

        val linha = LinhaItem(nome, obs, btnOk, btnAvaria, btnNa)
        btnOk.setOnClickListener { linha.setEstado("OK") }
        btnAvaria.setOnClickListener { linha.setEstado("AVARIA") }
        btnNa.setOnClickListener { linha.setEstado("NAO_APLICA") }
        linha.setEstado("OK")
        linhas.add(linha)

        linhaBotoes.addView(btnOk)
        linhaBotoes.addView(btnAvaria)
        linhaBotoes.addView(btnNa)
        bloco.addView(titulo)
        bloco.addView(linhaBotoes)
        bloco.addView(obs)
        return bloco
    }

    private fun criarBotaoEstado(texto: String): Button {
        return Button(this).apply {
            text = texto
            textSize = 12f
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            lp.setMargins(4, 4, 4, 4)
            layoutParams = lp
        }
    }

    private fun LinhaItem.setEstado(novo: String) {
        estado = novo
        pintar(btnOk, novo == "OK", "#16A34A")
        pintar(btnAvaria, novo == "AVARIA", "#DC2626")
        pintar(btnNa, novo == "NAO_APLICA", "#6B7280")
    }

    private fun pintar(btn: Button, selecionado: Boolean, corSel: String) {
        if (selecionado) {
            btn.setBackgroundColor(Color.parseColor(corSel))
            btn.setTextColor(Color.WHITE)
        } else {
            btn.setBackgroundColor(Color.parseColor("#E5E7EB"))
            btn.setTextColor(Color.parseColor("#374151"))
        }
    }

    private fun salvar(km: String, nivel: String, responsavel: String, observacoes: String) {
        val agora = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")).format(Date())
        lifecycleScope.launch {
            val vistoriaId = db.vistoriaDao().insertVistoria(
                VistoriaEntity(
                    osId = osId,
                    veiculoId = veiculoId,
                    tipo = tipo,
                    data = agora,
                    quilometragem = km,
                    nivelCombustivel = nivel,
                    observacoes = observacoes,
                    responsavel = responsavel,
                ),
            ).toInt()

            val itens = linhas.map { l ->
                VistoriaItemEntity(
                    vistoriaId = vistoriaId,
                    item = l.nome,
                    estado = l.estado,
                    observacao = l.obs.text.toString().trim(),
                )
            }
            itens.forEach { db.vistoriaDao().insertItem(it) }

            // Envia para o servidor também (best effort).
            val config = ServerConfig(this@VistoriaActivity)
            if (config.isLoggedIn) {
                runCatching {
                    ApiClient(config).createVistoria(
                        osId, veiculoId, tipo, km, nivel, observacoes, responsavel,
                        itens.map { Triple(it.item, it.estado, it.observacao) },
                    )
                }
            }

            Toast.makeText(this@VistoriaActivity, getString(R.string.vistoria_salva), Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    companion object {
        private val NIVEIS = arrayOf("VAZIO", "1/4", "1/2", "3/4", "CHEIO")

        private val ITENS_PADRAO = listOf(
            "Lataria / Pintura", "Para-brisa / Vidros", "Faróis / Lanternas", "Retrovisores",
            "Pneus / Estepe", "Rodas / Calotas", "Bancos / Estofados", "Painel / Instrumentos",
            "Ar-condicionado", "Rádio / Multimídia", "Chave / Controle", "Documentos",
            "Ferramentas / Macaco", "Nível de óleo", "Nível de água", "Freios",
            "Bateria", "Limpadores",
        )
    }
}
