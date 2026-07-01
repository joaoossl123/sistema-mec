package com.joaomarcos.sistemamec.util

import com.itextpdf.html2pdf.ConverterProperties
import com.itextpdf.html2pdf.HtmlConverter
import com.itextpdf.html2pdf.resolver.font.DefaultFontProvider
import com.itextpdf.layout.font.FontProvider
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets

/**
 * Gera PDF da OS a partir de HTML/CSS usando iText pdfHTML (artefato Maven [html2pdf]).
 * @see [iText pdfHTML](https://itextpdf.com/products/convert-html-css-to-pdf-pdfhtml)
 */
object OsPdfHtmlExporter {

    data class EmpresaInfo(
        val nomeEmpresa: String,
        val nomeResponsavel: String,
        val endereco: String = "",
        val cpfCnpj: String = "",
        val telefone: String = "",
        val logoDataUri: String? = null,
    )

    data class ServicoRow(val descricao: String, val valor: String)

    data class PecaRow(val descricao: String, val qtd: String, val unit: String, val subtotal: String)

    data class OsPdfContext(
        val osId: Int,
        val data: String,
        val status: String,
        val pagoSimNao: String,
        val clienteNome: String,
        val clienteTelefone: String,
        val clienteEmail: String,
        val veiculoLinha: String,
        val descricao: String,
        val servicos: List<ServicoRow>,
        val pecas: List<PecaRow>,
        val total: String,
        val empresa: EmpresaInfo? = null,
    )

    data class GestaoResumo(
        val qOsAbertas: String,
        val qOsFechadas: String,
        val totalOsAbertas: String,
        val totalOsFechadas: String,
        val pecasAbertas: String,
        val servicosAbertas: String,
        val pecasFechadas: String,
        val servicosFechadas: String,
        val pecasGeral: String,
        val servicosGeral: String,
        val aReceber: String,
        val recebidos: String,
    )

    data class GestaoOsDetalhe(
        val osId: Int,
        val data: String,
        val status: String,
        val pagoSimNao: String,
        val clienteNome: String,
        val veiculoLinha: String,
        val servicos: List<ServicoRow>,
        val pecas: List<PecaRow>,
        val totalServicos: String,
        val totalPecas: String,
        val totalOs: String,
    )

    data class GestaoPdfContext(
        val dataGeracao: String,
        val resumo: GestaoResumo,
        val osAbertas: List<GestaoOsDetalhe>,
        val osFechadas: List<GestaoOsDetalhe>,
        val empresa: EmpresaInfo? = null,
    )

