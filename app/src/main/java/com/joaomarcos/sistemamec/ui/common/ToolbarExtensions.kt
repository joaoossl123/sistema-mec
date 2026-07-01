package com.joaomarcos.sistemamec.ui.common

import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.appbar.MaterialToolbar
import com.joaomarcos.sistemamec.R

fun AppCompatActivity.setupAppToolbar(@StringRes titleRes: Int) {
    val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
    setSupportActionBar(toolbar)
    supportActionBar?.setDisplayHomeAsUpEnabled(true)
    toolbar.title = getString(titleRes)
    toolbar.setNavigationOnClickListener {
        onBackPressedDispatcher.onBackPressed()
    }
}
