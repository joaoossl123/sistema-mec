package com.joaomarcos.sistemamec.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.textfield.TextInputEditText
import com.joaomarcos.sistemamec.R
import com.joaomarcos.sistemamec.data.db.AppDatabase
import com.joaomarcos.sistemamec.data.entity.UserEntity
import com.joaomarcos.sistemamec.data.security.PasswordHasher
import com.joaomarcos.sistemamec.data.security.TokenManager
import kotlinx.coroutines.launch
import java.util.UUID

class LoginActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        val inputEmail = findViewById<TextInputEditText>(R.id.inputEmail)
        val inputSenha = findViewById<TextInputEditText>(R.id.inputSenha)
        val btnEntrar = findViewById<MaterialButton>(R.id.btnEntrar)
        val btnCadastrar = findViewById<MaterialButton>(R.id.btnCadastrar)
        val progressLogin = findViewById<LinearProgressIndicator>(R.id.progressLogin)

        val tokenManager = TokenManager(this)
        val db = AppDatabase.getInstance(this)

        lifecycleScope.launch {
            val savedToken = tokenManager.getToken()
            if (!savedToken.isNullOrBlank() && db.userDao().findByToken(savedToken) != null) {
                startActivity(Intent(this@LoginActivity, MainActivity::class.java))
                finish()
            }
        }

        btnCadastrar.setOnClickListener {
            val email = inputEmail.text?.toString()?.trim().orEmpty()
            val senha = inputSenha.text?.toString()?.trim().orEmpty()

            if (email.isBlank() || senha.isBlank()) {
                Toast.makeText(this, R.string.login_informe_credenciais, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            setLoading(true, btnEntrar, btnCadastrar, progressLogin)
            lifecycleScope.launch {
                try {
                    val existente = db.userDao().findByEmail(email)
                    if (existente != null) {
                        Toast.makeText(this@LoginActivity, R.string.login_usuario_existente, Toast.LENGTH_SHORT).show()
                        return@launch
                    }

                    db.userDao().insert(
                        UserEntity(
                            nome = email.substringBefore("@"),
                            email = email,
                            senhaHash = PasswordHasher.hash(senha),
                        ),
                    )
                    Toast.makeText(this@LoginActivity, R.string.login_usuario_criado, Toast.LENGTH_SHORT).show()
                } finally {
                    setLoading(false, btnEntrar, btnCadastrar, progressLogin)
                }
            }
        }

        btnEntrar.setOnClickListener {
            val email = inputEmail.text?.toString()?.trim().orEmpty()
            val senha = inputSenha.text?.toString()?.trim().orEmpty()

            if (email.isBlank() || senha.isBlank()) {
                Toast.makeText(this, R.string.login_informe_credenciais, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            setLoading(true, btnEntrar, btnCadastrar, progressLogin)
            lifecycleScope.launch {
                try {
                    val user = db.userDao().findByEmail(email)
                    val senhaHash = PasswordHasher.hash(senha)

                    if (user == null || user.senhaHash != senhaHash) {
                        Toast.makeText(this@LoginActivity, R.string.login_credenciais_invalidas, Toast.LENGTH_SHORT).show()
                        return@launch
                    }

                    val token = UUID.randomUUID().toString()
                    db.userDao().updateToken(user.id, token)
                    tokenManager.saveToken(token)

                    startActivity(Intent(this@LoginActivity, MainActivity::class.java))
                    finish()
                } finally {
                    setLoading(false, btnEntrar, btnCadastrar, progressLogin)
                }
            }
        }
    }

    private fun setLoading(
        loading: Boolean,
        btnEntrar: MaterialButton,
        btnCadastrar: MaterialButton,
        progress: LinearProgressIndicator,
    ) {
        btnEntrar.isEnabled = !loading
        btnCadastrar.isEnabled = !loading
        progress.visibility = if (loading) View.VISIBLE else View.GONE
        if (loading) {
            btnEntrar.text = getString(R.string.entrando)
        } else {
            btnEntrar.text = getString(R.string.entrar)
        }
    }
}
