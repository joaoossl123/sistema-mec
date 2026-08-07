package com.joaomarcos.sistemamec.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import com.joaomarcos.sistemamec.data.entity.VistoriaEntity
import com.joaomarcos.sistemamec.data.entity.VistoriaItemEntity

@Dao
interface VistoriaDao {

    @Insert
    suspend fun insertVistoria(vistoria: VistoriaEntity): Long

    @Insert
    suspend fun insertItem(item: VistoriaItemEntity): Long

    @Delete
    suspend fun deleteVistoria(vistoria: VistoriaEntity)

    @Query("SELECT * FROM vistoria WHERE os_id = :osId ORDER BY id DESC")
    suspend fun getByOs(osId: Int): List<VistoriaEntity>

    @Query("SELECT * FROM vistoria ORDER BY id DESC")
    suspend fun getAll(): List<VistoriaEntity>

    @Query("SELECT * FROM vistoria WHERE id = :id LIMIT 1")
    suspend fun getById(id: Int): VistoriaEntity?

    @Query("SELECT * FROM vistoria_item WHERE vistoria_id = :vistoriaId ORDER BY id ASC")
    suspend fun getItens(vistoriaId: Int): List<VistoriaItemEntity>
}
