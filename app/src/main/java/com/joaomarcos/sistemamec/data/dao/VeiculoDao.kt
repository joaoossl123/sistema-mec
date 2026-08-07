package com.joaomarcos.sistemamec.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.joaomarcos.sistemamec.data.entity.VeiculoEntity

@Dao
interface VeiculoDao {

    @Insert
    suspend fun insert(veiculo: VeiculoEntity): Long

    @Update
    suspend fun update(veiculo: VeiculoEntity)

    @Delete
    suspend fun delete(veiculo: VeiculoEntity)

    @Query("SELECT * FROM veiculo ORDER BY modelo ASC")
    suspend fun getAll(): List<VeiculoEntity>

    @Query("SELECT * FROM veiculo WHERE cliente_id = :clienteId ORDER BY modelo ASC")
    suspend fun getByCliente(clienteId: Int): List<VeiculoEntity>

    @Query("SELECT * FROM veiculo WHERE id = :id LIMIT 1")
    suspend fun getById(id: Int): VeiculoEntity?

    @Query("UPDATE veiculo SET codigo = :codigo WHERE id = :id")
    suspend fun setCodigo(id: Int, codigo: Long)
}
