package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TripEventEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class TripDatabase : RoomDatabase() {
    abstract fun tripEventDao(): TripEventDao

    companion object {
        @Volatile
        private var instance: TripDatabase? = null

        fun getInstance(context: Context): TripDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TripDatabase::class.java,
                    "trip_widget_local.db",
                ).build().also { instance = it }
            }
        }
    }
}
