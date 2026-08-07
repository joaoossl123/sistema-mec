package com.joaomarcos.sistemamec.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "veiculo",
    foreignKeys = [
        ForeignKey(
            entity = ClienteEntity::class,
            parentColumns = ["id"],
            childColumns = ["cliente_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["cliente_id"])]
)
data class VeiculoEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    @ColumnInfo(name = "cliente_id")
    val clienteId: Int,
    val marca: String,
    val modelo: String,
    val placa: String,
    val ano: String,
    val cor: String,
    /** Código global único (atribuído na sincronização). 0 = ainda não sincronizado. */
    val codigo: Long = 0
)