    fun buildHtml(ctx: OsPdfContext): String {
        val servRows = if (ctx.servicos.isEmpty()) {
            """<tr><td colspan="2" class="muted">Nenhum serviço registrado.</td></tr>"""
        } else {
            ctx.servicos.joinToString(separator = "") { r ->
                """<tr><td>${r.descricao.htmlEsc()}</td><td class="right">${r.valor.htmlEsc()}</td></tr>"""
            }
        }
        val pecRows = if (ctx.pecas.isEmpty()) {
            """<tr><td colspan="4" class="muted">Nenhuma peça/produto registrado.</td></tr>"""
        } else {
            ctx.pecas.joinToString(separator = "") { r ->
                """<tr><td>${r.descricao.htmlEsc()}</td><td class="right">${r.qtd.htmlEsc()}</td>""" +
                    """<td class="right">${r.unit.htmlEsc()}</td><td class="right">${r.subtotal.htmlEsc()}</td></tr>"""
            }
        }
        val descHtml = ctx.descricao.htmlEsc().replace("\n", "<br/>")
        val headerHtml = buildHeaderHtml(ctx)
        val footerEmpresa = ctx.empresa?.nomeEmpresa?.takeIf { it.isNotBlank() } ?: "Sistema Mecânico"

        return """
<!DOCTYPE html>
<html lang="pt-BR">
<head>
<meta charset="utf-8" />
<style>
@page { size: A4; margin: 18mm 20mm; }
html, body { font-family: Helvetica, Arial, sans-serif; font-size: 10.5pt; color: #1a1a1a; line-height: 1.4; }
.header { border-bottom: 2pt solid #1565C0; padding-bottom: 10pt; margin-bottom: 14pt; }
.header-table { width: 100%; border-collapse: collapse; }
.header-table td { vertical-align: middle; border: none; padding: 0; }
.logo-cell { width: 72pt; padding-right: 12pt; }
.logo-box { width: 64pt; height: 64pt; border: 1pt solid #e0e4eb; border-radius: 6pt; overflow: hidden; text-align: center; }
.logo-box img { max-width: 60pt; max-height: 60pt; margin-top: 2pt; }
.logo-placeholder { width: 64pt; height: 64pt; background: #f0f4f8; border: 1pt solid #e0e4eb; border-radius: 6pt; }
.company-name { font-size: 16pt; font-weight: bold; color: #1565C0; margin: 0; line-height: 1.2; }
.company-responsavel { font-size: 10pt; color: #444; margin-top: 4pt; }
.company-meta { font-size: 9pt; color: #555; margin-top: 2pt; line-height: 1.35; }
.doc-cell { text-align: right; width: 38%; }
.doc-badge { display: inline-block; background: #1565C0; color: #fff; font-size: 9pt; font-weight: bold; letter-spacing: 0.5pt; padding: 4pt 10pt; border-radius: 4pt; }
.doc-os { font-size: 11pt; font-weight: bold; margin-top: 6pt; color: #222; }
.doc-meta { font-size: 9pt; color: #555; margin-top: 3pt; }
.section-title { font-size: 11pt; font-weight: bold; color: #1565C0; margin: 14pt 0 6pt; padding-bottom: 3pt; border-bottom: 1pt solid #ddd; }
.info-grid { width: 100%; border-collapse: collapse; margin-bottom: 4pt; }
.info-grid td { padding: 3pt 8pt 3pt 0; vertical-align: top; font-size: 10pt; border: none; }
.info-label { color: #666; width: 90pt; }
.info-value { color: #222; font-weight: 500; }
table.data { width: 100%; border-collapse: collapse; margin-top: 4pt; }
table.data th, table.data td { border: 1pt solid #ddd; padding: 5pt 7pt; vertical-align: top; }
table.data th { background: #f5f7fa; text-align: left; font-size: 9.5pt; color: #333; }
td.muted { color: #666; font-style: italic; border: 1pt solid #eee; }
.right { text-align: right; }
.total-box { margin-top: 14pt; padding: 10pt 12pt; background: #f5f7fa; border: 1pt solid #ddd; border-radius: 4pt; text-align: right; }
.total-label { font-size: 10pt; color: #555; }
.total-value { font-size: 15pt; font-weight: bold; color: #1565C0; margin-top: 2pt; }
.footer { margin-top: 20pt; padding-top: 8pt; border-top: 1pt solid #ddd; font-size: 8.5pt; color: #777; text-align: center; }
</style>
</head>
<body>
$headerHtml
<table class="info-grid">
<tr><td class="info-label">Cliente</td><td class="info-value">${ctx.clienteNome.htmlEsc()}</td></tr>
<tr><td class="info-label">Telefone</td><td class="info-value">${ctx.clienteTelefone.htmlEsc()}</td></tr>
<tr><td class="info-label">E-mail</td><td class="info-value">${ctx.clienteEmail.htmlEsc()}</td></tr>
<tr><td class="info-label">Veículo</td><td class="info-value">${ctx.veiculoLinha.htmlEsc()}</td></tr>
<tr><td class="info-label">Status</td><td class="info-value">${ctx.status.htmlEsc()} · Pagamento: ${ctx.pagoSimNao.htmlEsc()}</td></tr>
</table>
<p class="section-title">Descrição do atendimento</p>
<p style="margin-bottom: 6pt;">$descHtml</p>
<p class="section-title">Serviços</p>
<table class="data">
<thead><tr><th>Descrição</th><th class="right">Valor</th></tr></thead>
<tbody>$servRows</tbody>
</table>
<p class="section-title">Peças / produtos</p>
<table class="data">
<thead><tr><th>Descrição</th><th class="right">Qtd</th><th class="right">Unit.</th><th class="right">Subtotal</th></tr></thead>
<tbody>$pecRows</tbody>
</table>
<div class="total-box">
<p class="total-label">Valor total do orçamento</p>
<p class="total-value">${ctx.total.htmlEsc()}</p>
</div>
<p class="footer">Documento gerado por ${footerEmpresa.htmlEsc()} · Orçamento válido conforme condições acordadas com o cliente.</p>
</body>
</html>
        """.trimIndent()
    }

