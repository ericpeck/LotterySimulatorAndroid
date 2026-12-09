package com.lotterysimulator.data.runs

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [SavedRunEntity::class], version = 1, exportSchema = false)
abstract class LotteryDatabase : RoomDatabase() {
    abstract fun savedRunDao(): SavedRunDao

    companion object {
        @Volatile
        private var instance: LotteryDatabase? = null

        fun get(context: Context): LotteryDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LotteryDatabase::class.java,
                    "lottery_simulator.db",
                ).build().also { created ->
                    instance = created
                }
            }
        }
    }
}
