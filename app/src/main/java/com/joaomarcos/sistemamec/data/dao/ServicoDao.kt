package com.joaomarcos.sistemamec.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.joaomarcos.sistemamec.data.entity.ServicoEntity

@Dao
interface ServicoDao {

    @Insert
    suspend fun insert(servico: ServicoEntity): Long

    @Update
    suspend fun update(servico: ServicoEntity)

    @Delete
    suspend fun delete(servico: ServicoEntity)

    @Query("SELECT * FROM servico WHERE os_id = :osId ORDER BY id ASC")
    suspend fun getByOs(osId: Int): List<ServicoEntity>

    @Query("SELECT COALESCE(SUM(valor), 0) FROM servico WHERE os_id = :osId")
    suspend fun sumByOs(osId: Int): Double

    @Query(
        """
        SELECT COALESCE(SUM(s.valor), 0) FROM servico s
        INNER JOIN ordem_servico os ON s.os_id = os.id
        WHERE UPPER(TRIM(IFNULL(os.status,''))) != 'FINALIZADA'
        """
    )
    suspend fun sumValorEmOsAbertas(): Double

    @Query(
        """
        SELECT COALESCE(SUM(s.valor), 0) FROM servico s
        INNER JOIN ordem_servico os ON s.os_id = os.id
        WHERE UPPER(TRIM(IFNULL(os.status,''))) = 'FINALIZADA'
        """
    )
    suspend fun sumValorEmOsFechadas(): Double

    @Query("SELECT COALESCE(SUM(valor), 0) FROM servico")
    suspend fun sumValorGeral(): Double
}
