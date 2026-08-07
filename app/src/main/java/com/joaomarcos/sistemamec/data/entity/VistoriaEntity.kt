package com.joaomarcos.sistemamec.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Vistoria/checklist do veículo. Registrada na ENTRADA e na SAÍDA da oficina.
 */
@Entity(
    tableName = "vistoria",
    foreignKeys = [
        ForeignKey(
            entity = OrdemServicoEntity::class,
            parentColumns = ["id"],
            childColumns = ["os_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["os_id"])]
)
data class VistoriaEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    @ColumnInfo(name = "os_id")
    val osId: Int,
    @ColumnInfo(name = "veiculo_id")
    val veiculoId: Int,
    /** ENTRADA ou SAIDA */
    val tipo: String,
    val data: String,
    val quilometragem: String,
    @ColumnInfo(name = "nivel_combustivel")
    val nivelCombustivel: String,
    val observacoes: String,
    val responsavel: String,
)
