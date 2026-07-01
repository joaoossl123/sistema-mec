package com.joaomarcos.sistemamec.ui.gestao

import android.content.Context
import android.graphics.Color
import android.view.View
import androidx.core.content.ContextCompat
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.HorizontalBarChart
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.components.Legend
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.formatter.PercentFormatter
import com.github.mikephil.charting.formatter.ValueFormatter
import com.joaomarcos.sistemamec.R
import java.text.NumberFormat
import java.util.Locale

class GestaoChartsBinder(
    private val context: Context,
    private val pieChart: PieChart,
    private val barChart: BarChart,
    private val horizontalBarChart: HorizontalBarChart,
    private val lineChart: LineChart,
    private val emptyView: View,
) {

    private val brl: NumberFormat =
        NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"))

    private val chartColors: IntArray by lazy {
        intArrayOf(
            ContextCompat.getColor(context, R.color.primary),
            ContextCompat.getColor(context, R.color.secondary),
            ContextCompat.getColor(context, R.color.status_aberta),
            ContextCompat.getColor(context, R.color.status_finalizada),
            ContextCompat.getColor(context, R.color.error),
            ContextCompat.getColor(context, R.color.button),
        )
    }

    fun render(data: GestaoDashboardData, metrica: GestaoMetrica, tipo: GestaoTipoGrafico) {
        val slices = buildSlices(data, metrica)
        if (slices.isEmpty()) {
            hideAllCharts()
            emptyView.visibility = View.VISIBLE
            return
        }
        emptyView.visibility = View.GONE
        when (tipo) {
            GestaoTipoGrafico.PIZZA -> showPie(slices)
            GestaoTipoGrafico.BARRAS -> showBar(barChart, slices, metrica)
            GestaoTipoGrafico.BARRAS_HORIZONTAL -> showBar(horizontalBarChart, slices, metrica)
            GestaoTipoGrafico.LINHA -> showLine(slices, metrica)
        }
    }

    private fun buildSlices(data: GestaoDashboardData, metrica: GestaoMetrica): List<ChartSlice> =
        when (metrica) {
            GestaoMetrica.OS_QUANTIDADE -> listOf(
                ChartSlice(context.getString(R.string.chart_os_aberto), data.qOsAbertas.toFloat()),
                ChartSlice(context.getString(R.string.chart_os_fechada), data.qOsFechadas.toFloat()),
            )
            GestaoMetrica.FINANCEIRO_VALORES -> listOf(
                ChartSlice(context.getString(R.string.chart_em_os_abertas), data.vOsAbertas.toFloat()),
                ChartSlice(context.getString(R.string.chart_em_os_fechadas), data.vOsFechadas.toFloat()),
                ChartSlice(context.getString(R.string.chart_a_receber), data.aReceber.toFloat()),
                ChartSlice(context.getString(R.string.chart_recebidos), data.recebidos.toFloat()),
            )
            GestaoMetrica.PECAS_SERVICOS_GERAL -> listOf(
                ChartSlice(context.getString(R.string.chart_pecas), data.pecasGeral.toFloat()),
                ChartSlice(context.getString(R.string.chart_servicos), data.servicosGeral.toFloat()),
            )
            GestaoMetrica.PECAS_SERVICOS_ABERTO -> listOf(
                ChartSlice(context.getString(R.string.chart_pecas_abertas), data.pecasAberto.toFloat()),
                ChartSlice(context.getString(R.string.chart_servicos_abertas), data.servicosAberto.toFloat()),
            )
            GestaoMetrica.PECAS_SERVICOS_FECHADO -> listOf(
                ChartSlice(context.getString(R.string.chart_pecas_fechadas), data.pecasFechadas.toFloat()),
                ChartSlice(context.getString(R.string.chart_servicos_fechadas), data.servicosFechadas.toFloat()),
            )
        }.filter { it.value > 0f }

    private fun showPie(slices: List<ChartSlice>) {
        hideAllCharts()
        pieChart.visibility = View.VISIBLE
        stylePieChart(pieChart)
        val entries = slices.map { PieEntry(it.value, it.label) }
        val set = PieDataSet(entries, "").apply {
            colors = chartColors.toList()
            sliceSpace = 2f
            valueTextSize = 11f
            valueTextColor = Color.WHITE
            valueFormatter = PercentFormatter(pieChart)
        }
        pieChart.data = PieData(set)
        pieChart.invalidate()
    }

    private fun showBar(chart: BarChart, slices: List<ChartSlice>, metrica: GestaoMetrica) {
        hideAllCharts()
        chart.visibility = View.VISIBLE
        styleBarChart(chart, slices.map { it.label })
        val entries = slices.mapIndexed { i, s -> BarEntry(i.toFloat(), s.value) }
        val set = BarDataSet(entries, "").apply {
            colors = chartColors.toList()
            valueTextSize = 10f
            valueFormatter = valueFormatter(metrica)
        }
        chart.data = BarData(set).apply { barWidth = 0.55f }
        chart.invalidate()
    }

    private fun showLine(slices: List<ChartSlice>, metrica: GestaoMetrica) {
        hideAllCharts()
        lineChart.visibility = View.VISIBLE
        styleLineChart(lineChart, slices.map { it.label })
        val entries = slices.mapIndexed { i, s -> Entry(i.toFloat(), s.value) }
        val set = LineDataSet(entries, "").apply {
            color = chartColors[0]
            setCircleColor(chartColors[1])
            lineWidth = 2.5f
            circleRadius = 5f
            valueTextSize = 10f
            valueFormatter = valueFormatter(metrica)
        }
        lineChart.data = LineData(set)
        lineChart.invalidate()
    }

    private fun valueFormatter(metrica: GestaoMetrica): ValueFormatter =
        object : ValueFormatter() {
            override fun getFormattedValue(value: Float): String =
                if (metrica == GestaoMetrica.OS_QUANTIDADE) {
                    value.toInt().toString()
                } else {
                    brl.format(value.toDouble())
                }
        }

    private fun stylePieChart(chart: PieChart) {
        chart.description.isEnabled = false
        chart.setUsePercentValues(true)
        chart.setDrawEntryLabels(true)
        chart.setEntryLabelTextSize(10f)
        chart.setEntryLabelColor(ContextCompat.getColor(context, R.color.on_surface))
        chart.setHoleColor(ContextCompat.getColor(context, R.color.surface))
        chart.holeRadius = 42f
        chart.transparentCircleRadius = 48f
        chart.setDrawCenterText(true)
        chart.centerText = context.getString(R.string.gestao_grafico_centro)
        chart.setCenterTextSize(11f)
        chart.legend.orientation = Legend.LegendOrientation.VERTICAL
        chart.legend.verticalAlignment = Legend.LegendVerticalAlignment.BOTTOM
        chart.legend.horizontalAlignment = Legend.LegendHorizontalAlignment.CENTER
        chart.legend.textSize = 11f
        chart.isRotationEnabled = true
        chart.setTouchEnabled(true)
    }

    private fun styleBarChart(chart: BarChart, labels: List<String>) {
        applyAxisStyle(chart, labels)
    }

    private fun styleLineChart(chart: LineChart, labels: List<String>) {
        applyAxisStyle(chart, labels)
    }

    private fun applyAxisStyle(chart: BarChart, labels: List<String>) {
        chart.description.isEnabled = false
        chart.legend.isEnabled = false
        chart.setTouchEnabled(true)
        chart.setPinchZoom(false)
        chart.setDrawGridBackground(false)
        chart.axisRight.isEnabled = false
        chart.axisLeft.textSize = 10f
        chart.xAxis.apply {
            position = XAxis.XAxisPosition.BOTTOM
            granularity = 1f
            setDrawGridLines(false)
            valueFormatter = IndexAxisValueFormatter(labels)
            textSize = 9f
            labelRotationAngle = if (labels.any { it.length > 12 }) -25f else 0f
        }
    }

    private fun applyAxisStyle(chart: LineChart, labels: List<String>) {
        chart.description.isEnabled = false
        chart.legend.isEnabled = false
        chart.setTouchEnabled(true)
        chart.setPinchZoom(false)
        chart.setDrawGridBackground(false)
        chart.axisRight.isEnabled = false
        chart.axisLeft.textSize = 10f
        chart.xAxis.apply {
            position = XAxis.XAxisPosition.BOTTOM
            granularity = 1f
            setDrawGridLines(false)
            valueFormatter = IndexAxisValueFormatter(labels)
            textSize = 9f
            labelRotationAngle = if (labels.any { it.length > 12 }) -25f else 0f
        }
    }

    private fun hideAllCharts() {
        pieChart.visibility = View.GONE
        barChart.visibility = View.GONE
        horizontalBarChart.visibility = View.GONE
        lineChart.visibility = View.GONE
    }

    private data class ChartSlice(val label: String, val value: Float)
}
