package com.joaomarcos.sistemamec.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "ordem_servico",
    foreignKeys = [
        ForeignKey(
            entity = ClienteEntity::class,
            parentColumns = ["id"],
            childColumns = ["cliente_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = VeiculoEntity::class,
            parentColumns = ["id"],
            childColumns = ["veiculo_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["cliente_id"]), Index(value = ["veiculo_id"])]
)
data class OrdemServicoEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    @ColumnInfo(name = "cliente_id")
    val clienteId: Int,
    @ColumnInfo(name = "veiculo_id")
    val veiculoId: Int,
    val data: String,
    val status: String,
    val descricao: String,
    @ColumnInfo(name = "valor_total")
    val valorTotal: Double = 0.0,
    /** Quando true, o valor da OS entra em "recebidos" na gestão. */
    @ColumnInfo(name = "pago")
    val pago: Boolean = false,
    /** Código global único (atribuído na sincronização). 0 = ainda não sincronizado. */
    val codigo: Long = 0
)