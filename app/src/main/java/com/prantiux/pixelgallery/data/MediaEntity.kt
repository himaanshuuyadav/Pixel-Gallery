package com.prantiux.pixelgallery.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "media",
    indices = [
        Index("dateAdded"),                           // Single index for date sorting
        Index("bucketId"),                            // Single index for album grouping
        Index("isVideo"),                             // Single index for image/video filtering
        Index(value = ["isVideo", "dateAdded"]),      // Composite for common filter+sort
        Index(value = ["bucketId", "dateAdded"]),     // Composite for album views
        Index("displayName"),                         // Single index for name-based search
        Index("size"),                                // Single index for size-based filtering
        Index("dateGroupDay"),                        // Index for day group count & selection queries
        Index("dateGroupMonth"),                      // Index for month group count & selection queries
        Index("bucketName")                           // Index for album/search text filtering
    ]
)
data class MediaEntity(
    @PrimaryKey val id: Long,
    val uri: String,
    val displayName: String,
    val dateAdded: Long,
    val bucketId: String?,
    val bucketName: String?,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val size: Long,
    val duration: Long?,
    val isVideo: Boolean,
    val path: String = "",
    val dateGroupDay: String = "",
    val dateGroupMonth: String = ""
)
