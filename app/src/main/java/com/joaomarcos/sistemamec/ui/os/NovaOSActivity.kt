package com.joaomarcos.sistemamec.ui.os

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.joaomarcos.sistemamec.R
import com.joaomarcos.sistemamec.data.db.AppDatabase
import com.joaomarcos.sistemamec.ui.common.setupAppToolbar
import com.joaomarcos.sistemamec.data.entity.ClienteEntity
import com.joaomarcos.sistemamec.data.entity.OrdemServicoEntity
import com.joaomarcos.sistemamec.data.entity.VeiculoEntity
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NovaOSActivity : AppCompatActivity() {
    private lateinit var db: AppDatabase
    private var clientes: List<ClienteEntity> = emptyList()
    private var veiculos: List<VeiculoEntity> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_nova_os)
        setupAppToolbar(R.string.nova_os_titulo)

        db = AppDatabase.getInstance(this)

        val spinnerCliente = findViewById<Spinner>(R.id.spinnerCliente)
        val spinnerVeiculo = findViewById<Spinner>(R.id.spinnerVeiculo)
        val inputDescricao = findViewById<EditText>(R.id.inputDescricao)
        val btnSalvar = findViewById<Button>(R.id.btnSalvarOs)

        lifecycleScope.launch {
            clientes = db.clienteDao().getAll()
            if (clientes.isEmpty()) {
                Toast.makeText(this@NovaOSActivity, "Cadastre cliente e veículo primeiro.", Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }

            spinnerCliente.adapter = ArrayAdapter(
                this@NovaOSActivity,
                android.R.layout.simple_spinner_dropdown_item,
                clientes.map { "${it.id} - ${it.nome}" }
            )

            fun reloadVeiculos(clienteId: Int) {
                lifecycleScope.launch {
                    veiculos = db.veiculoDao().getByCliente(clienteId)
                    spinnerVeiculo.adapter = ArrayAdapter(
                        this@NovaOSActivity,
                        android.R.layout.simple_spinner_dropdown_item,
                        veiculos.map { "${it.id} - ${it.modelo} (${it.placa})" }
                    )
                }
            }

            reloadVeiculos(clientes.first().id)
            spinnerCliente.setOnItemSelectedListener(object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                    reloadVeiculos(clientes[position].id)
                }

                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            })
        }

        btnSalvar.setOnClickListener {
            lifecycleScope.launch {
                if (clientes.isEmpty() || veiculos.isEmpty()) {
                    Toast.makeText(this@NovaOSActivity, getString(R.string.sem_cliente_veiculo), Toast.LENGTH_SHORT).show()
                    return@launch
                }

                val cliente = clientes[spinnerCliente.selectedItemPosition]
                val veiculo = veiculos[spinnerVeiculo.selectedItemPosition]
                db.ordemServicoDao().insert(
                    OrdemServicoEntity(
                        clienteId = cliente.id,
                        veiculoId = veiculo.id,
                        data = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()),
                        status = "Aberta",
                        descricao = inputDescricao.text.toString().trim(),
                        valorTotal = 0.0,
                        pago = false
                    )
                )
                finish()
            }
        }
    }
}
