package com.joaomarcos.sistemamec.ui.common

import android.content.Context
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.joaomarcos.sistemamec.R

object DeleteConfirmDialog {

    fun show(
        context: Context,
        title: String,
        message: String,
        onConfirm: () -> Unit,
    ) {
        MaterialAlertDialogBuilder(context)
            .setTitle(title)
            .setMessage(message)
            .setNegativeButton(R.string.cancelar, null)
            .setPositiveButton(R.string.excluir) { _, _ -> onConfirm() }
            .show()
    }
}
