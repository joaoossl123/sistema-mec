package com.joaomarcos.sistemamec.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.joaomarcos.sistemamec.data.entity.OrdemServicoEntity

@Dao
interface OrdemServicoDao {

    @Insert
    suspend fun insert(ordemServico: OrdemServicoEntity): Long

    @Update
    suspend fun update(ordemServico: OrdemServicoEntity)

    @Delete
    suspend fun delete(ordemServico: OrdemServicoEntity)

    @Query("SELECT * FROM ordem_servico ORDER BY id DESC")
    suspend fun getAll(): List<OrdemServicoEntity>

    @Query("SELECT * FROM ordem_servico WHERE id = :id LIMIT 1")
    suspend fun getById(id: Int): OrdemServicoEntity?

    @Query("UPDATE ordem_servico SET valor_total = :total WHERE id = :osId")
    suspend fun updateTotal(osId: Int, total: Double)

    @Query("UPDATE ordem_servico SET status = :status WHERE id = :osId")
    suspend fun updateStatus(osId: Int, status: String)

    @Query("UPDATE ordem_servico SET pago = :pago WHERE id = :osId")
    suspend fun updatePago(osId: Int, pago: Int)

    @Query("UPDATE ordem_servico SET codigo = :codigo WHERE id = :osId")
    suspend fun setCodigo(osId: Int, codigo: Long)

    @Query(
        """SELECT COALESCE(SUM(valor_total), 0) FROM ordem_servico 
        WHERE UPPER(TRIM(IFNULL(status,''))) != 'FINALIZADA'"""
    )
    suspend fun sumValorTotalOsAbertas(): Double

    @Query(
        """SELECT COALESCE(SUM(valor_total), 0) FROM ordem_servico 
        WHERE UPPER(TRIM(IFNULL(status,''))) = 'FINALIZADA'"""
    )
    suspend fun sumValorTotalOsFechadas(): Double

    @Query(
        """SELECT COALESCE(SUM(valor_total), 0) FROM ordem_servico 
        WHERE UPPER(TRIM(IFNULL(status,''))) = 'FINALIZADA' AND IFNULL(pago, 0) = 0"""
    )
    suspend fun sumValorAReceber(): Double

    @Query("SELECT COALESCE(SUM(valor_total), 0) FROM ordem_servico WHERE IFNULL(pago, 0) = 1")
    suspend fun sumValorRecebido(): Double

    @Query(
        """SELECT COUNT(*) FROM ordem_servico 
        WHERE UPPER(TRIM(IFNULL(status,''))) != 'FINALIZADA'"""
    )
    suspend fun countOsAbertas(): Int

    @Query(
        """SELECT COUNT(*) FROM ordem_servico 
        WHERE UPPER(TRIM(IFNULL(status,''))) = 'FINALIZADA'"""
    )
    suspend fun countOsFechadas(): Int

    @Query(
        """SELECT * FROM ordem_servico 
        WHERE UPPER(TRIM(IFNULL(status,''))) != 'FINALIZADA' 
        ORDER BY id DESC"""
    )
    suspend fun getAbertas(): List<OrdemServicoEntity>

    @Query(
        """SELECT * FROM ordem_servico 
        WHERE UPPER(TRIM(IFNULL(status,''))) = 'FINALIZADA' 
        ORDER BY id DESC"""
    )
    suspend fun getFechadas(): List<OrdemServicoEntity>
}
