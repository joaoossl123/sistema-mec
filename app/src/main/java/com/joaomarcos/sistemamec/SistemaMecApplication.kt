package com.joaomarcos.sistemamec

import android.app.Application
import android.content.Context
import com.joaomarcos.sistemamec.data.security.TlsPlatformBootstrap
import com.joaomarcos.sistemamec.util.LocaleHelper

class SistemaMecApplication : Application() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LocaleHelper.wrap(base))
    }

    override fun onCreate() {
        super.onCreate()
        TlsPlatformBootstrap.installConscryptProviderEarly(this)
    }
}
