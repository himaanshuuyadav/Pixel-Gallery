package com.prantiux.pixelgallery.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

data class BucketInfo(
    val bucketId: String,
    val bucketName: String?,
    val count: Int
)

data class AlbumDetailsInfo(
    val itemCount: Int,
    val photoCount: Int,
    val videoCount: Int,
    val totalSize: Long,
    val minDateAdded: Long,
    val maxDateAdded: Long,
    val samplePath: String?
)

data class DateGroupCount(
    val dateKey: String,
    val maxDateAdded: Long,
    val itemCount: Int
)

data class MediaSyncSignature(
    val id: Long,
    val dateAdded: Long,
    val size: Long,
    val bucketId: String?,
    val displayName: String,
    val dateGroupDay: String
)

@Dao
interface MediaDao {

    // ═════════════════════════════════════════════════════════════════════
    // PRIMARY QUERY - ALL MEDIA (Room-first architecture)
    // ═════════════════════════════════════════════════════════════════════
    @Query("SELECT * FROM media ORDER BY dateAdded DESC, id DESC")
    fun getAllMedia(): Flow<List<MediaEntity>>
    
    @Query("SELECT id FROM media")
    fun getAllMediaIds(): List<Long>

    @Query("SELECT id FROM media WHERE bucketId IS NULL OR bucketId NOT IN (:hiddenIds)")
    fun getMediaIdsExcludingBuckets(hiddenIds: List<String>): List<Long>

    @Query("SELECT id FROM media WHERE bucketId IN (:bucketIds)")
    fun getMediaIdsByBucketIds(bucketIds: List<String>): List<Long>

    @Query("SELECT * FROM media ORDER BY dateAdded DESC, id DESC")
    fun getPagedMedia(): androidx.paging.PagingSource<Int, MediaEntity>



    // ═════════════════════════════════════════════════════════════════════
    // DATE SORTING (Primary sort mode)
    // ═════════════════════════════════════════════════════════════════════
    @Query("SELECT * FROM media ORDER BY dateAdded DESC, id DESC")
    fun getMediaByDateDesc(): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media ORDER BY dateAdded DESC, id DESC")
    fun getPagedMediaByDateDesc(): androidx.paging.PagingSource<Int, MediaEntity>

    @Query("SELECT * FROM media ORDER BY dateAdded ASC, id ASC")
    fun getMediaByDateAsc(): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media ORDER BY dateAdded ASC, id ASC")
    fun getPagedMediaByDateAsc(): androidx.paging.PagingSource<Int, MediaEntity>

    // ═════════════════════════════════════════════════════════════════════
    // NAME SORTING
    // ═════════════════════════════════════════════════════════════════════
    @Query("SELECT * FROM media ORDER BY displayName ASC, id ASC")
    fun getMediaByNameAsc(): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media ORDER BY displayName ASC, id ASC")
    fun getPagedMediaByNameAsc(): androidx.paging.PagingSource<Int, MediaEntity>

    @Query("SELECT * FROM media ORDER BY displayName DESC, id DESC")
    fun getMediaByNameDesc(): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media ORDER BY displayName DESC, id DESC")
    fun getPagedMediaByNameDesc(): androidx.paging.PagingSource<Int, MediaEntity>

    // ═════════════════════════════════════════════════════════════════════
    // SIZE SORTING
    // ═════════════════════════════════════════════════════════════════════
    @Query("SELECT * FROM media ORDER BY size DESC, id DESC")
    fun getMediaBySizeDesc(): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media ORDER BY size DESC, id DESC")
    fun getPagedMediaBySizeDesc(): androidx.paging.PagingSource<Int, MediaEntity>

    @Query("SELECT * FROM media ORDER BY size ASC, id ASC")
    fun getMediaBySizeAsc(): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media ORDER BY size ASC, id ASC")
    fun getPagedMediaBySizeAsc(): androidx.paging.PagingSource<Int, MediaEntity>

    // ═════════════════════════════════════════════════════════════════════
    // TYPE FILTERING (by video/image)
    // ═════════════════════════════════════════════════════════════════════
    @Query("SELECT * FROM media WHERE isVideo = 0 ORDER BY dateAdded DESC, id DESC")
    fun getAllImages(): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media WHERE isVideo = 0")
    suspend fun getAllImagesOnce(): List<MediaEntity>

