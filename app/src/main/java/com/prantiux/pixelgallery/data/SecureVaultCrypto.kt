package com.prantiux.pixelgallery.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Cryptographic primitives for Secure Folder vault storage and PIN verification.
 *
 * Uses hardware-backed AndroidKeyStore AES-256-GCM keys and salted PBKDF2-HMAC-SHA256
 * without relying on deprecated androidx.security:security-crypto APIs.
 */
object SecureVaultCrypto {

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val VAULT_KEYSTORE_ALIAS = "PixelGalleryVaultMasterKey"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"

    private const val VERIFIER_ITERATIONS = 120_000
    private const val FILE_PBKDF2_ITERATIONS = 100_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val GCM_IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    private val MAGIC_PGS2 = byteArrayOf('P'.code.toByte(), 'G'.code.toByte(), 'S'.code.toByte(), '2'.code.toByte())
    private const val MODE_KEYSTORE: Byte = 1
    private const val MODE_PIN: Byte = 2

    private val LEGACY_STATIC_SALT = "PixelGallerySecureVaultStaticSalt".toByteArray(Charsets.UTF_8)
    private val secureRandom = SecureRandom()
    private val sessionDerivedKeyCache = java.util.concurrent.ConcurrentHashMap<String, SecretKeySpec>()

    fun clearDerivedFileKeyCache() {
        sessionDerivedKeyCache.clear()
    }

