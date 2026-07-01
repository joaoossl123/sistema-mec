package com.joaomarcos.sistemamec.data.config

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.File
import java.io.FileOutputStream

class EmpresaConfigManager(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val logoFile = File(appContext.filesDir, LOGO_FILE_NAME)

    data class EmpresaProfile(
        val nomeEmpresa: String,
        val nomeResponsavel: String,
        val endereco: String,
        val cpfCnpj: String,
        val telefone: String,
        val hasLogo: Boolean,
    ) {
        fun temDadosParaPdf(): Boolean =
            nomeEmpresa.isNotBlank() ||
                nomeResponsavel.isNotBlank() ||
                endereco.isNotBlank() ||
                cpfCnpj.isNotBlank() ||
                telefone.isNotBlank() ||
                hasLogo
    }

    fun getProfile(): EmpresaProfile = EmpresaProfile(
        nomeEmpresa = prefs.getString(KEY_NOME_EMPRESA, "").orEmpty(),
        nomeResponsavel = prefs.getString(KEY_NOME_RESPONSAVEL, "").orEmpty(),
        endereco = prefs.getString(KEY_ENDERECO, "").orEmpty(),
        cpfCnpj = prefs.getString(KEY_CPF_CNPJ, "").orEmpty(),
        telefone = prefs.getString(KEY_TELEFONE, "").orEmpty(),
        hasLogo = logoFile.exists() && logoFile.length() > 0L,
    )

    fun saveProfile(
        nomeEmpresa: String,
        nomeResponsavel: String,
        endereco: String,
        cpfCnpj: String,
        telefone: String,
    ) {
        prefs.edit()
            .putString(KEY_NOME_EMPRESA, nomeEmpresa.trim())
            .putString(KEY_NOME_RESPONSAVEL, nomeResponsavel.trim())
            .putString(KEY_ENDERECO, endereco.trim())
            .putString(KEY_CPF_CNPJ, cpfCnpj.trim())
            .putString(KEY_TELEFONE, telefone.trim())
            .apply()
    }

    fun getLogoFile(): File? = logoFile.takeIf { it.exists() && it.length() > 0L }

    fun saveLogoFromUri(uri: Uri): Boolean {
        return try {
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                val bitmap = BitmapFactory.decodeStream(input) ?: return false
                val scaled = scaleBitmap(bitmap, MAX_LOGO_SIZE_PX)
                if (scaled !== bitmap) bitmap.recycle()
                logoFile.parentFile?.mkdirs()
                FileOutputStream(logoFile).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
                scaled.recycle()
                true
            } ?: false
        } catch (_: Exception) {
            false
        }
    }

    fun removeLogo() {
        if (logoFile.exists()) logoFile.delete()
    }

    /** Data URI (base64 JPEG) para embutir logo no HTML do PDF. */
    fun getLogoDataUriForPdf(): String? {
        val file = getLogoFile() ?: return null
        return try {
            val bytes = file.readBytes()
            if (bytes.isEmpty()) return null
            "data:image/jpeg;base64,${Base64.encodeToString(bytes, Base64.NO_WRAP)}"
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleBitmap(source: Bitmap, maxSize: Int): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxSize && h <= maxSize) return source
        val ratio = minOf(maxSize.toFloat() / w, maxSize.toFloat() / h)
        val nw = (w * ratio).toInt().coerceAtLeast(1)
        val nh = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, nw, nh, true)
    }

    companion object {
        private const val PREFS_NAME = "empresa_config_prefs"
        private const val KEY_NOME_EMPRESA = "nome_empresa"
        private const val KEY_NOME_RESPONSAVEL = "nome_responsavel"
        private const val KEY_ENDERECO = "endereco"
        private const val KEY_CPF_CNPJ = "cpf_cnpj"
        private const val KEY_TELEFONE = "telefone"
        private const val LOGO_FILE_NAME = "empresa_logo.jpg"
        private const val MAX_LOGO_SIZE_PX = 512
    }
}
