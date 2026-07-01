package com.joaomarcos.sistemamec.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.joaomarcos.sistemamec.data.dao.ClienteDao
import com.joaomarcos.sistemamec.data.dao.OrdemServicoDao
import com.joaomarcos.sistemamec.data.dao.PecaDao
import com.joaomarcos.sistemamec.data.dao.ServicoDao
import com.joaomarcos.sistemamec.data.dao.UserDao
import com.joaomarcos.sistemamec.data.dao.VeiculoDao
import com.joaomarcos.sistemamec.data.entity.ClienteEntity
import com.joaomarcos.sistemamec.data.entity.OrdemServicoEntity
import com.joaomarcos.sistemamec.data.entity.PecaEntity
import com.joaomarcos.sistemamec.data.entity.ServicoEntity
import com.joaomarcos.sistemamec.data.entity.UserEntity
import com.joaomarcos.sistemamec.data.entity.VeiculoEntity

@Database(
    entities = [
        UserEntity::class,
        ClienteEntity::class,
        VeiculoEntity::class,
        OrdemServicoEntity::class,
        ServicoEntity::class,
        PecaEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun userDao(): UserDao
    abstract fun clienteDao(): ClienteDao
    abstract fun veiculoDao(): VeiculoDao
    abstract fun ordemServicoDao(): OrdemServicoDao
    abstract fun servicoDao(): ServicoDao
    abstract fun pecaDao(): PecaDao

    companion object {
        private const val DB_NAME = "sistemamec.db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE ordem_servico ADD COLUMN pago INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