    fun buildGestaoHtml(ctx: GestaoPdfContext): String {
        val headerHtml = buildGestaoHeaderHtml(ctx)
        val resumo = ctx.resumo
        val abertasHtml = buildGestaoOsSection(
            titulo = "Ordens de serviço em aberto",
            lista = ctx.osAbertas,
            totalPecas = resumo.pecasAbertas,
            totalServicos = resumo.servicosAbertas,
            totalGeral = resumo.totalOsAbertas,
            quantidade = resumo.qOsAbertas,
        )
        val fechadasHtml = buildGestaoOsSection(
            titulo = "Ordens de serviço fechadas",
            lista = ctx.osFechadas,
            totalPecas = resumo.pecasFechadas,
            totalServicos = resumo.servicosFechadas,
            totalGeral = resumo.totalOsFechadas,
            quantidade = resumo.qOsFechadas,
        )
        val footerEmpresa = ctx.empresa?.nomeEmpresa?.takeIf { it.isNotBlank() } ?: "Sistema Mecânico"

        return """
<!DOCTYPE html>
<html lang="pt-BR">
<head>
<meta charset="utf-8" />
<style>
@page { size: A4; margin: 18mm 20mm; }
html, body { font-family: Helvetica, Arial, sans-serif; font-size: 10.5pt; color: #1a1a1a; line-height: 1.4; }
.header { border-bottom: 2pt solid #1565C0; padding-bottom: 10pt; margin-bottom: 14pt; }
.header-table { width: 100%; border-collapse: collapse; }
.header-table td { vertical-align: middle; border: none; padding: 0; }
.logo-cell { width: 72pt; padding-right: 12pt; }
.logo-box { width: 64pt; height: 64pt; border: 1pt solid #e0e4eb; border-radius: 6pt; overflow: hidden; text-align: center; }
.logo-box img { max-width: 60pt; max-height: 60pt; margin-top: 2pt; }
.logo-placeholder { width: 64pt; height: 64pt; background: #f0f4f8; border: 1pt solid #e0e4eb; border-radius: 6pt; }
.company-name { font-size: 16pt; font-weight: bold; color: #1565C0; margin: 0; line-height: 1.2; }
.company-responsavel { font-size: 10pt; color: #444; margin-top: 4pt; }
.company-meta { font-size: 9pt; color: #555; margin-top: 2pt; line-height: 1.35; }
.doc-cell { text-align: right; width: 38%; }
.doc-badge { display: inline-block; background: #1565C0; color: #fff; font-size: 9pt; font-weight: bold; letter-spacing: 0.5pt; padding: 4pt 10pt; border-radius: 4pt; }
.doc-meta { font-size: 9pt; color: #555; margin-top: 6pt; }
.section-title { font-size: 11pt; font-weight: bold; color: #1565C0; margin: 14pt 0 6pt; padding-bottom: 3pt; border-bottom: 1pt solid #ddd; }
table.data { width: 100%; border-collapse: collapse; margin-top: 4pt; }
table.data th, table.data td { border: 1pt solid #ddd; padding: 5pt 7pt; vertical-align: top; }
table.data th { background: #f5f7fa; text-align: left; font-size: 9.5pt; color: #333; }
table.resumo { width: 100%; border-collapse: collapse; margin-top: 4pt; }
table.resumo th, table.resumo td { border: 1pt solid #ddd; padding: 5pt 7pt; }
table.resumo th { background: #f5f7fa; text-align: left; font-size: 9.5pt; }
td.muted { color: #666; font-style: italic; border: 1pt solid #eee; }
.right { text-align: right; }
.os-block { margin-top: 10pt; padding: 8pt 10pt; border: 1pt solid #e0e4eb; border-radius: 4pt; page-break-inside: avoid; }
.os-title { font-size: 10.5pt; font-weight: bold; color: #222; margin: 0 0 4pt; }
.os-meta { font-size: 9pt; color: #555; margin: 0 0 6pt; }
.subsection { font-size: 9.5pt; font-weight: bold; color: #444; margin: 8pt 0 3pt; }
.os-totals { margin-top: 6pt; text-align: right; font-size: 9.5pt; }
.os-totals p { margin: 2pt 0; }
.os-total-final { font-weight: bold; color: #1565C0; font-size: 10.5pt; }
.section-total { margin-top: 10pt; padding: 8pt 10pt; background: #f5f7fa; border: 1pt solid #ddd; border-radius: 4pt; text-align: right; }
.section-total p { margin: 2pt 0; font-size: 9.5pt; }
.section-total-final { font-weight: bold; color: #1565C0; font-size: 11pt; }
.footer { margin-top: 20pt; padding-top: 8pt; border-top: 1pt solid #ddd; font-size: 8.5pt; color: #777; text-align: center; }
</style>
</head>
<body>
$headerHtml
<p class="section-title">Resumo gerencial</p>
<table class="resumo">
<thead><tr><th>Indicador</th><th class="right">Valor</th></tr></thead>
<tbody>
<tr><td>OS em aberto (quantidade)</td><td class="right">${resumo.qOsAbertas.htmlEsc()}</td></tr>
<tr><td>OS em aberto (valor total)</td><td class="right">${resumo.totalOsAbertas.htmlEsc()}</td></tr>
<tr><td>Peças em OS abertas</td><td class="right">${resumo.pecasAbertas.htmlEsc()}</td></tr>
<tr><td>Mão de obra em OS abertas</td><td class="right">${resumo.servicosAbertas.htmlEsc()}</td></tr>
<tr><td>OS fechadas (quantidade)</td><td class="right">${resumo.qOsFechadas.htmlEsc()}</td></tr>
<tr><td>OS fechadas (valor total)</td><td class="right">${resumo.totalOsFechadas.htmlEsc()}</td></tr>
<tr><td>Peças em OS fechadas</td><td class="right">${resumo.pecasFechadas.htmlEsc()}</td></tr>
<tr><td>Mão de obra em OS fechadas</td><td class="right">${resumo.servicosFechadas.htmlEsc()}</td></tr>
<tr><td>Produtos / peças (geral)</td><td class="right">${resumo.pecasGeral.htmlEsc()}</td></tr>
<tr><td>Serviços / mão de obra (geral)</td><td class="right">${resumo.servicosGeral.htmlEsc()}</td></tr>
<tr><td>A receber (fechadas, não pagas)</td><td class="right">${resumo.aReceber.htmlEsc()}</td></tr>
<tr><td>Valores recebidos</td><td class="right">${resumo.recebidos.htmlEsc()}</td></tr>
</tbody>
</table>
$abertasHtml
$fechadasHtml
<p class="footer">Documento gerado por ${footerEmpresa.htmlEsc()} · Relatório gerencial com detalhamento por ordem de serviço.</p>
</body>
</html>
        """.trimIndent()
    }

