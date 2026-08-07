package com.joaomarcos.sistemamec.ui.servidor

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.joaomarcos.sistemamec.R
import com.joaomarcos.sistemamec.data.remote.ApiClient
import com.joaomarcos.sistemamec.data.remote.ServerConfig
import com.joaomarcos.sistemamec.data.remote.SyncManager
import kotlinx.coroutines.launch

/**
 * Tela de integração: configura o endereço do servidor SQL, faz login e
 * sincroniza os dados locais com o banco compartilhado (Web / App Local).
 */
class ServidorFragment : Fragment() {

    private lateinit var config: ServerConfig
    private lateinit var api: ApiClient

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = inflater.inflate(R.layout.fragment_servidor, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        config = ServerConfig(requireContext())
        api = ApiClient(config)

        val inputUrl = view.findViewById<EditText>(R.id.inputServerUrl)
        val btnSalvarUrl = view.findViewById<Button>(R.id.btnSalvarUrl)
        val btnTestar = view.findViewById<Button>(R.id.btnTestarConexao)
        val txtStatusConexao = view.findViewById<TextView>(R.id.txtStatusConexao)

        val inputEmail = view.findViewById<EditText>(R.id.inputServerEmail)
        val inputSenha = view.findViewById<EditText>(R.id.inputServerSenha)
        val btnLogin = view.findViewById<Button>(R.id.btnServerLogin)
        val btnRegister = view.findViewById<Button>(R.id.btnServerRegister)
        val txtStatusLogin = view.findViewById<TextView>(R.id.txtStatusLogin)

        val btnEnviarTudo = view.findViewById<Button>(R.id.btnEnviarTudo)
        val txtStatusSync = view.findViewById<TextView>(R.id.txtStatusSync)

        // Estado inicial
        inputUrl.setText(config.baseUrl.ifBlank { "http://10.0.2.2:3000" })
        atualizarStatusLogin(txtStatusLogin)

        btnSalvarUrl.setOnClickListener {
            config.baseUrl = inputUrl.text.toString()
            inputUrl.setText(config.baseUrl)
            Toast.makeText(requireContext(), getString(R.string.servidor_url_salva), Toast.LENGTH_SHORT).show()
        }

        btnTestar.setOnClickListener {
            config.baseUrl = inputUrl.text.toString()
            inputUrl.setText(config.baseUrl)
            txtStatusConexao.text = getString(R.string.servidor_testando)
            viewLifecycleOwner.lifecycleScope.launch {
                val ok = api.health()
                txtStatusConexao.text = getString(
                    if (ok) R.string.servidor_status_ok else R.string.servidor_status_falha
                )
            }
        }

        btnLogin.setOnClickListener {
            config.baseUrl = inputUrl.text.toString()
            val email = inputEmail.text.toString().trim()
            val senha = inputSenha.text.toString().trim()
            if (email.isBlank() || senha.isBlank()) {
                Toast.makeText(requireContext(), getString(R.string.login_informe_credenciais), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            btnLogin.isEnabled = false
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    api.login(email, senha)
                    Toast.makeText(requireContext(), getString(R.string.servidor_login_ok), Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(requireContext(), e.message, Toast.LENGTH_LONG).show()
                } finally {
                    btnLogin.isEnabled = true
                    atualizarStatusLogin(txtStatusLogin)
                }
            }
        }

        btnRegister.setOnClickListener {
            config.baseUrl = inputUrl.text.toString()
            val email = inputEmail.text.toString().trim()
            val senha = inputSenha.text.toString().trim()
            if (email.isBlank() || senha.isBlank()) {
                Toast.makeText(requireContext(), getString(R.string.login_informe_credenciais), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            btnRegister.isEnabled = false
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    api.register(email.substringBefore("@"), email, senha)
                    Toast.makeText(requireContext(), getString(R.string.servidor_login_ok), Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(requireContext(), e.message, Toast.LENGTH_LONG).show()
                } finally {
                    btnRegister.isEnabled = true
                    atualizarStatusLogin(txtStatusLogin)
                }
            }
        }

        btnEnviarTudo.setOnClickListener {
            if (!config.isLoggedIn) {
                Toast.makeText(requireContext(), getString(R.string.servidor_precisa_login), Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            btnEnviarTudo.isEnabled = false
            txtStatusSync.text = getString(R.string.servidor_enviando)
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    val r = SyncManager(requireContext()).enviarTudo()
                    txtStatusSync.text = getString(
                        R.string.servidor_enviado_fmt,
                        r.clientes, r.veiculos, r.ordens, r.servicos, r.pecas, r.vistorias,
                    )
                } catch (e: Exception) {
                    txtStatusSync.text = getString(R.string.servidor_erro_fmt, e.message ?: "")
                } finally {
                    btnEnviarTudo.isEnabled = true
                }
            }
        }
    }

    private fun atualizarStatusLogin(txt: TextView) {
        txt.text = if (config.isLoggedIn) {
            getString(R.string.servidor_logado_fmt, config.userName ?: "")
        } else {
            getString(R.string.servidor_nao_logado)
        }
    }
}
