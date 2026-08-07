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
import com.joaomarcos.sistemamec.data.dao.VistoriaDao
import com.joaomarcos.sistemamec.data.entity.ClienteEntity
import com.joaomarcos.sistemamec.data.entity.OrdemServicoEntity
import com.joaomarcos.sistemamec.data.entity.PecaEntity
import com.joaomarcos.sistemamec.data.entity.ServicoEntity
import com.joaomarcos.sistemamec.data.entity.UserEntity
import com.joaomarcos.sistemamec.data.entity.VeiculoEntity
import com.joaomarcos.sistemamec.data.entity.VistoriaEntity
import com.joaomarcos.sistemamec.data.entity.VistoriaItemEntity

@Database(
    entities = [
        UserEntity::class,
        ClienteEntity::class,
        VeiculoEntity::class,
        OrdemServicoEntity::class,
        ServicoEntity::class,
        PecaEntity::class,
        VistoriaEntity::class,
        VistoriaItemEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun userDao(): UserDao
    abstract fun clienteDao(): ClienteDao
    abstract fun veiculoDao(): VeiculoDao
    abstract fun ordemServicoDao(): OrdemServicoDao
    abstract fun servicoDao(): ServicoDao
    abstract fun pecaDao(): PecaDao
    abstract fun vistoriaDao(): VistoriaDao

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

        /** Cria as tabelas de vistoria/checklist (entrada e saída do veículo). */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS vistoria (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        os_id INTEGER NOT NULL,
                        veiculo_id INTEGER NOT NULL,
                        tipo TEXT NOT NULL,
                        data TEXT NOT NULL,
                        quilometragem TEXT NOT NULL,
                        nivel_combustivel TEXT NOT NULL,
                        observacoes TEXT NOT NULL,
                        responsavel TEXT NOT NULL,
                        FOREIGN KEY(os_id) REFERENCES ordem_servico(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vistoria_os_id ON vistoria(os_id)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS vistoria_item (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        vistoria_id INTEGER NOT NULL,
                        item TEXT NOT NULL,
                        estado TEXT NOT NULL,
                        observacao TEXT NOT NULL,
                        FOREIGN KEY(vistoria_id) REFERENCES vistoria(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vistoria_item_vistoria_id ON vistoria_item(vistoria_id)")
            }
        }

        /**
         * Coluna 'codigo' (código global único) em cliente/veículo/OS.
         * Usada na sincronização offline para não duplicar registros no servidor.
         */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cliente ADD COLUMN codigo INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE veiculo ADD COLUMN codigo INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE ordem_servico ADD COLUMN codigo INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