    // ═════════════════════════════════════════════════════════════════════
    // GET IMAGES BY MULTIPLE BUCKETS (for Photos View album filter)
    // ═════════════════════════════════════════════════════════════════════
    @Query("""
        SELECT * FROM media
        WHERE isVideo = 0 AND bucketId IN (:bucketIds)
        ORDER BY dateAdded DESC, id DESC
    """)
    fun getImagesByBucketIds(bucketIds: List<String>): Flow<List<MediaEntity>>

    @Query("""
        SELECT * FROM media
        WHERE bucketId IN (:bucketIds)
        ORDER BY dateAdded DESC, id DESC
    """)
    fun getPagedMediaByBucketIdsDateDesc(bucketIds: List<String>): androidx.paging.PagingSource<Int, MediaEntity>

    @Query("""
        SELECT * FROM media
        WHERE bucketId IN (:bucketIds)
        ORDER BY dateAdded ASC, id ASC
    """)
    fun getPagedMediaByBucketIdsDateAsc(bucketIds: List<String>): androidx.paging.PagingSource<Int, MediaEntity>

    @Query("""
        SELECT * FROM media
        WHERE bucketId IN (:bucketIds)
        ORDER BY displayName ASC, id ASC
    """)
    fun getPagedMediaByBucketIdsNameAsc(bucketIds: List<String>): androidx.paging.PagingSource<Int, MediaEntity>

    @Query("""
        SELECT * FROM media
        WHERE bucketId IN (:bucketIds)
        ORDER BY displayName DESC, id DESC
    """)
    fun getPagedMediaByBucketIdsNameDesc(bucketIds: List<String>): androidx.paging.PagingSource<Int, MediaEntity>

    @Query("""
        SELECT * FROM media
        WHERE bucketId IN (:bucketIds)
        ORDER BY size DESC, id DESC
    """)
    fun getPagedMediaByBucketIdsSizeDesc(bucketIds: List<String>): androidx.paging.PagingSource<Int, MediaEntity>

    @Query("""
        SELECT * FROM media
        WHERE bucketId IN (:bucketIds)
        ORDER BY size ASC, id ASC
    """)
    fun getPagedMediaByBucketIdsSizeAsc(bucketIds: List<String>): androidx.paging.PagingSource<Int, MediaEntity>

    @Query("SELECT * FROM media WHERE bucketId IS NULL OR bucketId NOT IN (:hiddenIds) ORDER BY dateAdded DESC, id DESC")
    fun getPagedMediaExcludingBucketsDateDesc(hiddenIds: List<String>): androidx.paging.PagingSource<Int, MediaEntity>

    @Query("SELECT * FROM media WHERE bucketId IS NULL OR bucketId NOT IN (:hiddenIds) ORDER BY dateAdded ASC, id ASC")
    fun getPagedMediaExcludingBucketsDateAsc(hiddenIds: List<String>): androidx.paging.PagingSource<Int, MediaEntity>

    @Query("SELECT * FROM media WHERE bucketId IS NULL OR bucketId NOT IN (:hiddenIds) ORDER BY displayName ASC, id ASC")
    fun getPagedMediaExcludingBucketsNameAsc(hiddenIds: List<String>): androidx.paging.PagingSource<Int, MediaEntity>

    @Query("SELECT * FROM media WHERE bucketId IS NULL OR bucketId NOT IN (:hiddenIds) ORDER BY displayName DESC, id DESC")
    fun getPagedMediaExcludingBucketsNameDesc(hiddenIds: List<String>): androidx.paging.PagingSource<Int, MediaEntity>

    @Query("SELECT * FROM media WHERE bucketId IS NULL OR bucketId NOT IN (:hiddenIds) ORDER BY size DESC, id DESC")
    fun getPagedMediaExcludingBucketsSizeDesc(hiddenIds: List<String>): androidx.paging.PagingSource<Int, MediaEntity>

    @Query("SELECT * FROM media WHERE bucketId IS NULL OR bucketId NOT IN (:hiddenIds) ORDER BY size ASC, id ASC")
    fun getPagedMediaExcludingBucketsSizeAsc(hiddenIds: List<String>): androidx.paging.PagingSource<Int, MediaEntity>

