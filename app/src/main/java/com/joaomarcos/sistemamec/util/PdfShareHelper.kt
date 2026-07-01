package com.joaomarcos.sistemamec.util

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.joaomarcos.sistemamec.R

object PdfShareHelper {

    fun sharePdf(
        context: Context,
        uri: Uri,
        subject: String,
        clipLabel: String,
    ) {
        val base = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newRawUri(clipLabel, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
        }
        concederPermissaoLeituraUri(context, base, uri)
        val whatsapp = Intent(base).apply { setPackage("com.whatsapp") }
        val whatsappBiz = Intent(base).apply { setPackage("com.whatsapp.w4b") }
        val launched = when {
            whatsapp.resolveActivity(context.packageManager) != null -> {
                context.startActivity(whatsapp)
                true
            }
            whatsappBiz.resolveActivity(context.packageManager) != null -> {
                context.startActivity(whatsappBiz)
                true
            }
            else -> false
        }
        if (!launched) {
            try {
                context.startActivity(Intent.createChooser(base, context.getString(R.string.enviar_pdf)))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, context.getString(R.string.erro_pdf), Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun concederPermissaoLeituraUri(context: Context, intent: Intent, uri: Uri) {
        val activities = context.packageManager.queryIntentActivities(intent, 0)
        for (resolveInfo in activities) {
            context.grantUriPermission(
                resolveInfo.activityInfo.packageName,
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
    }
}
