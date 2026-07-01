package com.joaomarcos.sistemamec.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "usuario",
    indices = [Index(value = ["email"], unique = true)]
)
data class UserEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val nome: String,
    val email: String,
    @ColumnInfo(name = "senha_hash")
    val senhaHash: String,
    @ColumnInfo(name = "token_ativo")
    val tokenAtivo: String? = null
)
