package com.prantiux.pixelgallery.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [FavoriteEntity::class, MediaLabelEntity::class, MediaEntity::class], 
    version = 8, 
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun mediaLabelDao(): MediaLabelDao
    abstract fun mediaDao(): MediaDao
    
    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null
        
        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Create media_labels table for ML-based search
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `media_labels` (
                        `mediaId` INTEGER NOT NULL PRIMARY KEY,
                        `labels` TEXT NOT NULL,
                        `processedTimestamp` INTEGER NOT NULL
                    )
                """.trimIndent())
            }
        }
        
        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Add labelsWithConfidence column for confidence-based filtering
                db.execSQL("""
                    ALTER TABLE `media_labels` 
                    ADD COLUMN `labelsWithConfidence` TEXT NOT NULL DEFAULT ''
                """.trimIndent())
            }
        }
        
        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Create media cache table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `media` (
                        `id` INTEGER NOT NULL PRIMARY KEY,
                        `uri` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `dateAdded` INTEGER NOT NULL,
                        `bucketId` TEXT,
                        `bucketName` TEXT,
                        `mimeType` TEXT NOT NULL,
                        `width` INTEGER NOT NULL,
                        `height` INTEGER NOT NULL,
                        `size` INTEGER NOT NULL,
                        `duration` INTEGER,
                        `isVideo` INTEGER NOT NULL,
                        `path` TEXT NOT NULL
                    )
                """.trimIndent())
            }
        }
        
        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Create individual indices for frequently accessed columns
                db.execSQL("CREATE INDEX IF NOT EXISTS index_media_dateAdded ON media(dateAdded)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_media_bucketId ON media(bucketId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_media_isVideo ON media(isVideo)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_media_displayName ON media(displayName)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_media_size ON media(size)")
                
                // Create composite index for common filter + sort pattern
                db.execSQL("CREATE INDEX IF NOT EXISTS index_media_isVideo_dateAdded ON media(isVideo, dateAdded)")
            }
        }
        
        internal val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `media` ADD COLUMN `dateGroupDay` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `media` ADD COLUMN `dateGroupMonth` TEXT NOT NULL DEFAULT ''")
            }
        }
        
        internal val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Create composite index for album views (bucketId + dateAdded)
                db.execSQL("CREATE INDEX IF NOT EXISTS index_media_bucketId_dateAdded ON media(bucketId, dateAdded)")
            }
        }

        internal val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_media_dateGroupDay ON media(dateGroupDay)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_media_dateGroupMonth ON media(dateGroupMonth)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_media_bucketName ON media(bucketName)")
            }
        }

        internal val ALL_MIGRATIONS = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8
        )
        
        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "pixel_gallery_database"
                )
                .addMigrations(*ALL_MIGRATIONS)
                .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
