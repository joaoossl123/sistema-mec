package com.joaomarcos.sistemamec.util

import org.junit.Assert.assertTrue
import org.junit.Test

class OsPdfHtmlExporterTest {

    @Test
    fun buildHtml_escapeCamposTextuais() {
        val html = OsPdfHtmlExporter.buildHtml(
            OsPdfHtmlExporter.OsPdfContext(
                osId = 10,
                data = "2026-04-30",
                status = "Aberta",
                pagoSimNao = "Pendente",
                clienteNome = "<Cliente & Filhos>",
                clienteTelefone = "11999999999",
                clienteEmail = "teste@oficina.com",
                veiculoLinha = "Corsa <1.0>",
                descricao = "Troca de óleo\nFiltro & revisão",
                servicos = listOf(OsPdfHtmlExporter.ServicoRow("Mão de obra <A>", "R$ 120,00")),
                pecas = listOf(
                    OsPdfHtmlExporter.PecaRow(
                        descricao = "Filtro & óleo",
                        qtd = "1",
                        unit = "R$ 35,00",
                        subtotal = "R$ 35,00",
                    )
                ),
                total = "R$ 155,00",
                empresa = OsPdfHtmlExporter.EmpresaInfo(
                    nomeEmpresa = "Oficina & Cia",
                    nomeResponsavel = "João <Silva>",
                    endereco = "Rua A, 123",
                    cpfCnpj = "12.345.678/0001-90",
                    telefone = "(11) 99999-9999",
                ),
            )
        )

        assertTrue(html.contains("&lt;Cliente &amp; Filhos&gt;"))
        assertTrue(html.contains("Troca de óleo<br/>Filtro &amp; revisão"))
        assertTrue(html.contains("Mão de obra &lt;A&gt;"))
        assertTrue(html.contains("Oficina &amp; Cia"))
        assertTrue(html.contains("João &lt;Silva&gt;"))
        assertTrue(html.contains("12.345.678/0001-90"))
        assertTrue(html.contains("(11) 99999-9999"))
    }

    @Test
    fun buildHtml_incluiMarcacaoOrcamentoEMensagensDeListaVazia() {
        val html = OsPdfHtmlExporter.buildHtml(
            OsPdfHtmlExporter.OsPdfContext(
                osId = 99,
                data = "2026-04-30",
                status = "Aberta",
                pagoSimNao = "Pendente",
                clienteNome = "Cliente Teste",
                clienteTelefone = "—",
                clienteEmail = "—",
                veiculoLinha = "Sem veículo",
                descricao = "",
                servicos = emptyList(),
                pecas = emptyList(),
                total = "R$ 0,00",
            )
        )

        assertTrue(html.contains("ORÇAMENTO"))
    @Test
    fun buildGestaoHtml_incluiResumoESecoes() {
        val html = OsPdfHtmlExporter.buildGestaoHtml(
            OsPdfHtmlExporter.GestaoPdfContext(
                dataGeracao = "16/06/2026",
                resumo = OsPdfHtmlExporter.GestaoResumo(
                    qOsAbertas = "2",
                    qOsFechadas = "1",
                    totalOsAbertas = "R$ 500,00",
                    totalOsFechadas = "R$ 300,00",
                    pecasAbertas = "R$ 200,00",
                    servicosAbertas = "R$ 300,00",
                    pecasFechadas = "R$ 100,00",
                    servicosFechadas = "R$ 200,00",
                    pecasGeral = "R$ 300,00",
                    servicosGeral = "R$ 500,00",
                    aReceber = "R$ 300,00",
                    recebidos = "R$ 0,00",
                ),
                osAbertas = listOf(
                    OsPdfHtmlExporter.GestaoOsDetalhe(
                        osId = 1,
                        data = "2026-06-01",
                        status = "Aberta",
                        pagoSimNao = "Pendente",
                        clienteNome = "Cliente A",
                        veiculoLinha = "Gol (ABC1D23)",
                        servicos = listOf(OsPdfHtmlExporter.ServicoRow("Revisão", "R$ 150,00")),
                        pecas = listOf(
                            OsPdfHtmlExporter.PecaRow("Óleo", "2", "R$ 25,00", "R$ 50,00"),
                        ),
                        totalServicos = "R$ 150,00",
                        totalPecas = "R$ 50,00",
                        totalOs = "R$ 200,00",
                    ),
                ),
                osFechadas = emptyList(),
            ),
        )

        assertTrue(html.contains("RELATÓRIO GERENCIAL"))
        assertTrue(html.contains("Resumo gerencial"))
        assertTrue(html.contains("Ordens de serviço em aberto"))
        assertTrue(html.contains("Ordens de serviço fechadas"))
        assertTrue(html.contains("Mão de obra: R$ 150,00"))
        assertTrue(html.contains("Total da OS: R$ 200,00"))
        assertTrue(html.contains("Nenhuma ordem de serviço nesta categoria."))
    }
}
