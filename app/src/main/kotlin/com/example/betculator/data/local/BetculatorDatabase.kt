package com.example.betculator.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [
    LeagueEntity::class,
    TeamEntity::class,
    FixtureEntity::class,
    PredictionLogEntity::class,
  ],
  version = 2,
  exportSchema = false,
)
abstract class BetculatorDatabase : RoomDatabase() {
  abstract fun dao(): BetculatorDao

  companion object {
    @Volatile
    private var INSTANCE: BetculatorDatabase? = null

    fun getInstance(context: Context): BetculatorDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          BetculatorDatabase::class.java,
          "betculator_offline.db",
        )
          .fallbackToDestructiveMigration(dropAllTables = true)
          .build()
          .also { INSTANCE = it }
      }
    }
  }
}
