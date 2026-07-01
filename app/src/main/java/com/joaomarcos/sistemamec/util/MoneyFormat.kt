package com.joaomarcos.sistemamec.util

import java.text.NumberFormat
import java.util.Locale

object MoneyFormat {
    private val brl: NumberFormat =
        NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"))

    fun format(value: Double): String = brl.format(value)

    fun formatRounded(value: Double): String =
        brl.format(((value * 100.0).toLong() / 100.0))
}
