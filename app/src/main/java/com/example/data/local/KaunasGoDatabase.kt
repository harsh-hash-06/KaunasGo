package com.example.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        StopEntity::class,
        RouteEntity::class,
        RecentSearchEntity::class,
        SavedPlaceEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class KaunasGoDatabase : RoomDatabase() {
    abstract fun stopDao(): StopDao
    abstract fun routeDao(): RouteDao
    abstract fun recentSearchDao(): RecentSearchDao
    abstract fun savedPlaceDao(): SavedPlaceDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS saved_places (
                        id TEXT NOT NULL PRIMARY KEY,
                        userId TEXT NOT NULL,
                        placeType TEXT NOT NULL,
                        name TEXT NOT NULL,
                        address TEXT NOT NULL,
                        latitude REAL NOT NULL,
                        longitude REAL NOT NULL,
                        updatedAtEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE saved_places ADD COLUMN nameLt TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE saved_places ADD COLUMN nameEn TEXT NOT NULL DEFAULT ''")
            }
        }
    }
}
