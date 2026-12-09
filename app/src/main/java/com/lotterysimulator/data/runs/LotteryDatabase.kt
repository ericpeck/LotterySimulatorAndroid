package com.lotterysimulator.data.runs

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [SavedRunEntity::class], version = 2, exportSchema = false)
abstract class LotteryDatabase : RoomDatabase() {
    abstract fun savedRunDao(): SavedRunDao

    companion object {
        @Volatile
        private var instance: LotteryDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE saved_runs ADD COLUMN snapshotBlob TEXT NOT NULL DEFAULT ''")
            }
        }

        fun get(context: Context): LotteryDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LotteryDatabase::class.java,
                    "lottery_simulator.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { created ->
                        instance = created
                    }
            }
        }
    }
}
