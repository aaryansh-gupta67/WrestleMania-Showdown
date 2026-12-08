package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SqlCareerProfileEntity::class,
        SqlMatchRecordEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class ShowdownSqlDatabase : RoomDatabase() {

    abstract fun careerSqlDao(): CareerSqlDao

    companion object {
        @Volatile
        private var instance: ShowdownSqlDatabase? = null

        fun getInstance(context: Context): ShowdownSqlDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ShowdownSqlDatabase::class.java,
                    "wrestlemania_showdown.db",
                ).build().also { instance = it }
            }
        }
    }
}
