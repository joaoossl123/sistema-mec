package com.joaomarcos.sistemamec.ui.os

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.LinearLayoutCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.joaomarcos.sistemamec.R
import com.joaomarcos.sistemamec.data.config.EmpresaConfigManager
import com.joaomarcos.sistemamec.ui.common.setupAppToolbar
import com.joaomarcos.sistemamec.data.db.AppDatabase
import com.joaomarcos.sistemamec.data.entity.PecaEntity
import com.joaomarcos.sistemamec.data.entity.ServicoEntity
import com.joaomarcos.sistemamec.data.remote.ApiClient
import com.joaomarcos.sistemamec.data.remote.ServerConfig
import com.joaomarcos.sistemamec.data.remote.SyncManager
import com.joaomarcos.sistemamec.util.OsPdfHtmlExporter
import com.joaomarcos.sistemamec.util.PdfShareHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

class DetalheOSActivity : AppCompatActivity() {
    private lateinit var db: AppDatabase
    private var osId: Int = 0

    private lateinit var txtCabecalho: TextView
    private lateinit var txtDescricao: TextView
    private lateinit var txtServicos: TextView
    private lateinit var txtPecas: TextView
    private lateinit var txtTotal: TextView
    private lateinit var txtVistorias: TextView
    private lateinit var switchPago: Switch
    private var veiculoIdAtual: Int = 0

    private val brl: NumberFormat by lazy {
        NumberFormat.getCurrencyInstance(Locale("pt", "BR"))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detalhe_os)
        setupAppToolbar(R.string.detalhe_os_titulo)

        db = AppDatabase.getInstance(this)
        osId = intent.getIntExtra("os_id", 0)

        txtCabecalho = findViewById(R.id.txtCabecalho)
        txtDescricao = findViewById(R.id.txtDescricao)
        txtServicos = findViewById(R.id.txtServicos)
        txtPecas = findViewById(R.id.txtPecas)
        txtTotal = findViewById(R.id.txtTotal)
        txtVistorias = findViewById(R.id.txtVistorias)
        switchPago = findViewById(R.id.switchPago)

