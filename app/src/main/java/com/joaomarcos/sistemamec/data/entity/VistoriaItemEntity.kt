package com.joaomarcos.sistemamec.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Item individual do checklist de uma vistoria (ex.: Pneus -> OK/AVARIA). */
@Entity(
    tableName = "vistoria_item",
    foreignKeys = [
        ForeignKey(
            entity = VistoriaEntity::class,
            parentColumns = ["id"],
            childColumns = ["vistoria_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["vistoria_id"])]
)
data class VistoriaItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    @ColumnInfo(name = "vistoria_id")
    val vistoriaId: Int,
    val item: String,
    /** OK, AVARIA ou NAO_APLICA */
    val estado: String,
    val observacao: String,
)