    private fun buildGestaoHeaderHtml(ctx: GestaoPdfContext): String {
        val emp = ctx.empresa
        val nomeEmpresa = emp?.nomeEmpresa?.takeIf { it.isNotBlank() } ?: "Oficina Mecânica"
        val responsavel = emp?.nomeResponsavel?.takeIf { it.isNotBlank() }
        val logoHtml = if (!emp?.logoDataUri.isNullOrBlank()) {
            val uri = emp!!.logoDataUri!!
            """<div class="logo-box"><img src="$uri" alt="Logo"/></div>"""
        } else {
            """<div class="logo-placeholder"></div>"""
        }
        val responsavelHtml = if (responsavel != null) {
            """<p class="company-responsavel">Responsável: ${responsavel.htmlEsc()}</p>"""
        } else {
            ""
        }
        val metaLines = buildList {
            emp?.endereco?.takeIf { it.isNotBlank() }?.let { add(it) }
            emp?.cpfCnpj?.takeIf { it.isNotBlank() }?.let { add("CPF/CNPJ: $it") }
            emp?.telefone?.takeIf { it.isNotBlank() }?.let { add("Tel: $it") }
        }
        val metaHtml = if (metaLines.isEmpty()) {
            ""
        } else {
            metaLines.joinToString(separator = "<br/>") { it.htmlEsc() }
                .let { """<p class="company-meta">$it</p>""" }
        }

        return """
<div class="header">
<table class="header-table">
<tr>
<td class="logo-cell">$logoHtml</td>
<td>
<p class="company-name">${nomeEmpresa.htmlEsc()}</p>
$responsavelHtml
$metaHtml
</td>
<td class="doc-cell">
<span class="doc-badge">RELATÓRIO GERENCIAL</span>
<p class="doc-meta">Emitido em: ${ctx.dataGeracao.htmlEsc()}</p>
</td>
</tr>
</table>
</div>
        """.trimIndent()
    }

    private fun buildGestaoOsSection(
        titulo: String,
        lista: List<GestaoOsDetalhe>,
        totalPecas: String,
        totalServicos: String,
        totalGeral: String,
        quantidade: String,
    ): String {
        val osBlocks = if (lista.isEmpty()) {
            """<p class="muted" style="font-style: italic; color: #666;">Nenhuma ordem de serviço nesta categoria.</p>"""
        } else {
            lista.joinToString(separator = "") { os -> buildGestaoOsBlock(os) }
        }
        return """
<p class="section-title">${titulo.htmlEsc()} (${quantidade.htmlEsc()})</p>
$osBlocks
<div class="section-total">
<p>Total peças/produtos: ${totalPecas.htmlEsc()}</p>
<p>Total mão de obra: ${totalServicos.htmlEsc()}</p>
<p class="section-total-final">Total geral: ${totalGeral.htmlEsc()}</p>
</div>
        """.trimIndent()
    }