        findViewById<Button>(R.id.btnAdicionarServico).setOnClickListener { showServicoDialog() }
        findViewById<Button>(R.id.btnAdicionarPeca).setOnClickListener { showPecaDialog() }
        findViewById<Button>(R.id.btnExportarPdf).setOnClickListener { compartilharResumo() }
        findViewById<Button>(R.id.btnFinalizar).setOnClickListener { finalizarOs() }
        findViewById<Button>(R.id.btnExcluirOs).setOnClickListener { excluirOs() }
        findViewById<Button>(R.id.btnVistoriaEntrada).setOnClickListener { abrirVistoria("ENTRADA") }
        findViewById<Button>(R.id.btnVistoriaSaida).setOnClickListener { abrirVistoria("SAIDA") }
        findViewById<Button>(R.id.btnEnviarAprovacao).setOnClickListener { enviarParaAprovacao() }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        lifecycleScope.launch {
            val os = db.ordemServicoDao().getById(osId) ?: run {
                finish()
                return@launch
            }
            val cliente = db.clienteDao().getById(os.clienteId)
            val veiculo = db.veiculoDao().getById(os.veiculoId)
            val servicos = db.servicoDao().getByOs(osId)
            val pecas = db.pecaDao().getByOs(osId)
            veiculoIdAtual = os.veiculoId

            val vistorias = db.vistoriaDao().getByOs(osId)
            txtVistorias.text = if (vistorias.isEmpty()) {
                getString(R.string.vistoria_nenhuma)
            } else {
                vistorias.joinToString("\n") { v ->
                    val label = if (v.tipo == "SAIDA") "Saída" else "Entrada"
                    "• $label — ${v.data} (KM ${v.quilometragem.ifBlank { "—" }})"
                }
            }

            txtCabecalho.text = "OS #$osId - ${os.status} | ${cliente?.nome ?: ""}"
            txtDescricao.text =
                "Descrição: ${os.descricao}\nVeículo: ${veiculo?.modelo ?: ""} (${veiculo?.placa ?: ""})"
            txtServicos.text =
                buildListText("Serviços", servicos.map { "${it.descricao} - ${brl.format(it.valor)}" })
            txtPecas.text =
                buildListText(
                    "Peças / produtos",
                    pecas.map {
                        "${it.descricao} (${it.quantidade}) - ${brl.format(it.valor)} un."
                    }
                )

            val total = db.servicoDao().sumByOs(osId) + db.pecaDao().sumByOs(osId)
            db.ordemServicoDao().updateTotal(osId, total)
            txtTotal.text =
                "Total: ${brl.format((total * 100.0).roundToInt() / 100.0)}"

            switchPago.setOnCheckedChangeListener(null)
            switchPago.isChecked = os.pago
            switchPago.setOnCheckedChangeListener { _, checked ->
                lifecycleScope.launch {
                    db.ordemServicoDao().updatePago(osId, if (checked) 1 else 0)
                }
            }
        }
    }

    private fun buildListText(title: String, lines: List<String>): String {
        return if (lines.isEmpty()) "$title: vazio" else "$title:\n- ${lines.joinToString("\n- ")}"
    }

    /**
     * Busca o catálogo no servidor e mostra uma lista para o usuário escolher.
     * Ao escolher, preenche os campos (nome + valor) — sem digitar na mão.
     */
    private fun escolherDoCatalogo(tipo: String, onPick: (nome: String, valor: Double) -> Unit) {
        val config = ServerConfig(this)
        if (!config.isLoggedIn) {
            Toast.makeText(this, getString(R.string.catalogo_precisa_servidor), Toast.LENGTH_LONG).show()
            return
        }
        lifecycleScope.launch {
            val arr = try {
                if (tipo == "servico") ApiClient(config).getCatalogoServicos()
                else ApiClient(config).getCatalogoProdutos()
            } catch (e: Exception) {
                Toast.makeText(this@DetalheOSActivity, e.message ?: getString(R.string.catalogo_indisponivel), Toast.LENGTH_LONG).show()
                return@launch
            }
            if (arr.length() == 0) {
                Toast.makeText(this@DetalheOSActivity, getString(R.string.catalogo_vazio), Toast.LENGTH_LONG).show()
                return@launch
            }
            val nomes = Array(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                "${o.optString("nome")}  —  ${brl.format(o.optDouble("valor", 0.0))}"
            }
            AlertDialog.Builder(this@DetalheOSActivity)
                .setTitle(getString(R.string.catalogo_selecionar))
                .setItems(nomes) { _, which ->
                    val o = arr.getJSONObject(which)
                    onPick(o.optString("nome"), o.optDouble("valor", 0.0))
                }
                .setNegativeButton(getString(R.string.cancelar), null)
                .show()
        }
    }

    private fun showServicoDialog() {
        val layout = LinearLayoutCompat(this).apply {
            orientation = LinearLayoutCompat.VERTICAL
            setPadding(40, 20, 40, 10)
        }
        val btnCatalogo = Button(this).apply { text = getString(R.string.catalogo_selecionar) }
        val descricao = EditText(this).apply { hint = getString(R.string.descricao) }
        val valor = EditText(this).apply {
            hint = getString(R.string.valor)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        layout.addView(btnCatalogo)
        layout.addView(descricao)
        layout.addView(valor)
        btnCatalogo.setOnClickListener {
            escolherDoCatalogo("servico") { nome, v ->
                descricao.setText(nome)
                valor.setText(v.toString())
            }
        }

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.adicionar_servico))
            .setView(layout)
            .setPositiveButton(getString(R.string.salvar)) { _, _ ->
                lifecycleScope.launch {
                    db.servicoDao().insert(
                        ServicoEntity(
                            osId = osId,
                            descricao = descricao.text.toString().trim(),
                            valor = valor.text.toString().replace(",", ".").toDoubleOrNull() ?: 0.0
                        )
                    )
                    refresh()
                }
            }
            .setNegativeButton(getString(R.string.cancelar), null)
            .show()
    }

    private fun showPecaDialog() {
        val layout = LinearLayoutCompat(this).apply {
            orientation = LinearLayoutCompat.VERTICAL
            setPadding(40, 20, 40, 10)
        }
        val btnCatalogo = Button(this).apply { text = getString(R.string.catalogo_selecionar) }
        val descricao = EditText(this).apply { hint = getString(R.string.descricao) }
        val quantidade = EditText(this).apply {
            hint = getString(R.string.quantidade)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val valor = EditText(this).apply {
            hint = getString(R.string.valor)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        layout.addView(btnCatalogo)
        layout.addView(descricao)
        layout.addView(quantidade)
        layout.addView(valor)
        btnCatalogo.setOnClickListener {
            escolherDoCatalogo("produto") { nome, v ->
                descricao.setText(nome)
                if (quantidade.text.isNullOrBlank()) quantidade.setText("1")
                valor.setText(v.toString())
            }
        }

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.adicionar_peca))
            .setView(layout)
            .setPositiveButton(getString(R.string.salvar)) { _, _ ->
                lifecycleScope.launch {
                    db.pecaDao().insert(
                        PecaEntity(
                            osId = osId,
                            descricao = descricao.text.toString().trim(),
                            quantidade = quantidade.text.toString().replace(",", ".").toDoubleOrNull()
                                ?: 0.0,
                            valor = valor.text.toString().replace(",", ".").toDoubleOrNull() ?: 0.0
                        )
                    )
                    refresh()
                }
            }
            .setNegativeButton(getString(R.string.cancelar), null)
            .show()
    }

    private fun abrirVistoria(tipo: String) {
        if (veiculoIdAtual == 0) {
            Toast.makeText(this, getString(R.string.vistoria_sem_veiculo), Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(this, VistoriaActivity::class.java).apply {
            putExtra("os_id", osId)
            putExtra("veiculo_id", veiculoIdAtual)
            putExtra("tipo", tipo)
        }
        startActivity(intent)
    }

    /**
     * Publica a OS no servidor SQL e gera o link de aprovação para o cliente,
     * abrindo o WhatsApp com a mensagem pronta. Requer login na aba "Servidor".
     */
    private fun enviarParaAprovacao() {
        val config = ServerConfig(this)
        if (!config.isLoggedIn) {
            Toast.makeText(this, getString(R.string.aprovacao_precisa_servidor), Toast.LENGTH_LONG).show()
            return
        }
        Toast.makeText(this, getString(R.string.aprovacao_enviando), Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            try {
                val osServer = SyncManager(this@DetalheOSActivity).publicarOs(osId)
                val res = ApiClient(config).enviarAprovacao(osServer)
                val link = res.optString("link")
                val mensagem = res.optString("mensagem", link)
                val telefone = res.optString("telefone").filter { it.isDigit() }
                abrirWhatsApp(telefone, mensagem, link)
            } catch (e: Exception) {
                Toast.makeText(this@DetalheOSActivity, e.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun abrirWhatsApp(telefone: String, mensagem: String, link: String) {
        val texto = Uri.encode(mensagem)
        val url = if (telefone.isNotBlank()) {
            "https://wa.me/55$telefone?text=$texto"
        } else {
            "https://wa.me/?text=$texto"
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            // Sem WhatsApp: mostra o link em um diálogo para copiar/compartilhar.
            AlertDialog.Builder(this)
                .setTitle(getString(R.string.aprovacao_link_titulo))
                .setMessage(link)
                .setPositiveButton(getString(R.string.salvar), null)
                .show()
        }
    }

    private fun finalizarOs() {
        lifecycleScope.launch {
            db.ordemServicoDao().updateStatus(osId, "Finalizada")
            refresh()
        }
    }

    private fun excluirOs() {
        lifecycleScope.launch {
            val os = db.ordemServicoDao().getById(osId) ?: return@launch
            db.ordemServicoDao().delete(os)
            finish()
        }
    }

    private fun compartilharResumo() {
        lifecycleScope.launch {
            val os = db.ordemServicoDao().getById(osId) ?: return@launch
            val cliente = db.clienteDao().getById(os.clienteId)
            val veiculo = db.veiculoDao().getById(os.veiculoId)
            val servicos = db.servicoDao().getByOs(osId)
            val pecas = db.pecaDao().getByOs(osId)
            val total = db.servicoDao().sumByOs(osId) + db.pecaDao().sumByOs(osId)

            Toast.makeText(this@DetalheOSActivity, getString(R.string.gerando_pdf), Toast.LENGTH_SHORT).show()

            val pdfFile = try {
                withContext(Dispatchers.IO) {
                    val empresaManager = EmpresaConfigManager(this@DetalheOSActivity)
                    val profile = empresaManager.getProfile()
                    val empresaInfo = if (profile.temDadosParaPdf()) {
                        OsPdfHtmlExporter.EmpresaInfo(
                            nomeEmpresa = profile.nomeEmpresa,
                            nomeResponsavel = profile.nomeResponsavel,
                            endereco = profile.endereco,
                            cpfCnpj = profile.cpfCnpj,
                            telefone = profile.telefone,
                            logoDataUri = empresaManager.getLogoDataUriForPdf(),
                        )
                    } else {
                        null
                    }
                    val ctx = OsPdfHtmlExporter.OsPdfContext(
                        osId = osId,
                        data = os.data,
                        status = os.status,
                        pagoSimNao = if (os.pago) "Recebido" else "Pendente",
                        clienteNome = cliente?.nome ?: "—",
                        clienteTelefone = cliente?.telefone ?: "—",
                        clienteEmail = cliente?.email ?: "—",
                        veiculoLinha = "${veiculo?.modelo ?: "Não informado"} (${veiculo?.placa ?: "Sem placa"})",
                        descricao = os.descricao.ifBlank { "—" },
                        servicos = servicos.map {
                            OsPdfHtmlExporter.ServicoRow(it.descricao, brl.format(it.valor))
                        },
                        pecas = pecas.map {
                            OsPdfHtmlExporter.PecaRow(
                                it.descricao,
                                formatQuantidade(it.quantidade),
                                brl.format(it.valor),
                                brl.format(it.quantidade * it.valor),
                            )
                        },
                        total = brl.format(total),
                        empresa = empresaInfo,
                    )
                    val html = OsPdfHtmlExporter.buildHtml(ctx)
                    val outFile = File(cacheDir, "os_$osId.pdf")
                    outFile.delete()
                    OsPdfHtmlExporter.convertHtmlToFile(html, outFile)
                    outFile
                }
            } catch (_: Exception) {
                Toast.makeText(
                    this@DetalheOSActivity,
                    getString(R.string.erro_pdf),
                    Toast.LENGTH_LONG,
                ).show()
                return@launch
            }

            val uri = FileProvider.getUriForFile(
                this@DetalheOSActivity,
                "${packageName}.fileprovider",
                pdfFile,
            )
            PdfShareHelper.sharePdf(
                context = this@DetalheOSActivity,
                uri = uri,
                subject = "Orçamento da ordem de serviço $osId",
                clipLabel = "orcamento_os_$osId",
            )
        }
    }

    private fun formatQuantidade(value: Double): String {
        return if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
    }
}
