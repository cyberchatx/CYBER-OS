package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        StoreAppEntity::class,
        ChatContactEntity::class,
        EncryptedMessageEntity::class,
        FirewallRuleEntity::class,
        OsToggleEntity::class,
        CortexMessageEntity::class,
        VaultNoteEntity::class,
        CallLogEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class CyberOsDatabase : RoomDatabase() {
    abstract fun storeAppDao(): StoreAppDao
    abstract fun chatDao(): ChatDao
    abstract fun firewallDao(): FirewallDao
    abstract fun osToggleDao(): OsToggleDao
    abstract fun cortexDao(): CortexDao
    abstract fun vaultDao(): VaultDao
    abstract fun callLogDao(): CallLogDao

    companion object {
        @Volatile
        private var instance: CyberOsDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `call_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `phoneNumber` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `simLabel` TEXT NOT NULL,
                        `mode` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): CyberOsDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CyberOsDatabase::class.java,
                    "cyber_os_local.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
