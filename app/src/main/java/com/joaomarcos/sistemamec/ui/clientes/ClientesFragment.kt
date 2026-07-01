package com.joaomarcos.sistemamec.ui.clientes

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.widget.LinearLayoutCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.joaomarcos.sistemamec.R
import com.joaomarcos.sistemamec.data.db.AppDatabase
import com.joaomarcos.sistemamec.data.entity.ClienteEntity
import com.joaomarcos.sistemamec.ui.common.DeleteConfirmDialog
import com.joaomarcos.sistemamec.ui.common.SimpleActionAdapter
import com.joaomarcos.sistemamec.ui.common.SimpleActionItem
import com.joaomarcos.sistemamec.util.EditTextPtBr
import com.joaomarcos.sistemamec.util.InputValidators
import kotlinx.coroutines.launch

class ClientesFragment : Fragment() {
    private lateinit var db: AppDatabase
    private lateinit var adapter: SimpleActionAdapter
    private lateinit var txtEmpty: TextView

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_clientes, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        db = AppDatabase.getInstance(requireContext())

        txtEmpty = view.findViewById(R.id.txtEmptyClientes)
        val recycler = view.findViewById<RecyclerView>(R.id.recyclerClientes)
        val fab = view.findViewById<FloatingActionButton>(R.id.fabNovoCliente)

        adapter = SimpleActionAdapter(
            onEdit = { editCliente(it.id) },
            onDelete = { confirmDeleteCliente(it) }
        )

        recycler.layoutManager = LinearLayoutManager(requireContext())
        recycler.adapter = adapter

        fab.setOnClickListener { showClienteDialog(null) }
        loadClientes()
    }

    private fun loadClientes() {
        viewLifecycleOwner.lifecycleScope.launch {
            val clientes = db.clienteDao().getAll()
            txtEmpty.visibility = if (clientes.isEmpty()) View.VISIBLE else View.GONE
            adapter.update(
                clientes.map {
                    SimpleActionItem(it.id, it.nome, "${it.telefone} | ${it.email}")
                }
            )
        }
    }

    private fun editCliente(id: Int) {
        viewLifecycleOwner.lifecycleScope.launch {
            val cliente = db.clienteDao().getById(id)
            showClienteDialog(cliente)
        }
    }

    private fun confirmDeleteCliente(item: SimpleActionItem) {
        DeleteConfirmDialog.show(
            requireContext(),
            getString(R.string.confirmar_exclusao),
            getString(R.string.confirmar_exclusao_cliente, item.title),
        ) {
            deleteCliente(item.id)
        }
    }

    private fun deleteCliente(id: Int) {
        viewLifecycleOwner.lifecycleScope.launch {
            val cliente = db.clienteDao().getById(id) ?: return@launch
            db.clienteDao().delete(cliente)
            loadClientes()
        }
    }

    private fun showClienteDialog(cliente: ClienteEntity?) {
        val ctx = requireContext()
        val layout = LinearLayoutCompat(ctx).apply {
            orientation = LinearLayoutCompat.VERTICAL
            setPadding(40, 20, 40, 10)
        }
        val nome = EditText(ctx).apply {
            hint = getString(R.string.nome)
            setText(cliente?.nome.orEmpty())
            EditTextPtBr.applyNome(this)
        }
        val telefone = EditText(ctx).apply {
            hint = getString(R.string.telefone)
            setText(cliente?.telefone.orEmpty())
            inputType = android.text.InputType.TYPE_CLASS_PHONE
        }
        val email = EditText(ctx).apply {
            hint = getString(R.string.email)
            setText(cliente?.email.orEmpty())
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        }
        val observacao = EditText(ctx).apply {
            hint = getString(R.string.observacao)
            setText(cliente?.observacao.orEmpty())
            EditTextPtBr.applyObservacao(this)
        }
        layout.addView(nome)
        layout.addView(telefone)
        layout.addView(email)
        layout.addView(observacao)

        val dialog = AlertDialog.Builder(ctx)
            .setTitle(if (cliente == null) getString(R.string.novo) else getString(R.string.editar))
            .setView(layout)
            .setPositiveButton(getString(R.string.salvar), null)
            .setNegativeButton(getString(R.string.cancelar), null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val nomeTxt = nome.text.toString().trim()
                val telRaw = telefone.text.toString().trim()
                val emailTxt = email.text.toString().trim()

                if (nomeTxt.length < 2) {
                    Toast.makeText(ctx, getString(R.string.erro_nome_cliente), Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                if (!InputValidators.isValidBrazilPhone(telRaw)) {
                    Toast.makeText(ctx, getString(R.string.erro_telefone), Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                if (!InputValidators.isValidEmail(emailTxt)) {
                    Toast.makeText(ctx, getString(R.string.erro_email), Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                viewLifecycleOwner.lifecycleScope.launch {
                    val telNorm = InputValidators.normalizeBrazilPhoneDigits(telRaw)
                    val novo = ClienteEntity(
                        id = cliente?.id ?: 0,
                        nome = nomeTxt,
                        telefone = telNorm,
                        email = emailTxt,
                        observacao = observacao.text.toString().trim()
                    )
                    if (cliente == null) db.clienteDao().insert(novo) else db.clienteDao().update(novo)
                    loadClientes()
                }
                dialog.dismiss()
            }
        }
        dialog.show()
    }
}