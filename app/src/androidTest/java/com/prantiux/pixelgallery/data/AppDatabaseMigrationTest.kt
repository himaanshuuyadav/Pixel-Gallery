package com.prantiux.pixelgallery.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Verifies Room exported schema v7, end-to-end migrations from v1 -> v7,
 * and chunked DAO operations (> 999 IDs) against SQLite limits.
 */
@RunWith(AndroidJUnit4::class)
class AppDatabaseMigrationTest {

    companion object {
        private const val MIGRATION_DB_NAME = "migration_test_db"
        private const val SCHEMA_DB_NAME = "schema_v7_test_db"
    }

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(MIGRATION_DB_NAME)
        context.deleteDatabase(SCHEMA_DB_NAME)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(MIGRATION_DB_NAME)
        context.deleteDatabase(SCHEMA_DB_NAME)
    }

    @Test
    fun exportedSchemaV7_createsValidDatabase() {
        helper.createDatabase(SCHEMA_DB_NAME, 7).use { db ->
            assertTrue(db.isOpen)
        }
    }

    @Test
    fun migrate1To7_preservesDataAndPassesRoomSchemaValidation() {
        // Seed a realistic v1 database containing only the initial `favorites` table.
        val v1Helper = object : SQLiteOpenHelper(context, MIGRATION_DB_NAME, null, 1) {
            override fun onCreate(db: SQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `favorites` (
                        `mediaId` INTEGER NOT NULL PRIMARY KEY,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("INSERT INTO `favorites` (`mediaId`, `timestamp`) VALUES (42, 1700000000000)")
            }

            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        v1Helper.writableDatabase.close()

        // Opening via Room with ALL_MIGRATIONS validates every table, column, and index at v7.
        val migratedDb = Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            MIGRATION_DB_NAME
        )
            .addMigrations(*AppDatabase.ALL_MIGRATIONS)
            .build()

        try {
            runBlocking {
                assertTrue(migratedDb.favoriteDao().isFavorite(42L))

                // Exercise v4/v5/v6/v7 media table and v2/v3 media_labels INNER JOIN search
                migratedDb.mediaDao().insertAll(
                    listOf(
                        MediaEntity(
                            id = 42L,
                            uri = "content://media/external/images/media/42",
                            displayName = "IMG_0042.jpg",
                            dateAdded = 1700000000L,
                            bucketId = "camera",
                            bucketName = "Camera",
                            mimeType = "image/jpeg",
                            width = 4000,
                            height = 3000,
                            size = 2_500_000L,
                            duration = null,
                            isVideo = false,
                            path = "/storage/emulated/0/DCIM/Camera/IMG_0042.jpg",
                            dateGroupDay = "2023-11-14",
                            dateGroupMonth = "2023-11"
                        )
                    )
                )
                assertEquals(1, migratedDb.mediaDao().getMediaCount())

                migratedDb.mediaLabelDao().insert(
                    MediaLabelEntity(
                        mediaId = 42L,
                        labels = "cat,document",
                        labelsWithConfidence = "cat:0.95,document:0.88"
                    )
                )
                val labels = migratedDb.mediaLabelDao().searchByLabel("document")
                assertEquals(1, labels.size)
                assertEquals(42L, labels.first().mediaId)
            }
        } finally {
            migratedDb.close()
        }
    }

    @Test
    fun chunkedMediaQueriesAndDeletes_exceedingSqlite999Limit_succeed() {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            runBlocking {
                val count = 1200
                val entities = (1L..count).map { id ->
                    MediaEntity(
                        id = id,
                        uri = "content://media/external/images/media/$id",
                        displayName = "IMG_$id.jpg",
                        dateAdded = 1700000000L + id,
                        bucketId = "b1",
                        bucketName = "Camera",
                        mimeType = "image/jpeg",
                        width = 1000,
                        height = 1000,
                        size = 1024L,
                        duration = null,
                        isVideo = false,
                        path = "/DCIM/Camera/IMG_$id.jpg",
                        dateGroupDay = "2023-11-14",
                        dateGroupMonth = "2023-11"
                    )
                }
                db.mediaDao().insertAll(entities)
                val ids = (1L..count).toList()

                val fetched = db.mediaDao().getMediaByIdsChunked(ids)
                assertEquals(count, fetched.size)

                db.mediaDao().deleteByIdsChunked(ids)
                assertEquals(0, db.mediaDao().getMediaCount())
            }
        } finally {
            db.close()
        }
    }
}
