package com.bibiniitech.betcalculator.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    LeagueEntity::class,
    TeamEntity::class,
    FixtureEntity::class,
    PredictionLogEntity::class,
    SlipLegEntity::class,
  ],
  version = 3,
  exportSchema = false,
)
abstract class BetculatorDatabase : RoomDatabase() {
  abstract fun dao(): BetculatorDao

  companion object {
    @Volatile
    private var INSTANCE: BetculatorDatabase? = null

    private val MIGRATION_2_3 = object : Migration(2, 3) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE fixtures ADD COLUMN kickoffEpochMs INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE fixtures ADD COLUMN isSeeded INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE fixtures SET isSeeded = 1 WHERE id LIKE 'fix_%'")
        db.execSQL("ALTER TABLE prediction_logs ADD COLUMN closingOdds REAL")
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS slip_legs (
            id TEXT NOT NULL PRIMARY KEY,
            matchLabel TEXT NOT NULL,
            leagueName TEXT NOT NULL,
            selection TEXT NOT NULL,
            modelProbability REAL NOT NULL,
            decimalOdds REAL,
            addedAtMillis INTEGER NOT NULL
          )
          """.trimIndent(),
        )
      }
    }

    fun getInstance(context: Context): BetculatorDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          BetculatorDatabase::class.java,
          "betculator_offline.db",
        )
          .addMigrations(MIGRATION_2_3)
          .fallbackToDestructiveMigration(dropAllTables = true)
          .build()
          .also { INSTANCE = it }
      }
    }
  }
}
