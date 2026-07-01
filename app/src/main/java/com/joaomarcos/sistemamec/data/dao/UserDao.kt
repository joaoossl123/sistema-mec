package com.joaomarcos.sistemamec.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.joaomarcos.sistemamec.data.entity.UserEntity

@Dao
interface UserDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(user: UserEntity): Long

    @Query("SELECT * FROM usuario WHERE email = :email LIMIT 1")
    suspend fun findByEmail(email: String): UserEntity?

    @Query("UPDATE usuario SET token_ativo = :token WHERE id = :userId")
    suspend fun updateToken(userId: Int, token: String)

    @Query("SELECT * FROM usuario WHERE token_ativo = :token LIMIT 1")
    suspend fun findByToken(token: String): UserEntity?
}