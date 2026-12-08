package com.prantiux.pixelgallery.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest

class SecureVaultCryptoTest {

    @Test
    fun pinStreamEncryption_roundTripSucceeds_withCorrectPin() {
        val plaintext = "PixelGallery-Secret-Payload-2026".toByteArray(Charsets.UTF_8)
        val encryptedOut = ByteArrayOutputStream()
        val pin = "4829".toCharArray()

        SecureVaultCrypto.openEncryptingStream(encryptedOut, pin).use { cis ->
            cis.write(plaintext)
        }

        val cipherBytes = encryptedOut.toByteArray()
        assertFalse(cipherBytes.contentEquals(plaintext))
        assertEquals("PGS2", String(cipherBytes.copyOfRange(0, 4), Charsets.US_ASCII))

        val decrypted = SecureVaultCrypto.readFullyAndVerifyGcm(
            SecureVaultCrypto.openDecryptingStream(ByteArrayInputStream(cipherBytes), "4829".toCharArray())
        )
        assertArrayEquals(plaintext, decrypted)
    }

    @Test
    fun pinStreamEncryption_failsGcmVerification_withWrongPin() {
        val plaintext = "Sensitive photo bytes".toByteArray(Charsets.UTF_8)
        val encryptedOut = ByteArrayOutputStream()

        SecureVaultCrypto.openEncryptingStream(encryptedOut, "1234".toCharArray()).use { cos ->
            cos.write(plaintext)
        }

        var failed = false
        try {
            SecureVaultCrypto.readFullyAndVerifyGcm(
                SecureVaultCrypto.openDecryptingStream(
                    ByteArrayInputStream(encryptedOut.toByteArray()),
                    "9999".toCharArray()
                )
            )
        } catch (_: Exception) {
            failed = true
        }
        assertTrue("Expected decryption with wrong PIN to fail GCM authentication", failed)
    }

    @Test
    fun legacySha256PinVerifier_validatesAndFlagsMigration_andRejectsWrongPin() {
        val rawPin = "2468"
        val digest = MessageDigest.getInstance("SHA-256").digest(rawPin.toByteArray(Charsets.UTF_8))
        val legacyHex = digest.joinToString("") { "%02x".format(it) }

        val (okMatch, needsMigration) = SecureVaultCrypto.verifyPin(
            pin = "2468".toCharArray(),
            encryptedVerifier = null,
            legacySha256Hex = legacyHex
        )
        assertTrue(okMatch)
        assertTrue(needsMigration)

        val (wrongMatch, wrongMigration) = SecureVaultCrypto.verifyPin(
            pin = "0000".toCharArray(),
            encryptedVerifier = null,
            legacySha256Hex = legacyHex
        )
        assertFalse(wrongMatch)
        assertFalse(wrongMigration)
    }

    @Test
    fun stableIdAndZeroChars_behaveDeterministically() {
        val id1 = SecureVaultCrypto.stableIdForFileName("vault_001.enc")
        val id2 = SecureVaultCrypto.stableIdForFileName("vault_001.enc")
        val id3 = SecureVaultCrypto.stableIdForFileName("vault_002.enc")

        assertTrue(id1 >= 0L)
        assertEquals(id1, id2)
        assertNotEquals(id1, id3)

        val secret = "5678".toCharArray()
        SecureVaultCrypto.zeroChars(secret)
        assertTrue(secret.all { it == '\u0000' })
    }
}
