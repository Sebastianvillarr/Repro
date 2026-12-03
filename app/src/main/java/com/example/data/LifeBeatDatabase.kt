package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        EqPresetEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class LifeBeatDatabase : RoomDatabase() {
    abstract fun lifeBeatDao(): LifeBeatDao

    companion object {
        @Volatile
        private var INSTANCE: LifeBeatDatabase? = null

        fun getInstance(context: Context): LifeBeatDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LifeBeatDatabase::class.java,
                    "lifebeat_database"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
