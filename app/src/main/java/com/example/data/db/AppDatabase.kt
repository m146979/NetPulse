package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        NetPulseEntity::class,
        DisconnectionEventEntity::class,
        AlertRuleEntity::class,
        RoomMeasurementEntity::class,
        CustomPingTargetEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun netPulseDao(): NetPulseDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * v1 -> v2 migration (destructive fallback removed so user telemetry is preserved).
         * v1 is assumed to be the initial template database: only the main history table
         * with the original columns. v2 adds packet loss / IP columns and the extra tables.
         */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `netpulse_history` ADD COLUMN `packetLossPercent` REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `netpulse_history` ADD COLUMN `ipAddress` TEXT NOT NULL DEFAULT ''")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `disconnection_events` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`disconnectedAt` INTEGER NOT NULL, `reconnectedAt` INTEGER, " +
                        "`durationSeconds` INTEGER NOT NULL, `previousNetworkType` TEXT NOT NULL, " +
                        "`networkName` TEXT NOT NULL, `reason` TEXT NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `alert_rules` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                        "`ruleType` TEXT NOT NULL, `thresholdValue` REAL NOT NULL, " +
                        "`isEnabled` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `room_measurements` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `roomName` TEXT NOT NULL, " +
                        "`rssiDbm` INTEGER NOT NULL, `signalLevel` INTEGER NOT NULL, " +
                        "`frequencyMhz` INTEGER NOT NULL, `speedMbps` REAL NOT NULL, " +
                        "`pingMs` REAL NOT NULL, `timestamp` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `custom_ping_targets` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                        "`host` TEXT NOT NULL, `category` TEXT NOT NULL, `isDefault` INTEGER NOT NULL, " +
                        "`lastPingMs` REAL NOT NULL, `createdAt` INTEGER NOT NULL)"
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "netpulse_database"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
