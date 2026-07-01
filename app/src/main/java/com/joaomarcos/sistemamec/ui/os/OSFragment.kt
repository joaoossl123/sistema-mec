package com.joaomarcos.sistemamec.ui.os

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.joaomarcos.sistemamec.R
import com.joaomarcos.sistemamec.data.db.AppDatabase
import com.joaomarcos.sistemamec.ui.common.DeleteConfirmDialog
import com.joaomarcos.sistemamec.ui.common.SimpleActionAdapter
import com.joaomarcos.sistemamec.ui.common.SimpleActionItem
import com.joaomarcos.sistemamec.util.MoneyFormat
import kotlinx.coroutines.launch

class OSFragment : Fragment() {
    private lateinit var db: AppDatabase
    private lateinit var adapter: SimpleActionAdapter
    private lateinit var txtEmpty: android.widget.TextView

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = inflater.inflate(R.layout.fragment_os, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        db = AppDatabase.getInstance(requireContext())
        txtEmpty = view.findViewById(R.id.txtEmptyOs)
        val recycler = view.findViewById<RecyclerView>(R.id.recyclerOs)
        val fab = view.findViewById<FloatingActionButton>(R.id.fabNovaOs)

        adapter = SimpleActionAdapter(
            onEdit = { openDetalhe(it.id) },
            onDelete = { confirmDeleteOs(it) },
            onClick = { openDetalhe(it.id) },
        )
        recycler.layoutManager = LinearLayoutManager(requireContext())
        recycler.adapter = adapter
        fab.setOnClickListener {
            startActivity(Intent(requireContext(), NovaOSActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        loadOs()
    }

    private fun loadOs() {
        viewLifecycleOwner.lifecycleScope.launch {
            val clientes = db.clienteDao().getAll().associateBy { it.id }
            val veiculos = db.veiculoDao().getAll().associateBy { it.id }
            val ordens = db.ordemServicoDao().getAll()

            txtEmpty.visibility = if (ordens.isEmpty()) View.VISIBLE else View.GONE

            adapter.update(ordens.map { os ->
                val cliente = clientes[os.clienteId]?.nome ?: getString(R.string.cliente_desconhecido)
                val veiculo = veiculos[os.veiculoId]?.modelo ?: getString(R.string.veiculo_desconhecido)
                val finalizada = os.status.equals("FINALIZADA", ignoreCase = true)
                val statusLabel = if (finalizada) {
                    getString(R.string.status_finalizada_label)
                } else {
                    getString(R.string.status_aberta)
                }
                val statusColor = if (finalizada) R.color.status_finalizada else R.color.status_aberta
                SimpleActionItem(
                    id = os.id,
                    title = getString(R.string.os_titulo_lista, os.id, cliente),
                    subtitle = getString(
                        R.string.os_subtitulo_lista,
                        veiculo,
                        MoneyFormat.formatRounded(os.valorTotal),
                    ),
                    statusLabel = statusLabel,
                    statusColorRes = statusColor,
                )
            })
        }
    }

    private fun openDetalhe(osId: Int) {
        startActivity(Intent(requireContext(), DetalheOSActivity::class.java).putExtra("os_id", osId))
    }

    private fun confirmDeleteOs(item: SimpleActionItem) {
        DeleteConfirmDialog.show(
            requireContext(),
            getString(R.string.confirmar_exclusao),
            getString(R.string.confirmar_exclusao_os, item.id),
        ) {
            deleteOs(item.id)
        }
    }

    private fun deleteOs(id: Int) {
        viewLifecycleOwner.lifecycleScope.launch {
            val os = db.ordemServicoDao().getById(id) ?: return@launch
            db.ordemServicoDao().delete(os)
            loadOs()
        }
    }
}
