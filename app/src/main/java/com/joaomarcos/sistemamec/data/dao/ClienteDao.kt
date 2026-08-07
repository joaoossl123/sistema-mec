package com.joaomarcos.sistemamec.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.joaomarcos.sistemamec.data.entity.ClienteEntity

@Dao
interface ClienteDao {

    @Insert
    suspend fun insert(cliente: ClienteEntity): Long

    @Update
    suspend fun update(cliente: ClienteEntity)

    @Delete
    suspend fun delete(cliente: ClienteEntity)

    @Query("SELECT * FROM cliente ORDER BY nome ASC")
    suspend fun getAll(): List<ClienteEntity>

    @Query("SELECT * FROM cliente WHERE id = :id LIMIT 1")
    suspend fun getById(id: Int): ClienteEntity?

    @Query("UPDATE cliente SET codigo = :codigo WHERE id = :id")
    suspend fun setCodigo(id: Int, codigo: Long)
}