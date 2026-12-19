package com.bibiniitech.betculator.data.local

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
  version = 4,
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

    private val MIGRATION_3_4 = object : Migration(3, 4) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE prediction_logs ADD COLUMN isSeeded INTEGER NOT NULL DEFAULT 0")
        db.execSQL(
          """
          UPDATE prediction_logs
          SET isSeeded = 1
          WHERE fixtureId = 'fix_gpl_1'
             OR (fixtureId IS NULL AND recommendedMarket != 'Slip' AND id <= 17)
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
          .addMigrations(MIGRATION_2_3, MIGRATION_3_4)
          .fallbackToDestructiveMigration(dropAllTables = true)
          .build()
          .also { INSTANCE = it }
      }
    }
  }
}
