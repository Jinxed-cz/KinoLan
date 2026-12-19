package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities =
    [
      PlaylistEntity::class,
      PlaylistItemEntity::class,
      MediaProgressEntity::class,
      MediaSubtitleEntity::class,
    ],
  version = 3,
  exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun playlistDao(): PlaylistDao

  abstract fun mediaProgressDao(): MediaProgressDao

  abstract fun mediaSubtitleDao(): MediaSubtitleDao

  companion object {
    @Volatile private var instance: AppDatabase? = null

    fun getInstance(context: Context): AppDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "kinolan_database.db",
              )
              .fallbackToDestructiveMigration(dropAllTables = true)
              .build()
              .also { instance = it }
        }
    }
  }
}