    @Query("SELECT * FROM media WHERE isVideo = 1 ORDER BY dateAdded DESC, id DESC")
    fun getAllVideos(): Flow<List<MediaEntity>>

    // ═════════════════════════════════════════════════════════════════════
    // GET VIDEOS BY MULTIPLE BUCKETS (for Photos View album filter)
    // ═════════════════════════════════════════════════════════════════════
    @Query("""
        SELECT * FROM media
        WHERE isVideo = 1 AND bucketId IN (:bucketIds)
        ORDER BY dateAdded DESC, id DESC
    """)
    fun getVideosByBucketIds(bucketIds: List<String>): Flow<List<MediaEntity>>

    // ═════════════════════════════════════════════════════════════════════
    // SEARCH QUERY (Room-based search - displayName + bucketName)
    // ═════════════════════════════════════════════════════════════════════
    @Query("""
        SELECT * FROM media
        WHERE displayName LIKE '%' || :query || '%'
        OR bucketName LIKE '%' || :query || '%'
        ORDER BY dateAdded DESC, id DESC
    """)
    fun searchMedia(query: String): Flow<List<MediaEntity>>

    @Query("""
        SELECT * FROM media
        WHERE displayName LIKE '%' || :query || '%'
        OR bucketName LIKE '%' || :query || '%'
        ORDER BY dateAdded DESC, id DESC
    """)
    fun searchPagedMedia(query: String): androidx.paging.PagingSource<Int, MediaEntity>

    // ═════════════════════════════════════════════════════════════════════

    // GET MEDIA BY BUCKET (for album detail view)
    // ═════════════════════════════════════════════════════════════════════
    @Query("""
        SELECT * FROM media
        WHERE bucketId = :bucketId
        ORDER BY dateAdded DESC, id DESC
    """)
    fun getMediaByBucket(bucketId: String): Flow<List<MediaEntity>>

    @Query("""
        SELECT bucketId, MAX(bucketName) as bucketName, COUNT(*) as count 
        FROM media 
        WHERE bucketId IS NOT NULL 
        GROUP BY bucketId 
        ORDER BY count DESC, bucketId ASC
    """)
    fun getAllBuckets(): List<BucketInfo>

    @Query("""
        SELECT bucketId, MAX(bucketName) as bucketName, COUNT(*) as count 
        FROM media 
        WHERE bucketId IS NOT NULL 
        GROUP BY bucketId 
        ORDER BY count DESC, bucketId ASC
    """)
    fun getAllBucketsFlow(): Flow<List<BucketInfo>>

    @Query("SELECT * FROM media WHERE bucketId = :bucketId ORDER BY dateAdded DESC, id DESC")
    fun getMediaByBucketId(bucketId: String): Flow<List<MediaEntity>>
    
    @Query("SELECT id FROM media WHERE bucketId = :bucketId")
    fun getMediaIdsByAlbumId(bucketId: String): List<Long>

    @Query("SELECT * FROM media WHERE bucketId = :bucketId ORDER BY dateAdded DESC, id DESC LIMIT :limit")
    fun getTopMediaForBucket(bucketId: String, limit: Int): List<MediaEntity>

    /**
     * Single-query cover fetch returning the newest item per bucket using composite index (bucketId, dateAdded).
     */
    @Query("""
        SELECT m.* FROM media m
        INNER JOIN (
            SELECT bucketId, MAX(dateAdded) AS maxDate
            FROM media
            WHERE bucketId IS NOT NULL
            GROUP BY bucketId
        ) latest ON m.bucketId = latest.bucketId AND m.dateAdded = latest.maxDate
        GROUP BY m.bucketId
    """)
    fun getLatestCoverPerBucket(): List<MediaEntity>

    // ═════════════════════════════════════════════════════════════════════
    // DATE GROUP COUNTS & PICKER PAGING QUERIES
    // ═════════════════════════════════════════════════════════════════════
    @Query("""
        SELECT dateGroupDay AS dateKey, MAX(dateAdded) AS maxDateAdded, COUNT(*) AS itemCount
        FROM media
        WHERE dateGroupDay != ''
        GROUP BY dateGroupDay
        ORDER BY maxDateAdded DESC
    """)
    fun getDayGroupCountsAll(): Flow<List<DateGroupCount>>

