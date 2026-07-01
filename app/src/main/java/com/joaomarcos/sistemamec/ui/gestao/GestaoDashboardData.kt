package com.joaomarcos.sistemamec.ui.gestao

data class GestaoDashboardData(
    val qOsAbertas: Int = 0,
    val qOsFechadas: Int = 0,
    val vOsAbertas: Double = 0.0,
    val vOsFechadas: Double = 0.0,
    val aReceber: Double = 0.0,
    val recebidos: Double = 0.0,
    val pecasGeral: Double = 0.0,
    val servicosGeral: Double = 0.0,
    val pecasAberto: Double = 0.0,
    val servicosAberto: Double = 0.0,
    val pecasFechadas: Double = 0.0,
    val servicosFechadas: Double = 0.0,
)

enum class GestaoMetrica {
    OS_QUANTIDADE,
    FINANCEIRO_VALORES,
    PECAS_SERVICOS_GERAL,
    PECAS_SERVICOS_ABERTO,
    PECAS_SERVICOS_FECHADO,
}

enum class GestaoTipoGrafico {
    PIZZA,
    BARRAS,
    BARRAS_HORIZONTAL,
    LINHA,
}
