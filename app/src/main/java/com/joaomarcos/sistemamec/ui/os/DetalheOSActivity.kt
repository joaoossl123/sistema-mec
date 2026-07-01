package com.joaomarcos.sistemamec.ui.os

import android.app.AlertDialog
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
    private lateinit var switchPago: Switch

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
        switchPago = findViewById(R.id.switchPago)

        findViewById<Button>(R.id.btnAdicionarServico).setOnClickListener { showServicoDialog() }
        findViewById<Button>(R.id.btnAdicionarPeca).setOnClickListener { showPecaDialog() }
        findViewById<Button>(R.id.btnExportarPdf).setOnClickListener { compartilharResumo() }
        findViewById<Button>(R.id.btnFinalizar).setOnClickListener { finalizarOs() }
        findViewById<Button>(R.id.btnExcluirOs).setOnClickListener { excluirOs() }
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

    private fun showServicoDialog() {
        val layout = LinearLayoutCompat(this).apply {
            orientation = LinearLayoutCompat.VERTICAL
            setPadding(40, 20, 40, 10)
        }
        val descricao = EditText(this).apply { hint = getString(R.string.descricao) }
        val valor = EditText(this).apply {
            hint = getString(R.string.valor)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        layout.addView(descricao)
        layout.addView(valor)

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
        layout.addView(descricao)
        layout.addView(quantidade)
        layout.addView(valor)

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
