package com.joaomarcos.sistemamec.util

import android.text.InputType
import android.widget.EditText

object EditTextPtBr {

    fun applyNome(editText: EditText) {
        editText.inputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_CAP_WORDS
    }

    fun applyTextoLivre(editText: EditText) {
        editText.inputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
    }

    fun applyObservacao(editText: EditText) {
        editText.inputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
            InputType.TYPE_TEXT_FLAG_MULTI_LINE
    }

    fun applyPlaca(editText: EditText) {
        editText.inputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
    }
}