    private fun buildGestaoOsBlock(os: GestaoOsDetalhe): String {
        val servRows = if (os.servicos.isEmpty()) {
            """<tr><td colspan="2" class="muted">Nenhum serviço registrado.</td></tr>"""
        } else {
            os.servicos.joinToString(separator = "") { r ->
                """<tr><td>${r.descricao.htmlEsc()}</td><td class="right">${r.valor.htmlEsc()}</td></tr>"""
            }
        }
        val pecRows = if (os.pecas.isEmpty()) {
            """<tr><td colspan="4" class="muted">Nenhuma peça/produto registrado.</td></tr>"""
        } else {
            os.pecas.joinToString(separator = "") { r ->
                """<tr><td>${r.descricao.htmlEsc()}</td><td class="right">${r.qtd.htmlEsc()}</td>""" +
                    """<td class="right">${r.unit.htmlEsc()}</td><td class="right">${r.subtotal.htmlEsc()}</td></tr>"""
            }
        }
        return """
<div class="os-block">
<p class="os-title">OS nº ${os.osId} · ${os.status.htmlEsc()}</p>
<p class="os-meta">Data: ${os.data.htmlEsc()} · Cliente: ${os.clienteNome.htmlEsc()} · Veículo: ${os.veiculoLinha.htmlEsc()} · Pagamento: ${os.pagoSimNao.htmlEsc()}</p>
<p class="subsection">Mão de obra / serviços</p>
<table class="data">
<thead><tr><th>Descrição</th><th class="right">Valor</th></tr></thead>
<tbody>$servRows</tbody>
</table>
<p class="subsection">Peças / produtos</p>
<table class="data">
<thead><tr><th>Descrição</th><th class="right">Qtd</th><th class="right">Unit.</th><th class="right">Subtotal</th></tr></thead>
<tbody>$pecRows</tbody>
</table>
<div class="os-totals">
<p>Mão de obra: ${os.totalServicos.htmlEsc()}</p>
<p>Produtos: ${os.totalPecas.htmlEsc()}</p>
<p class="os-total-final">Total da OS: ${os.totalOs.htmlEsc()}</p>
</div>
</div>
        """.trimIndent()
    }

    private fun buildHeaderHtml(ctx: OsPdfContext): String {
        val emp = ctx.empresa
        val nomeEmpresa = emp?.nomeEmpresa?.takeIf { it.isNotBlank() } ?: "Oficina Mecânica"
        val responsavel = emp?.nomeResponsavel?.takeIf { it.isNotBlank() }
        val logoHtml = if (!emp?.logoDataUri.isNullOrBlank()) {
            val uri = emp!!.logoDataUri!!
            """<div class="logo-box"><img src="$uri" alt="Logo"/></div>"""
        } else {
            """<div class="logo-placeholder"></div>"""
        }
        val responsavelHtml = if (responsavel != null) {
            """<p class="company-responsavel">Responsável: ${responsavel.htmlEsc()}</p>"""
        } else {
            ""
        }
        val metaLines = buildList {
            emp?.endereco?.takeIf { it.isNotBlank() }?.let { add(it) }
            emp?.cpfCnpj?.takeIf { it.isNotBlank() }?.let { add("CPF/CNPJ: $it") }
            emp?.telefone?.takeIf { it.isNotBlank() }?.let { add("Tel: $it") }
        }
        val metaHtml = if (metaLines.isEmpty()) {
            ""
        } else {
            metaLines.joinToString(separator = "<br/>") { it.htmlEsc() }
                .let { """<p class="company-meta">$it</p>""" }
        }

        return """
<div class="header">
<table class="header-table">
<tr>
<td class="logo-cell">$logoHtml</td>
<td>
<p class="company-name">${nomeEmpresa.htmlEsc()}</p>
$responsavelHtml
$metaHtml
</td>
<td class="doc-cell">
<span class="doc-badge">ORÇAMENTO</span>
<p class="doc-os">OS nº ${ctx.osId}</p>
<p class="doc-meta">Data: ${ctx.data.htmlEsc()}</p>
</td>
</tr>
</table>
</div>
        """.trimIndent()
    }

    fun convertHtmlToFile(html: String, file: File) {
        file.parentFile?.mkdirs()
        val props = ConverterProperties()
        val fonts: FontProvider = DefaultFontProvider(true, true, false)
        props.fontProvider = fonts
        FileOutputStream(file).use { out ->
            HtmlConverter.convertToPdf(
                ByteArrayInputStream(html.toByteArray(StandardCharsets.UTF_8)),
                out,
                props,
            )
        }
    }

    private fun String.htmlEsc(): String = this
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")
}