    @Synchronized
    private fun getOrCreateKeystoreKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(VAULT_KEYSTORE_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            VAULT_KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_BITS)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    fun encryptWithKeystore(plaintext: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKeystoreKey())
        val iv = cipher.iv
        require(iv.size == GCM_IV_BYTES) { "Unexpected Keystore GCM IV length: ${iv.size}" }
        val ciphertext = cipher.doFinal(plaintext)
        return ByteArray(iv.size + ciphertext.size).apply {
            System.arraycopy(iv, 0, this, 0, iv.size)
            System.arraycopy(ciphertext, 0, this, iv.size, ciphertext.size)
        }
    }

    fun decryptWithKeystore(blob: ByteArray): ByteArray {
        require(blob.size > GCM_IV_BYTES + 16) { "Corrupted encrypted verifier blob" }
        val iv = blob.copyOfRange(0, GCM_IV_BYTES)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKeystoreKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(blob, GCM_IV_BYTES, blob.size - GCM_IV_BYTES)
    }

    private fun derivePbkdf2(pin: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
        val spec = PBEKeySpec(pin, salt, iterations, KEY_BITS)
        return try {
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun deriveFileAesKey(pin: CharArray, salt: ByteArray, iterations: Int = FILE_PBKDF2_ITERATIONS): SecretKeySpec {
        val cacheKey = if (iterations == FILE_PBKDF2_ITERATIONS) {
            Base64.encodeToString(salt, Base64.NO_WRAP)
        } else null
        if (cacheKey != null) {
            sessionDerivedKeyCache[cacheKey]?.let { return it }
        }
        val keyBytes = derivePbkdf2(pin, salt, iterations)
        val spec = try {
            SecretKeySpec(keyBytes, "AES")
        } finally {
            keyBytes.fill(0)
        }
        if (cacheKey != null) {
            sessionDerivedKeyCache[cacheKey] = spec
        }
        return spec
    }

    /**
     * Generates a random-salted PBKDF2 verifier and wraps it inside AndroidKeyStore AES-GCM.
     */
    fun createEncryptedPinVerifier(pin: CharArray): String {
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val derived = derivePbkdf2(pin, salt, VERIFIER_ITERATIONS)
        val payloadBytes = try {
            val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
            val hashB64 = Base64.encodeToString(derived, Base64.NO_WRAP)
            "v2:$saltB64:$hashB64".toByteArray(Charsets.UTF_8)
        } finally {
            derived.fill(0)
        }
        val wrapped = encryptWithKeystore(payloadBytes)
        payloadBytes.fill(0)
        return Base64.encodeToString(wrapped, Base64.NO_WRAP)
    }

    /**
     * Verifies [pin] against [encryptedVerifier] (preferred) or legacy unsalted SHA-256 hex.
     * Returns Pair(isValid, needsLegacyMigration).
     */
    fun verifyPin(
        pin: CharArray,
        encryptedVerifier: String?,
        legacySha256Hex: String?
    ): Pair<Boolean, Boolean> {
        if (!encryptedVerifier.isNullOrBlank()) {
            return try {
                val blob = Base64.decode(encryptedVerifier, Base64.DEFAULT)
                val payloadBytes = decryptWithKeystore(blob)
                val parts = try {
                    String(payloadBytes, Charsets.UTF_8).split(":")
                } finally {
                    payloadBytes.fill(0)
                }
                if (parts.size != 3 || parts[0] != "v2") return false to false
                val salt = Base64.decode(parts[1], Base64.DEFAULT)
                val expectedHash = Base64.decode(parts[2], Base64.DEFAULT)
                val actualHash = derivePbkdf2(pin, salt, VERIFIER_ITERATIONS)
                val matches = try {
                    MessageDigest.isEqual(actualHash, expectedHash)
                } finally {
                    actualHash.fill(0)
                }
                matches to false
            } catch (_: Exception) {
                false to false
            }
        }

        if (!legacySha256Hex.isNullOrBlank()) {
            val byteBuffer = Charsets.UTF_8.encode(CharBuffer.wrap(pin))
            val pinBytes = ByteArray(byteBuffer.remaining())
            byteBuffer.get(pinBytes)
            val matches = try {
                val digest = MessageDigest.getInstance("SHA-256").digest(pinBytes)
                val computedHex = digest.joinToString("") { "%02x".format(it) }.toByteArray(Charsets.US_ASCII)
                val expectedHex = legacySha256Hex.toByteArray(Charsets.US_ASCII)
                MessageDigest.isEqual(computedHex, expectedHex)
            } finally {
                pinBytes.fill(0)
            }
            return matches to matches
        }

        return false to false
    }

    /**
     * Opens an encrypting stream writing the PGS2 self-describing header (salt + random GCM IV).
     */
    fun openEncryptingStream(outputStream: OutputStream, pin: CharArray?): CipherOutputStream {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        outputStream.write(MAGIC_PGS2)
        if (pin != null) {
            val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
            val iv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
            val key = deriveFileAesKey(pin, salt)
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            outputStream.write(MODE_PIN.toInt())
            outputStream.write(salt)
            outputStream.write(iv)
        } else {
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKeystoreKey())
            val iv = cipher.iv
            require(iv.size == GCM_IV_BYTES) { "Unexpected Keystore GCM IV length: ${iv.size}" }
            outputStream.write(MODE_KEYSTORE.toInt())
            outputStream.write(iv)
        }
        return CipherOutputStream(outputStream, cipher)
    }

    /**
     * Opens a decrypting stream, validating full header, salt, and 12-byte IV reads.
     * Supports seamless decryption of legacy static-salt PIN files without the PGS2 header.
     */
    fun openDecryptingStream(inputStream: InputStream, pin: CharArray?): InputStream {
        val dis = DataInputStream(inputStream)
        val header = ByteArray(MAGIC_PGS2.size)
        try {
            dis.readFully(header)
        } catch (e: EOFException) {
            dis.close()
            throw e
        }

        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        if (header.contentEquals(MAGIC_PGS2)) {
            val mode = dis.readByte()
            when (mode) {
                MODE_KEYSTORE -> {
                    val iv = ByteArray(GCM_IV_BYTES)
                    dis.readFully(iv)
                    cipher.init(Cipher.DECRYPT_MODE, getOrCreateKeystoreKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
                }
                MODE_PIN -> {
                    require(pin != null) { "PIN required to decrypt PIN-protected file" }
                    val salt = ByteArray(SALT_BYTES)
                    val iv = ByteArray(GCM_IV_BYTES)
                    dis.readFully(salt)
                    dis.readFully(iv)
                    val key = deriveFileAesKey(pin, salt)
                    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                }
                else -> {
                    dis.close()
                    throw IllegalStateException("Unsupported secure file mode: $mode")
                }
            }
        } else {
            // Legacy static-salt PIN format: first 4 bytes read were the start of the 12-byte IV.
            if (pin == null) {
                dis.close()
                throw IllegalStateException("Legacy file format requires PIN")
            }
            val iv = ByteArray(GCM_IV_BYTES)
            System.arraycopy(header, 0, iv, 0, header.size)
            dis.readFully(iv, header.size, GCM_IV_BYTES - header.size)
            val key = deriveFileAesKey(pin, LEGACY_STATIC_SALT)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        }
        return CipherInputStream(dis, cipher)
    }

    /**
     * Reads all bytes from a CipherInputStream and closes it so GCM auth-tag validation
     * is enforced before plaintext bytes are decoded or returned.
     */
    fun readFullyAndVerifyGcm(stream: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        stream.use { input ->
            input.copyTo(out)
        }
        return out.toByteArray()
    }

    /**
     * Collision-resistant deterministic non-negative 64-bit ID from file name.
     */
    fun stableIdForFileName(name: String): Long {
        val digest = MessageDigest.getInstance("SHA-256").digest(name.toByteArray(Charsets.UTF_8))
        return ByteBuffer.wrap(digest, 0, 8).long and Long.MAX_VALUE
    }

    fun zeroChars(chars: CharArray?) {
        chars?.fill('\u0000')
    }
}

/**
 * Coordinates window FLAG_SECURE ownership across App Lock and Secure Folder screens,
 * and suppresses spurious background re-locks during expected system permission/share/edit flows.
 */
object AppLockCoordinator {
    @Volatile
    var suppressNextBackgroundLock: Boolean = false

    private var activeSecureScreens = 0

    @Synchronized
    fun setAppLockEnabled(activity: android.app.Activity?, enabled: Boolean) {
        applyWindowSecureFlag(activity)
    }

    @Synchronized
    fun enterSecureScreen(activity: android.app.Activity?) {
        activeSecureScreens++
        applyWindowSecureFlag(activity)
    }

    @Synchronized
    fun exitSecureScreen(activity: android.app.Activity?) {
        if (activeSecureScreens > 0) activeSecureScreens--
        applyWindowSecureFlag(activity)
    }

    private fun applyWindowSecureFlag(activity: android.app.Activity?) {
        val window = activity?.window ?: return
        // Restrict FLAG_SECURE strictly to Secure Folder / PIN setup & entry screens
        // so normal gallery screens remain screenshot-friendly even when App Lock is enabled.
        if (activeSecureScreens > 0) {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}

/**
 * Biometric / device-credential compatibility helper across Android 8–16 (API 26–36).
 * BIOMETRIC_STRONG or DEVICE_CREDENTIAL throws IllegalArgumentException on API < 30.
 */
object DeviceAuthHelper {
    fun canAuthenticate(context: android.content.Context): Boolean {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            androidx.biometric.BiometricManager.from(context).canAuthenticate(
                androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
            ) == androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS
        } else {
            val keyguard = context.getSystemService(android.content.Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
            keyguard?.isDeviceSecure == true ||
                androidx.biometric.BiometricManager.from(context).canAuthenticate(
                    androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
                ) == androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS
        }
    }

    @Suppress("DEPRECATION")
    fun buildPromptInfo(title: String, subtitle: String): androidx.biometric.BiometricPrompt.PromptInfo {
        val builder = androidx.biometric.BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            builder.setAllowedAuthenticators(
                androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
        } else {
            builder.setDeviceCredentialAllowed(true)
        }
        return builder.build()
    }
}