    @Query("""
        SELECT dateGroupMonth AS dateKey, MAX(dateAdded) AS maxDateAdded, COUNT(*) AS itemCount
        FROM media
        WHERE dateGroupMonth != ''
        GROUP BY dateGroupMonth
        ORDER BY maxDateAdded DESC
    """)
    fun getMonthGroupCountsAll(): Flow<List<DateGroupCount>>

    @Query("""
        SELECT dateGroupDay AS dateKey, MAX(dateAdded) AS maxDateAdded, COUNT(*) AS itemCount
        FROM media
        WHERE bucketId IN (:bucketIds) AND dateGroupDay != ''
        GROUP BY dateGroupDay
        ORDER BY maxDateAdded DESC
    """)
    fun getDayGroupCountsForBuckets(bucketIds: List<String>): Flow<List<DateGroupCount>>

    @Query("""
        SELECT dateGroupMonth AS dateKey, MAX(dateAdded) AS maxDateAdded, COUNT(*) AS itemCount
        FROM media
        WHERE bucketId IN (:bucketIds) AND dateGroupMonth != ''
        GROUP BY dateGroupMonth
        ORDER BY maxDateAdded DESC
    """)
    fun getMonthGroupCountsForBuckets(bucketIds: List<String>): Flow<List<DateGroupCount>>

    @Query("""
        SELECT dateGroupDay AS dateKey, MAX(dateAdded) AS maxDateAdded, COUNT(*) AS itemCount
        FROM media
        WHERE (bucketId IS NULL OR bucketId NOT IN (:hiddenIds)) AND dateGroupDay != ''
        GROUP BY dateGroupDay
        ORDER BY maxDateAdded DESC
    """)
    fun getDayGroupCountsExcludingBuckets(hiddenIds: List<String>): Flow<List<DateGroupCount>>

    @Query("""
        SELECT dateGroupMonth AS dateKey, MAX(dateAdded) AS maxDateAdded, COUNT(*) AS itemCount
        FROM media
        WHERE (bucketId IS NULL OR bucketId NOT IN (:hiddenIds)) AND dateGroupMonth != ''
        GROUP BY dateGroupMonth
        ORDER BY maxDateAdded DESC
    """)
    fun getMonthGroupCountsExcludingBuckets(hiddenIds: List<String>): Flow<List<DateGroupCount>>

    @Query("""
        SELECT * FROM media
        WHERE (:bucketId IS NULL OR bucketId = :bucketId)
          AND (:hasHiddenBuckets = 0 OR bucketId IS NULL OR bucketId NOT IN (:hiddenIds))
          AND (:mediaMode = 0 OR (:mediaMode = 1 AND isVideo = 0) OR (:mediaMode = 2 AND isVideo = 1))
          AND (:hasExactMimes = 0 OR LOWER(mimeType) IN (:exactMimes))
        ORDER BY dateAdded DESC, id DESC
    """)
    fun getPagedPickerMedia(
        bucketId: String?,
        hasHiddenBuckets: Int,
        hiddenIds: List<String>,
        mediaMode: Int,
        hasExactMimes: Int,
        exactMimes: List<String>
    ): androidx.paging.PagingSource<Int, MediaEntity>

    // ═════════════════════════════════════════════════════════════════════
    // SELECTION QUERIES (For Select All in Paging)
    // ═════════════════════════════════════════════════════════════════════
    @Query("SELECT * FROM media WHERE dateGroupDay = :dateGroupDay")
    suspend fun getMediaByDateGroupDay(dateGroupDay: String): List<MediaEntity>

    @Query("SELECT * FROM media WHERE dateGroupMonth = :dateGroupMonth")
    suspend fun getMediaByDateGroupMonth(dateGroupMonth: String): List<MediaEntity>

    @Query("SELECT COUNT(*) FROM media WHERE dateGroupDay = :dateGroupDay")
    suspend fun getDayGroupCountOnce(dateGroupDay: String): Int

    @Query("SELECT COUNT(*) FROM media WHERE dateGroupMonth = :dateGroupMonth")
    suspend fun getMonthGroupCountOnce(dateGroupMonth: String): Int

