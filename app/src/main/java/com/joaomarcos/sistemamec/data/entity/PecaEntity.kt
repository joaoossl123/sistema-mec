package com.joaomarcos.sistemamec.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "peca",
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
data class PecaEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    @ColumnInfo(name = "os_id")
    val osId: Int,
    val descricao: String,
    val quantidade: Double,
    val valor: Double
)
