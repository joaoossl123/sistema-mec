package com.joaomarcos.sistemamec.ui.gestao

import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.HorizontalBarChart
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.charts.PieChart
import com.joaomarcos.sistemamec.R
import com.joaomarcos.sistemamec.data.config.EmpresaConfigManager
import com.joaomarcos.sistemamec.data.db.AppDatabase
import com.joaomarcos.sistemamec.data.entity.OrdemServicoEntity
import com.joaomarcos.sistemamec.util.MoneyFormat
import com.joaomarcos.sistemamec.util.OsPdfHtmlExporter
import com.joaomarcos.sistemamec.util.PdfShareHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class GestaoFragment : Fragment(R.layout.fragment_gestao) {

    private lateinit var db: AppDatabase
    private lateinit var chartsBinder: GestaoChartsBinder

    private var dashboardData = GestaoDashboardData()
    private var metricaSelecionada = GestaoMetrica.OS_QUANTIDADE
    private var tipoSelecionado = GestaoTipoGrafico.PIZZA

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        db = AppDatabase.getInstance(requireContext())

        chartsBinder = GestaoChartsBinder(
            context = requireContext(),
            pieChart = view.findViewById(R.id.chartPizzaGestao),
            barChart = view.findViewById(R.id.chartBarrasGestao),
            horizontalBarChart = view.findViewById(R.id.chartBarrasHorizGestao),
            lineChart = view.findViewById(R.id.chartLinhaGestao),
            emptyView = view.findViewById(R.id.txtChartEmptyGestao),
        )

        setupSpinners(view)
        view.findViewById<Button>(R.id.btnAtualizarGestao).setOnClickListener { carregar(view) }
        view.findViewById<Button>(R.id.btnExportarRelatorioGestao).setOnClickListener { exportarRelatorio() }
        carregar(view)
    }

    override fun onResume() {
        super.onResume()
        view?.let { v -> if (::db.isInitialized) carregar(v) }
    }

    private fun setupSpinners(view: View) {
        val ctx = requireContext()
        val metricaSpinner = view.findViewById<Spinner>(R.id.spinnerMetricaGestao)
        val tipoSpinner = view.findViewById<Spinner>(R.id.spinnerTipoGraficoGestao)

        val metricas = GestaoMetrica.entries
        val metricaLabels = metricas.map { metricaLabel(it) }
        metricaSpinner.adapter = ArrayAdapter(ctx, R.layout.item_spinner, metricaLabels).also {
            it.setDropDownViewResource(R.layout.item_spinner)
        }
        metricaSpinner.setSelection(metricas.indexOf(metricaSelecionada))
        metricaSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, v: View?, position: Int, id: Long) {
                metricaSelecionada = metricas[position]
                atualizarGraficos()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        val tipos = GestaoTipoGrafico.entries
        val tipoLabels = tipos.map { tipoLabel(it) }
        tipoSpinner.adapter = ArrayAdapter(ctx, R.layout.item_spinner, tipoLabels).also {
            it.setDropDownViewResource(R.layout.item_spinner)
        }
        tipoSpinner.setSelection(tipos.indexOf(tipoSelecionado))
        tipoSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, v: View?, position: Int, id: Long) {
                tipoSelecionado = tipos[position]
                atualizarGraficos()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
    }

    private fun metricaLabel(metrica: GestaoMetrica): String = when (metrica) {
        GestaoMetrica.OS_QUANTIDADE -> getString(R.string.gestao_metrica_os)
        GestaoMetrica.FINANCEIRO_VALORES -> getString(R.string.gestao_metrica_financeiro)
        GestaoMetrica.PECAS_SERVICOS_GERAL -> getString(R.string.gestao_metrica_pecas_servicos)
        GestaoMetrica.PECAS_SERVICOS_ABERTO -> getString(R.string.gestao_metrica_pecas_servicos_aberto)
        GestaoMetrica.PECAS_SERVICOS_FECHADO -> getString(R.string.gestao_metrica_pecas_servicos_fechado)
    }

    private fun tipoLabel(tipo: GestaoTipoGrafico): String = when (tipo) {
        GestaoTipoGrafico.PIZZA -> getString(R.string.gestao_tipo_pizza)
        GestaoTipoGrafico.BARRAS -> getString(R.string.gestao_tipo_barras)
        GestaoTipoGrafico.BARRAS_HORIZONTAL -> getString(R.string.gestao_tipo_barras_horizontal)
        GestaoTipoGrafico.LINHA -> getString(R.string.gestao_tipo_linha)
    }

    private fun atualizarGraficos() {
        if (!::chartsBinder.isInitialized) return
        chartsBinder.render(dashboardData, metricaSelecionada, tipoSelecionado)
    }

    private fun carregar(view: View) {
        viewLifecycleOwner.lifecycleScope.launch {
            sincronizarTotaisDasOs()

            dashboardData = GestaoDashboardData(
                qOsAbertas = db.ordemServicoDao().countOsAbertas(),
                qOsFechadas = db.ordemServicoDao().countOsFechadas(),
                vOsAbertas = db.ordemServicoDao().sumValorTotalOsAbertas(),
                vOsFechadas = db.ordemServicoDao().sumValorTotalOsFechadas(),
                aReceber = db.ordemServicoDao().sumValorAReceber(),
                recebidos = db.ordemServicoDao().sumValorRecebido(),
                pecasGeral = db.pecaDao().sumValorGeral(),
                servicosGeral = db.servicoDao().sumValorGeral(),
                pecasAberto = db.pecaDao().sumValorEmOsAbertas(),
                servicosAberto = db.servicoDao().sumValorEmOsAbertas(),
                pecasFechadas = db.pecaDao().sumValorEmOsFechadas(),
                servicosFechadas = db.servicoDao().sumValorEmOsFechadas(),
            )

            val d = dashboardData
            view.findViewById<TextView>(R.id.txtOsAbertas).text =
                getString(R.string.gestao_os_abertas_fmt, d.qOsAbertas, MoneyFormat.format(d.vOsAbertas))
            view.findViewById<TextView>(R.id.txtOsFechadas).text =
                getString(R.string.gestao_os_fechadas_fmt, d.qOsFechadas, MoneyFormat.format(d.vOsFechadas))
            view.findViewById<TextView>(R.id.txtValorAbertas).text =
                getString(R.string.gestao_valor_abertas_fmt, MoneyFormat.format(d.vOsAbertas))
            view.findViewById<TextView>(R.id.txtValorFechadas).text =
                getString(R.string.gestao_valor_fechadas_fmt, MoneyFormat.format(d.vOsFechadas))
            view.findViewById<TextView>(R.id.txtAReceber).text =
                getString(R.string.gestao_a_receber_fmt, MoneyFormat.format(d.aReceber))
            view.findViewById<TextView>(R.id.txtRecebidos).text =
                getString(R.string.gestao_recebidos_fmt, MoneyFormat.format(d.recebidos))
            view.findViewById<TextView>(R.id.txtPecasGeral).text =
                getString(R.string.gestao_pecas_geral_fmt, MoneyFormat.format(d.pecasGeral))
            view.findViewById<TextView>(R.id.txtServicosGeral).text =
                getString(R.string.gestao_servicos_geral_fmt, MoneyFormat.format(d.servicosGeral))
            view.findViewById<TextView>(R.id.txtPecasAberto).text =
                getString(R.string.gestao_pecas_aberto_fmt, MoneyFormat.format(d.pecasAberto))
            view.findViewById<TextView>(R.id.txtServicosAberto).text =
                getString(R.string.gestao_servicos_aberto_fmt, MoneyFormat.format(d.servicosAberto))
            view.findViewById<TextView>(R.id.txtPecasFechadas).text =
                getString(R.string.gestao_pecas_fechadas_fmt, MoneyFormat.format(d.pecasFechadas))
            view.findViewById<TextView>(R.id.txtServicosFechadas).text =
                getString(R.string.gestao_servicos_fechadas_fmt, MoneyFormat.format(d.servicosFechadas))

            atualizarGraficos()
        }
    }

    private fun exportarRelatorio() {
        val ctx = requireContext()
        Toast.makeText(ctx, getString(R.string.gerando_pdf), Toast.LENGTH_SHORT).show()

        viewLifecycleOwner.lifecycleScope.launch {
            val clienteDesconhecido = getString(R.string.cliente_desconhecido)
            val veiculoDesconhecido = getString(R.string.veiculo_desconhecido)

            val pdfFile = try {
                withContext(Dispatchers.IO) {
                    sincronizarTotaisDasOs()

                    val abertas = db.ordemServicoDao().getAbertas()
                    val fechadas = db.ordemServicoDao().getFechadas()
                    val resumo = OsPdfHtmlExporter.GestaoResumo(
                        qOsAbertas = abertas.size.toString(),
                        qOsFechadas = fechadas.size.toString(),
                        totalOsAbertas = MoneyFormat.format(db.ordemServicoDao().sumValorTotalOsAbertas()),
                        totalOsFechadas = MoneyFormat.format(db.ordemServicoDao().sumValorTotalOsFechadas()),
                        pecasAbertas = MoneyFormat.format(db.pecaDao().sumValorEmOsAbertas()),
                        servicosAbertas = MoneyFormat.format(db.servicoDao().sumValorEmOsAbertas()),
                        pecasFechadas = MoneyFormat.format(db.pecaDao().sumValorEmOsFechadas()),
                        servicosFechadas = MoneyFormat.format(db.servicoDao().sumValorEmOsFechadas()),
                        pecasGeral = MoneyFormat.format(db.pecaDao().sumValorGeral()),
                        servicosGeral = MoneyFormat.format(db.servicoDao().sumValorGeral()),
                        aReceber = MoneyFormat.format(db.ordemServicoDao().sumValorAReceber()),
                        recebidos = MoneyFormat.format(db.ordemServicoDao().sumValorRecebido()),
                    )

                    val empresaManager = EmpresaConfigManager(ctx)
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

                    val dataGeracao = LocalDate.now()
                        .format(DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("pt-BR")))

                    val pdfContext = OsPdfHtmlExporter.GestaoPdfContext(
                        dataGeracao = dataGeracao,
                        resumo = resumo,
                        osAbertas = abertas.map { montarDetalheOs(it, clienteDesconhecido, veiculoDesconhecido) },
                        osFechadas = fechadas.map { montarDetalheOs(it, clienteDesconhecido, veiculoDesconhecido) },
                        empresa = empresaInfo,
                    )

                    val html = OsPdfHtmlExporter.buildGestaoHtml(pdfContext)
                    val outFile = File(ctx.cacheDir, "relatorio_gestao.pdf")
                    outFile.delete()
                    OsPdfHtmlExporter.convertHtmlToFile(html, outFile)
                    outFile
                }
            } catch (_: Exception) {
                Toast.makeText(ctx, getString(R.string.erro_pdf), Toast.LENGTH_LONG).show()
                return@launch
            }

            val uri = FileProvider.getUriForFile(
                ctx,
                "${ctx.packageName}.fileprovider",
                pdfFile,
            )
            PdfShareHelper.sharePdf(
                context = ctx,
                uri = uri,
                subject = getString(R.string.relatorio_gestao_assunto),
                clipLabel = "relatorio_gestao",
            )
        }
    }

    private suspend fun montarDetalheOs(
        os: OrdemServicoEntity,
        clienteDesconhecido: String,
        veiculoDesconhecido: String,
    ): OsPdfHtmlExporter.GestaoOsDetalhe {
        val cliente = db.clienteDao().getById(os.clienteId)
        val veiculo = db.veiculoDao().getById(os.veiculoId)
        val servicos = db.servicoDao().getByOs(os.id)
        val pecas = db.pecaDao().getByOs(os.id)
        val totalServicos = db.servicoDao().sumByOs(os.id)
        val totalPecas = db.pecaDao().sumByOs(os.id)
        val totalOs = totalServicos + totalPecas

        return OsPdfHtmlExporter.GestaoOsDetalhe(
            osId = os.id,
            data = os.data,
            status = os.status,
            pagoSimNao = if (os.pago) "Recebido" else "Pendente",
            clienteNome = cliente?.nome ?: clienteDesconhecido,
            veiculoLinha = "${veiculo?.modelo ?: veiculoDesconhecido} (${veiculo?.placa ?: "—"})",
            servicos = servicos.map {
                OsPdfHtmlExporter.ServicoRow(it.descricao, MoneyFormat.format(it.valor))
            },
            pecas = pecas.map {
                OsPdfHtmlExporter.PecaRow(
                    descricao = it.descricao,
                    qtd = formatQuantidade(it.quantidade),
                    unit = MoneyFormat.format(it.valor),
                    subtotal = MoneyFormat.format(it.quantidade * it.valor),
                )
            },
            totalServicos = MoneyFormat.format(totalServicos),
            totalPecas = MoneyFormat.format(totalPecas),
            totalOs = MoneyFormat.format(totalOs),
        )
    }

    private suspend fun sincronizarTotaisDasOs() {
        for (os in db.ordemServicoDao().getAll()) {
            val t = db.servicoDao().sumByOs(os.id) + db.pecaDao().sumByOs(os.id)
            db.ordemServicoDao().updateTotal(os.id, t)
        }
    }

    private fun formatQuantidade(value: Double): String {
        return if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
    }
}