    @Query("""
        SELECT COUNT(*) FROM media m
        LEFT JOIN media_labels ml ON m.id = ml.mediaId
        WHERE m.isVideo = 0 AND ml.mediaId IS NULL
    """)
    suspend fun getUnlabeledImageCount(): Int

    @Query("""
        SELECT m.* FROM media m
        LEFT JOIN media_labels ml ON m.id = ml.mediaId
        WHERE m.isVideo = 0 AND ml.mediaId IS NULL
        ORDER BY m.dateAdded DESC, m.id DESC
        LIMIT :limit
    """)
    suspend fun getUnlabeledImagesBatch(limit: Int): List<MediaEntity>

    @Query("SELECT * FROM media WHERE bucketId = :bucketId")
    suspend fun getMediaByBucketOnce(bucketId: String): List<MediaEntity>

    @Query("""
        SELECT COUNT(*) AS itemCount,
               COALESCE(SUM(CASE WHEN isVideo = 0 THEN 1 ELSE 0 END), 0) AS photoCount,
               COALESCE(SUM(CASE WHEN isVideo = 1 THEN 1 ELSE 0 END), 0) AS videoCount,
               COALESCE(SUM(size), 0) AS totalSize,
               COALESCE(MIN(dateAdded), 0) AS minDateAdded,
               COALESCE(MAX(dateAdded), 0) AS maxDateAdded,
               MAX(path) AS samplePath
        FROM media
        WHERE bucketId = :bucketId
    """)
    suspend fun getAlbumDetails(bucketId: String): AlbumDetailsInfo?

    // ═════════════════════════════════════════════════════════════════════
    // GET MEDIA BY MULTIPLE BUCKETS (for Photos View album filter)
    // ═════════════════════════════════════════════════════════════════════
    @Query("""
        SELECT * FROM media
        WHERE bucketId IN (:bucketIds)
        ORDER BY dateAdded DESC, id DESC
    """)
    fun getMediaByBucketIds(bucketIds: List<String>): Flow<List<MediaEntity>>

    // ═════════════════════════════════════════════════════════════════════
    // SMART ALBUMS - RECENTLY ADDED
    // ═════════════════════════════════════════════════════════════════════
    @Query("""
        SELECT * FROM media
        WHERE dateAdded >= :threshold
        ORDER BY dateAdded DESC, id DESC
    """)
    fun getRecentlyAdded(threshold: Long): Flow<List<MediaEntity>>

    // ═════════════════════════════════════════════════════════════════════
    // SMART ALBUMS - FAVORITES (JOIN with favorites table)
    // ═════════════════════════════════════════════════════════════════════
    @Query("""
        SELECT m.* FROM media m
        INNER JOIN favorites f ON m.id = f.mediaId
        ORDER BY f.timestamp DESC, m.id DESC
    """)
    fun getFavoriteMedia(): Flow<List<MediaEntity>>

    @Query("""
        SELECT m.* FROM media m
        INNER JOIN favorites f ON m.id = f.mediaId
        WHERE m.bucketId IS NULL OR m.bucketId NOT IN (:hiddenIds)
        ORDER BY f.timestamp DESC, m.id DESC
    """)
    fun getFavoriteMediaExcludingBuckets(hiddenIds: List<String>): Flow<List<MediaEntity>>

    @Query("""
        SELECT COUNT(*) FROM favorites f
        INNER JOIN media m ON f.mediaId = m.id
        WHERE m.bucketId IS NULL OR m.bucketId NOT IN (:hiddenIds)
    """)
    fun getFavoriteCountExcludingBuckets(hiddenIds: List<String>): Flow<Int>

    // ═════════════════════════════════════════════════════════════════════
    // ADVANCED SEARCH - DATE FILTERING (with name search)
    // ═════════════════════════════════════════════════════════════════════
    @Query("""
        SELECT * FROM media
        WHERE (displayName LIKE '%' || :query || '%' OR bucketName LIKE '%' || :query || '%')
        AND dateAdded >= :startMs AND dateAdded <= :endMs
        ORDER BY dateAdded DESC, id DESC
    """)
    fun searchByDateRange(query: String, startMs: Long, endMs: Long): Flow<List<MediaEntity>>

