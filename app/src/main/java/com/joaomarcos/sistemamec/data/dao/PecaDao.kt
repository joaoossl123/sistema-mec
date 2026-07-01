package com.joaomarcos.sistemamec.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.joaomarcos.sistemamec.data.entity.PecaEntity

@Dao
interface PecaDao {

    @Insert
    suspend fun insert(peca: PecaEntity): Long

    @Update
    suspend fun update(peca: PecaEntity)

    @Delete
    suspend fun delete(peca: PecaEntity)

    @Query("SELECT * FROM peca WHERE os_id = :osId ORDER BY id ASC")
    suspend fun getByOs(osId: Int): List<PecaEntity>

    @Query("SELECT COALESCE(SUM(quantidade * valor), 0) FROM peca WHERE os_id = :osId")
    suspend fun sumByOs(osId: Int): Double

    @Query(
        """
        SELECT COALESCE(SUM(p.quantidade * p.valor), 0) FROM peca p
        INNER JOIN ordem_servico os ON p.os_id = os.id
        WHERE UPPER(TRIM(IFNULL(os.status,''))) != 'FINALIZADA'
        """
    )
    suspend fun sumValorEmOsAbertas(): Double

    @Query(
        """
        SELECT COALESCE(SUM(p.quantidade * p.valor), 0) FROM peca p
        INNER JOIN ordem_servico os ON p.os_id = os.id
        WHERE UPPER(TRIM(IFNULL(os.status,''))) = 'FINALIZADA'
        """
    )
    suspend fun sumValorEmOsFechadas(): Double

    @Query("SELECT COALESCE(SUM(quantidade * valor), 0) FROM peca")
    suspend fun sumValorGeral(): Double
}
