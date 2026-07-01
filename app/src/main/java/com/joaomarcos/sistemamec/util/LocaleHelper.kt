package com.joaomarcos.sistemamec.util

import android.content.Context
import android.os.Build
import java.util.Locale

object LocaleHelper {

    private val PT_BR: Locale = Locale.forLanguageTag("pt-BR")

    fun wrap(context: Context): Context {
        Locale.setDefault(PT_BR)
        val config = context.resources.configuration
        config.setLocale(PT_BR)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            config.setLocales(android.os.LocaleList(PT_BR))
        }
        return context.createConfigurationContext(config)
    }
}
