package com.prantiux.pixelgallery.smartalbum

import com.prantiux.pixelgallery.data.MediaLabelEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SmartAlbumGeneratorTest {

    @Test
    fun fromId_resolvesKnownAndRejectsUnknownCategories() {
        val docs = SmartAlbumGenerator.fromId("${SmartAlbumGenerator.SMART_PREFIX}documents")
        assertNotNull(docs)
        assertEquals("Documents", docs?.displayName)

        assertNull(SmartAlbumGenerator.fromId("regular_album_id"))
        assertNull(SmartAlbumGenerator.fromId("${SmartAlbumGenerator.SMART_PREFIX}nonexistent"))
    }

    @Test
    fun findMatchingLabels_documentsMatchesOcrTextAndExcludesLowConfidence() {
        val documents = SmartAlbumGenerator.fromId("${SmartAlbumGenerator.SMART_PREFIX}documents")!!
        val entities = listOf(
            MediaLabelEntity(1L, "document,text,invoice", "document:0.88,text:0.88,invoice:0.90"),
            MediaLabelEntity(2L, "paper", "paper:0.50"), // Below documents minConfidence (0.65)
            MediaLabelEntity(3L, "mountain,sky", "mountain:0.95,sky:0.91")
        )

        val matched = SmartAlbumGenerator.findMatchingLabels(entities, documents)
        assertEquals(listOf(1L), matched.map { it.mediaId })
    }

    @Test
    fun findMatchingLabels_animalsSuppressesWeakMatchButKeepsStrongPositiveWithPerson() {
        val animals = SmartAlbumGenerator.fromId("${SmartAlbumGenerator.SMART_PREFIX}animals")!!
        val entities = listOf(
            MediaLabelEntity(1L, "dog,person", "dog:0.80,person:0.92"), // weak positive + strong negative >= 0.85 -> suppressed
            MediaLabelEntity(2L, "dog,pet", "dog:0.88,pet:0.84"),
            MediaLabelEntity(3L, "dog,person", "dog:0.92,person:0.92") // strong positive >= 0.85 -> kept
        )

        val matched = SmartAlbumGenerator.findMatchingLabels(entities, animals)
        assertEquals(listOf(2L, 3L), matched.map { it.mediaId })
    }
}