    // ═════════════════════════════════════════════════════════════════════
    // ADVANCED SEARCH - MEDIA TYPE FILTERING (photo/video with name search)
    // ═════════════════════════════════════════════════════════════════════
    @Query("""
        SELECT * FROM media
        WHERE (displayName LIKE '%' || :query || '%' OR bucketName LIKE '%' || :query || '%')
        AND isVideo = :isVideo
        ORDER BY dateAdded DESC, id DESC
    """)
    fun searchByMediaType(query: String, isVideo: Boolean): Flow<List<MediaEntity>>

    // ═════════════════════════════════════════════════════════════════════
    // ADVANCED SEARCH - SIZE FILTERING (with name search)
    // ═════════════════════════════════════════════════════════════════════
    @Query("""
        SELECT * FROM media
        WHERE (displayName LIKE '%' || :query || '%' OR bucketName LIKE '%' || :query || '%')
        AND size BETWEEN :minSize AND :maxSize
        ORDER BY dateAdded DESC, id DESC
    """)
    fun searchBySize(query: String, minSize: Long, maxSize: Long): Flow<List<MediaEntity>>

    // ═════════════════════════════════════════════════════════════════════
    // ADVANCED SEARCH - GIF FILTERING (mimeType)
    // ═════════════════════════════════════════════════════════════════════
    @Query("""
        SELECT * FROM media
        WHERE (displayName LIKE '%' || :query || '%' 
              OR bucketName LIKE '%' || :query || '%')
          AND mimeType LIKE '%gif%'
        ORDER BY dateAdded DESC, id DESC
    """)
    fun searchByGif(query: String): Flow<List<MediaEntity>>

    @Query("""
        SELECT * FROM media
        WHERE mimeType LIKE '%gif%'
        ORDER BY dateAdded DESC, id DESC
    """)
    fun searchByGifOnly(): Flow<List<MediaEntity>>

    // ═════════════════════════════════════════════════════════════════════
    // ADVANCED SEARCH - SCREENSHOT FILTERING (special case)
    // ═════════════════════════════════════════════════════════════════════
    @Query("""
        SELECT * FROM media
        WHERE (displayName LIKE '%' || :query || '%' 
              OR bucketName LIKE '%' || :query || '%')
          AND (bucketName LIKE '%screenshot%' OR displayName LIKE '%screenshot%')
        ORDER BY dateAdded DESC, id DESC
    """)
    fun searchByScreenshots(query: String): Flow<List<MediaEntity>>

    @Query("""
        SELECT * FROM media
        WHERE bucketName LIKE '%screenshot%'
           OR displayName LIKE '%screenshot%'
        ORDER BY dateAdded DESC, id DESC
    """)
    fun searchScreenshotsOnly(): Flow<List<MediaEntity>>

    // ═════════════════════════════════════════════════════════════════════
    // ADVANCED SEARCH - CAMERA FILTERING (special case)
    // ═════════════════════════════════════════════════════════════════════
    @Query("""
        SELECT * FROM media
        WHERE (displayName LIKE '%' || :query || '%' 
              OR bucketName LIKE '%' || :query || '%')
          AND (bucketName LIKE '%camera%' OR bucketName LIKE '%dcim%')
        ORDER BY dateAdded DESC, id DESC
    """)
    fun searchByCamera(query: String): Flow<List<MediaEntity>>

    @Query("""
        SELECT * FROM media
        WHERE bucketName LIKE '%camera%'
           OR bucketName LIKE '%dcim%'
        ORDER BY dateAdded DESC, id DESC
    """)
    fun searchByCameraOnly(): Flow<List<MediaEntity>>

    // ═════════════════════════════════════════════════════════════════════
    // ADVANCED SEARCH - ML LABEL FILTERING (with JOIN to media_labels)
    // ═════════════════════════════════════════════════════════════════════
    @Query("""
        SELECT DISTINCT m.* FROM media m
        INNER JOIN media_labels ml ON m.id = ml.mediaId
        WHERE ml.labels LIKE '%' || :label || '%'
        ORDER BY m.dateAdded DESC, m.id DESC
    """)
    fun searchByLabel(label: String): Flow<List<MediaEntity>>

