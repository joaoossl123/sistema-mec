package com.joaomarcos.sistemamec.ui.veiculos

import android.Manifest
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.text.InputFilter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.widget.LinearLayoutCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.joaomarcos.sistemamec.R
import com.joaomarcos.sistemamec.data.db.AppDatabase
import com.joaomarcos.sistemamec.data.entity.VeiculoEntity
import com.joaomarcos.sistemamec.data.vehicle.KeplacaPlateLookupService
import com.joaomarcos.sistemamec.ui.common.DeleteConfirmDialog
import com.joaomarcos.sistemamec.ui.common.SimpleActionAdapter
import com.joaomarcos.sistemamec.ui.common.SimpleActionItem
import com.joaomarcos.sistemamec.util.EditTextPtBr
import com.joaomarcos.sistemamec.util.PlacaOcrHelper
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

class VeiculosFragment : Fragment() {
    private lateinit var db: AppDatabase
    private lateinit var adapter: SimpleActionAdapter
    private lateinit var txtEmpty: TextView
    private val plateLookup by lazy { KeplacaPlateLookupService(requireContext()) }

    private var photoUri: Uri? = null
    private var placaFieldRef: EditText? = null

    private val cameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) tirarFoto()
        else
            Toast.makeText(
                requireContext(),
                "Permissão da câmera necessária para ler a placa pela foto.",
                Toast.LENGTH_LONG
            ).show()
    }

    private val takePicture = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        val uri = photoUri
        val edt = placaFieldRef
        if (ok && uri != null && edt != null) reconhecerPlaca(uri, edt)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_veiculos, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        db = AppDatabase.getInstance(requireContext())

        txtEmpty = view.findViewById(R.id.txtEmptyVeiculos)
        val recycler = view.findViewById<RecyclerView>(R.id.recyclerVeiculos)
        val fab = view.findViewById<FloatingActionButton>(R.id.fabNovoVeiculo)

        adapter = SimpleActionAdapter(
            onEdit = { editVeiculo(it.id) },
            onDelete = { confirmDeleteVeiculo(it) }
        )

        recycler.layoutManager = LinearLayoutManager(requireContext())
        recycler.adapter = adapter
        fab.setOnClickListener { showVeiculoDialog(null) }
        loadVeiculos()
    }

    private fun loadVeiculos() {
        viewLifecycleOwner.lifecycleScope.launch {
            val clientes = db.clienteDao().getAll().associateBy { it.id }
            val veiculos = db.veiculoDao().getAll()
            txtEmpty.visibility = if (veiculos.isEmpty()) View.VISIBLE else View.GONE
            adapter.update(
                veiculos.map {
                    val clienteNome = clientes[it.clienteId]?.nome ?: getString(R.string.sem_cliente)
                    SimpleActionItem(
                        id = it.id,
                        title = "${it.modelo} - ${it.placa}",
                        subtitle = "${it.marca} | $clienteNome"
                    )
                }
            )
        }
    }

    private fun editVeiculo(id: Int) {
        viewLifecycleOwner.lifecycleScope.launch {
            val veiculo = db.veiculoDao().getById(id)
            showVeiculoDialog(veiculo)
        }
    }

    private fun confirmDeleteVeiculo(item: SimpleActionItem) {
        val placa = item.title.substringAfterLast(" - ", "—")
        DeleteConfirmDialog.show(
            requireContext(),
            getString(R.string.confirmar_exclusao),
            getString(R.string.confirmar_exclusao_veiculo, item.title, placa),
        ) {
            deleteVeiculo(item.id)
        }
    }

    private fun deleteVeiculo(id: Int) {
        viewLifecycleOwner.lifecycleScope.launch {
            val veiculo = db.veiculoDao().getById(id) ?: return@launch
            db.veiculoDao().delete(veiculo)
            loadVeiculos()
        }
    }

    private fun solicitarFotoPlaca(edtPlaca: EditText) {
        placaFieldRef = edtPlaca
        val ctx = requireContext()
        when {
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED -> tirarFoto()

            else -> cameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    private fun tirarFoto() {
        val ctx = requireContext()
        val file = File(ctx.cacheDir, "placa_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            ctx,
            "${ctx.packageName}.fileprovider",
            file
        )
        photoUri = uri
        takePicture.launch(uri)
    }

    private fun reconhecerPlaca(uri: Uri, edtPlaca: EditText) {
        val ctx = requireContext()
        val stream = ctx.contentResolver.openInputStream(uri) ?: run {
            Toast.makeText(ctx, "Não foi possível abrir a imagem.", Toast.LENGTH_SHORT).show()
            return
        }
        val bmp = BitmapFactory.decodeStream(stream) ?: run {
            Toast.makeText(ctx, "Imagem inválida.", Toast.LENGTH_SHORT).show()
            stream.close()
            return
        }
        stream.close()

        val image = InputImage.fromBitmap(bmp, 0)
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            .process(image)
            .addOnSuccessListener { result ->
                val placa = PlacaOcrHelper.fromOcrText(result.text)
                if (placa != null) {
                    edtPlaca.setText(placa)
                    Toast.makeText(ctx, "Placa: $placa", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(
                        ctx,
                        "Não foi possível ler a placa. Tente outra foto ou digite manualmente.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            .addOnFailureListener {
                Toast.makeText(ctx, "Falha no reconhecimento.", Toast.LENGTH_SHORT).show()
            }
    }

    private fun showVeiculoDialog(veiculo: VeiculoEntity?) {
        viewLifecycleOwner.lifecycleScope.launch {
            val clientes = db.clienteDao().getAll()
            if (clientes.isEmpty()) {
                Toast.makeText(requireContext(), R.string.cadastre_cliente_primeiro, Toast.LENGTH_SHORT)
                    .show()
                return@launch
            }

            val ctx = requireContext()
            val layout = LinearLayoutCompat(ctx).apply {
                orientation = LinearLayoutCompat.VERTICAL
                setPadding(40, 20, 40, 10)
            }

            val spinnerCliente = Spinner(ctx)
            val labels = clientes.map { "${it.id} - ${it.nome}" }
            spinnerCliente.adapter =
                ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, labels)

            val marca = EditText(ctx).apply {
                hint = getString(R.string.marca)
                setText(veiculo?.marca.orEmpty())
                EditTextPtBr.applyNome(this)
            }
            val modelo = EditText(ctx).apply {
                hint = getString(R.string.modelo)
                setText(veiculo?.modelo.orEmpty())
                EditTextPtBr.applyNome(this)
            }
            val placa = EditText(ctx).apply {
                hint = getString(R.string.placa)
                filters = arrayOf(InputFilter.AllCaps(), InputFilter.LengthFilter(8))
                setText(veiculo?.placa.orEmpty().uppercase(Locale.ROOT))
                EditTextPtBr.applyPlaca(this)
            }
            val ano = EditText(ctx).apply {
                hint = getString(R.string.ano)
                setText(veiculo?.ano.orEmpty())
                inputType = android.text.InputType.TYPE_CLASS_NUMBER
            }
            val cor = EditText(ctx).apply {
                hint = getString(R.string.cor)
                setText(veiculo?.cor.orEmpty())
                EditTextPtBr.applyTextoLivre(this)
            }
            val btnApi = Button(ctx).apply { text = getString(R.string.consultar_placa_api) }
            val btnFoto = Button(ctx).apply { text = getString(R.string.ler_placa_foto) }

            if (veiculo != null) {
                val index = clientes.indexOfFirst { it.id == veiculo.clienteId }.coerceAtLeast(0)
                spinnerCliente.setSelection(index)
            }

            btnApi.setOnClickListener {
                viewLifecycleOwner.lifecycleScope.launch {
                    val placaNormalizada = normalizePlaca(placa.text.toString())
                    placa.setText(placaNormalizada)
                    val outcome = plateLookup.lookupWithDetails(placaNormalizada)
                    val result = outcome.result
                    if (result == null) {
                        val message =
                            outcome.errorMessage
                                ?: "Não foi possível consultar a placa agora. Verifique a internet e tente de novo."
                        Toast.makeText(ctx, message, Toast.LENGTH_LONG).show()
                    } else {
                        marca.setText(result.marca)
                        modelo.setText(result.modelo)
                        ano.setText(result.ano)
                        cor.setText(result.cor)
                    }
                }
            }

            btnFoto.setOnClickListener { solicitarFotoPlaca(placa) }

            layout.addView(spinnerCliente)
            layout.addView(marca)
            layout.addView(modelo)
            layout.addView(placa)
            layout.addView(btnFoto)
            layout.addView(ano)
            layout.addView(cor)
            layout.addView(btnApi)

            AlertDialog.Builder(ctx)
                .setTitle(if (veiculo == null) getString(R.string.novo) else getString(R.string.editar))
                .setView(layout)
                .setPositiveButton(getString(R.string.salvar)) { _, _ ->
                    viewLifecycleOwner.lifecycleScope.launch {
                        val cliente = clientes[spinnerCliente.selectedItemPosition]
                        val novo = VeiculoEntity(
                            id = veiculo?.id ?: 0,
                            clienteId = cliente.id,
                            marca = marca.text.toString().trim(),
                            modelo = modelo.text.toString().trim(),
                            placa = normalizePlaca(placa.text.toString()),
                            ano = ano.text.toString().trim(),
                            cor = cor.text.toString().trim()
                        )
                        if (veiculo == null) db.veiculoDao().insert(novo) else db.veiculoDao().update(novo)
                        loadVeiculos()
                    }
                }
                .setNegativeButton(getString(R.string.cancelar), null)
                .show()
        }
    }

    private fun normalizePlaca(raw: String): String {
        return raw.trim().replace("-", "").replace(" ", "").uppercase(Locale.ROOT)
    }
}
