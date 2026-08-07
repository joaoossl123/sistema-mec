package com.joaomarcos.sistemamec.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cliente")
data class ClienteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val nome: String,
    val telefone: String,
    val email: String,
    val observacao: String,
    /** Código global único (atribuído na sincronização). 0 = ainda não sincronizado. */
    val codigo: Long = 0
)
