package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CareerProfileEntity::class,
        TruckEntity::class,
        GarageEntity::class,
        HiredDriverEntity::class,
        FineTicketEntity::class,
        FreightRecordEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class GameDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao

    companion object {
        @Volatile
        private var INSTANCE: GameDatabase? = null

        fun getInstance(context: Context): GameDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    GameDatabase::class.java,
                    "rota_brasil_offline.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}
