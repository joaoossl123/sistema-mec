package com.joaomarcos.sistemamec.ui.config

import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.joaomarcos.sistemamec.R
import com.joaomarcos.sistemamec.data.config.EmpresaConfigManager
import com.joaomarcos.sistemamec.data.security.ApiConfigManager

class ApiConfigFragment : Fragment() {
    private var unlocked = false
    private lateinit var empresaConfigManager: EmpresaConfigManager

    private val pickLogo = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        if (!empresaConfigManager.saveLogoFromUri(uri)) {
            Toast.makeText(requireContext(), getString(R.string.empresa_logo_erro), Toast.LENGTH_SHORT).show()
            return@registerForActivityResult
        }
        refreshLogoPreview()
        Toast.makeText(requireContext(), getString(R.string.empresa_logo_salva), Toast.LENGTH_SHORT).show()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = inflater.inflate(R.layout.fragment_api_config, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        empresaConfigManager = EmpresaConfigManager(requireContext())
        val apiConfigManager = ApiConfigManager(requireContext())

        val layoutLock = view.findViewById<View>(R.id.layoutApiLock)
        val layoutContent = view.findViewById<View>(R.id.layoutApiConfigContent)
        val txtAccessTitle = view.findViewById<TextView>(R.id.txtConfigAccessTitle)
        val inputConfigPassword = view.findViewById<EditText>(R.id.inputConfigPassword)
        val btnUnlock = view.findViewById<Button>(R.id.btnUnlockConfigApi)
        val inputToken = view.findViewById<EditText>(R.id.inputTokenApi)
        val txtRestantes = view.findViewById<TextView>(R.id.txtConsultasRestantes)
        val txtUso = view.findViewById<TextView>(R.id.txtUsoConsultasApi)
        val txtDiagnostico = view.findViewById<TextView>(R.id.txtApiDiagnostico)
        val txtApiInfo = view.findViewById<TextView>(R.id.txtApiInfo)
        val btnAtualizarQuota = view.findViewById<Button>(R.id.btnAtualizarQuotaApi)
        val btnTestarToken = view.findViewById<Button>(R.id.btnTestarTokenApi)
        val btnSalvar = view.findViewById<Button>(R.id.btnSalvarApi)
        val btnSair = view.findViewById<Button>(R.id.btnSairConfigApi)

        val imgLogo = view.findViewById<ImageView>(R.id.imgLogoEmpresa)
        val btnEscolherLogo = view.findViewById<Button>(R.id.btnEscolherLogo)
        val btnRemoverLogo = view.findViewById<Button>(R.id.btnRemoverLogo)
        val inputNomeEmpresa = view.findViewById<EditText>(R.id.inputNomeEmpresa)
        val inputNomeResponsavel = view.findViewById<EditText>(R.id.inputNomeResponsavel)
        val inputEnderecoEmpresa = view.findViewById<EditText>(R.id.inputEnderecoEmpresa)
        val inputCpfCnpjEmpresa = view.findViewById<EditText>(R.id.inputCpfCnpjEmpresa)
        val inputTelefoneEmpresa = view.findViewById<EditText>(R.id.inputTelefoneEmpresa)
        val btnSalvarEmpresa = view.findViewById<Button>(R.id.btnSalvarEmpresa)

        inputToken.visibility = View.GONE
        txtRestantes.visibility = View.GONE
        txtUso.visibility = View.GONE
        btnAtualizarQuota.visibility = View.GONE
        btnTestarToken.visibility = View.GONE
        btnSalvar.visibility = View.GONE
        txtDiagnostico.visibility = View.GONE

        txtApiInfo.text = getString(R.string.info_consulta_placa_keplaca)
        loadEmpresaFields(
            inputNomeEmpresa,
            inputNomeResponsavel,
            inputEnderecoEmpresa,
            inputCpfCnpjEmpresa,
            inputTelefoneEmpresa,
        )
        refreshLogoPreview(imgLogo, btnRemoverLogo)

        btnEscolherLogo.setOnClickListener {
            pickLogo.launch("image/*")
        }

        btnRemoverLogo.setOnClickListener {
            empresaConfigManager.removeLogo()
            refreshLogoPreview(imgLogo, btnRemoverLogo)
            Toast.makeText(requireContext(), getString(R.string.empresa_logo_removida), Toast.LENGTH_SHORT).show()
        }

        btnSalvarEmpresa.setOnClickListener {
            val nomeEmpresa = inputNomeEmpresa.text.toString().trim()
            val nomeResponsavel = inputNomeResponsavel.text.toString().trim()
            val endereco = inputEnderecoEmpresa.text.toString().trim()
            val cpfCnpj = inputCpfCnpjEmpresa.text.toString().trim()
            val telefone = inputTelefoneEmpresa.text.toString().trim()
            if (nomeEmpresa.length < 2) {
                Toast.makeText(requireContext(), getString(R.string.empresa_nome_obrigatorio), Toast.LENGTH_SHORT)
                    .show()
                return@setOnClickListener
            }
            empresaConfigManager.saveProfile(
                nomeEmpresa = nomeEmpresa,
                nomeResponsavel = nomeResponsavel,
                endereco = endereco,
                cpfCnpj = cpfCnpj,
                telefone = telefone,
            )
            Toast.makeText(requireContext(), getString(R.string.empresa_dados_salvos), Toast.LENGTH_SHORT).show()
        }

        btnUnlock.setOnClickListener {
            val senha = inputConfigPassword.text.toString().trim()
            if (senha.length < 4) {
                Toast.makeText(requireContext(), getString(R.string.config_api_password_min), Toast.LENGTH_SHORT)
                    .show()
                return@setOnClickListener
            }
            if (!apiConfigManager.hasConfigAccessPassword()) {
                apiConfigManager.setConfigAccessPassword(senha)
                unlocked = true
                inputConfigPassword.setText("")
                updateAccessUi(apiConfigManager, layoutLock, layoutContent, txtAccessTitle)
                Toast.makeText(requireContext(), getString(R.string.config_api_password_created), Toast.LENGTH_SHORT)
                    .show()
                return@setOnClickListener
            }
            if (!apiConfigManager.validateConfigAccessPassword(senha)) {
                Toast.makeText(requireContext(), getString(R.string.config_api_password_invalid), Toast.LENGTH_SHORT)
                    .show()
                return@setOnClickListener
            }
            unlocked = true
            inputConfigPassword.setText("")
            updateAccessUi(apiConfigManager, layoutLock, layoutContent, txtAccessTitle)
        }

        btnSair.setOnClickListener {
            unlocked = false
            updateAccessUi(apiConfigManager, layoutLock, layoutContent, txtAccessTitle)
            Toast.makeText(requireContext(), getString(R.string.config_api_locked), Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadEmpresaFields(
        inputNomeEmpresa: EditText,
        inputNomeResponsavel: EditText,
        inputEnderecoEmpresa: EditText,
        inputCpfCnpjEmpresa: EditText,
        inputTelefoneEmpresa: EditText,
    ) {
        val profile = empresaConfigManager.getProfile()
        inputNomeEmpresa.setText(profile.nomeEmpresa)
        inputNomeResponsavel.setText(profile.nomeResponsavel)
        inputEnderecoEmpresa.setText(profile.endereco)
        inputCpfCnpjEmpresa.setText(profile.cpfCnpj)
        inputTelefoneEmpresa.setText(profile.telefone)
    }

    private fun refreshLogoPreview(
        imgLogo: ImageView? = view?.findViewById(R.id.imgLogoEmpresa),
        btnRemoverLogo: Button? = view?.findViewById(R.id.btnRemoverLogo),
    ) {
        val logoFile = empresaConfigManager.getLogoFile()
        if (logoFile != null && imgLogo != null) {
            val bitmap = BitmapFactory.decodeFile(logoFile.absolutePath)
            imgLogo.setImageBitmap(bitmap)
            btnRemoverLogo?.visibility = View.VISIBLE
        } else {
            imgLogo?.setImageResource(R.drawable.ic_empresa_logo_placeholder)
            btnRemoverLogo?.visibility = View.GONE
        }
    }

    private fun updateAccessUi(
        apiConfigManager: ApiConfigManager,
        layoutLock: View,
        layoutContent: View,
        txtAccessTitle: TextView,
    ) {
        val isFirstSetup = !apiConfigManager.hasConfigAccessPassword()
        txtAccessTitle.text = if (isFirstSetup) {
            getString(R.string.config_api_first_access)
        } else {
            getString(R.string.config_api_login_access)
        }
        layoutLock.visibility = if (unlocked) View.GONE else View.VISIBLE
        layoutContent.visibility = if (unlocked) View.VISIBLE else View.GONE
        if (unlocked) {
            refreshLogoPreview()
        }
    }
}