    // ═════════════════════════════════════════════════════════════════════
    // COMPOSITE SEARCHES - MULTIPLE FILTERS
    // ═════════════════════════════════════════════════════════════════════
    
    // Type + Date
    @Query("""
        SELECT * FROM media
        WHERE (displayName LIKE '%' || :query || '%' OR bucketName LIKE '%' || :query || '%')
        AND isVideo = :isVideo
        AND dateAdded >= :startMs AND dateAdded <= :endMs
        ORDER BY dateAdded DESC, id DESC
    """)
    fun searchByTypeAndDate(query: String, isVideo: Boolean, startMs: Long, endMs: Long): Flow<List<MediaEntity>>

    // Type + Size
    @Query("""
        SELECT * FROM media
        WHERE (displayName LIKE '%' || :query || '%' OR bucketName LIKE '%' || :query || '%')
        AND isVideo = :isVideo
        AND size BETWEEN :minSize AND :maxSize
        ORDER BY dateAdded DESC, id DESC
    """)
    fun searchByTypeAndSize(query: String, isVideo: Boolean, minSize: Long, maxSize: Long): Flow<List<MediaEntity>>

    // Size + Date
    @Query("""
        SELECT * FROM media
        WHERE (displayName LIKE '%' || :query || '%' OR bucketName LIKE '%' || :query || '%')
        AND size BETWEEN :minSize AND :maxSize
        AND dateAdded >= :startMs AND dateAdded <= :endMs
        ORDER BY dateAdded DESC, id DESC
    """)
    fun searchBySizeAndDate(query: String, minSize: Long, maxSize: Long, startMs: Long, endMs: Long): Flow<List<MediaEntity>>

    // Type + Size + Date
    @Query("""
        SELECT * FROM media
        WHERE (displayName LIKE '%' || :query || '%' OR bucketName LIKE '%' || :query || '%')
        AND isVideo = :isVideo
        AND size BETWEEN :minSize AND :maxSize
        AND dateAdded >= :startMs AND dateAdded <= :endMs
        ORDER BY dateAdded DESC, id DESC
    """)
    fun searchByTypeAndSizeAndDate(query: String, isVideo: Boolean, minSize: Long, maxSize: Long, startMs: Long, endMs: Long): Flow<List<MediaEntity>>

    // ═════════════════════════════════════════════════════════════════════
    // UTILITY QUERIES
    // ═════════════════════════════════════════════════════════════════════
    @Query("SELECT id FROM media")
    suspend fun getAllIds(): List<Long>

    @Query("SELECT COUNT(*) FROM media")
    suspend fun getMediaCount(): Int

    @Query("SELECT COUNT(*) FROM media WHERE isVideo = 0")
    suspend fun getImageCount(): Int

    @Query("SELECT * FROM media WHERE id = :id LIMIT 1")
    suspend fun getMediaByIdOnce(id: Long): MediaEntity?

    @Query("SELECT id, dateAdded, size, bucketId, displayName, dateGroupDay FROM media")
    suspend fun getAllSyncSignatures(): List<MediaSyncSignature>

    @Query("SELECT * FROM media WHERE id IN (:ids)")
    suspend fun getMediaByIds(ids: List<Long>): List<MediaEntity>

    @Transaction
    suspend fun getMediaByIdsChunked(ids: List<Long>): List<MediaEntity> {
        if (ids.isEmpty()) return emptyList()
        if (ids.size <= 900) return getMediaByIds(ids)
        return ids.chunked(900).flatMap { getMediaByIds(it) }
    }

    // ═════════════════════════════════════════════════════════════════════
    // SYNC OPERATIONS
    // ═════════════════════════════════════════════════════════════════════
    @Upsert
    suspend fun upsertAll(items: List<MediaEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<MediaEntity>)

    @Query("DELETE FROM media WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("UPDATE media SET bucketId = :bucketId, bucketName = :bucketName, path = :path WHERE id = :id")
    suspend fun updateMediaLocation(id: Long, bucketId: String, bucketName: String, path: String)

    @Transaction
    suspend fun deleteByIdsChunked(ids: List<Long>) {
        if (ids.isEmpty()) return
        ids.chunked(900).forEach { deleteByIds(it) }
    }

    @Query("DELETE FROM media")
    suspend fun deleteAll()
}


