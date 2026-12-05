package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.LinkVisitEntity

@Database(
    entities = [LinkVisitEntity::class],
    version = 1,
    exportSchema = false
)
abstract class QLinkDatabase : RoomDatabase() {

    abstract fun linkDao(): LinkDao

    companion object {
        @Volatile
        private var INSTANCE: QLinkDatabase? = null

        fun getDatabase(context: Context): QLinkDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    QLinkDatabase::class.java,
                    "qlinkwatcher_local.db"
                ).fallbackToDestructiveMigration().build()
                INSTANCE = instance
                instance
            }
        }
    }
}
