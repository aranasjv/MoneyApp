package com.improvement.moneytracker.core.datastore

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hardware-backed Android Keystore (AES-256-GCM) store for optional BYOK AI API keys
 * and salted SHA-256 storage for the optional 4-digit App Lock PIN.
 * Persists in `moneytracker_secure_keys`, excluded from Auto Backup & device transfers.
 */
@Singleton
class EncryptedApiKeyStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val appContext = context.applicationContext
    private val prefs by lazy {
        appContext.getSharedPreferences(PREFS_FILE_NAME, Context.MODE_PRIVATE)
    }

    suspend fun getApiKey(providerKey: String): String = withContext(Dispatchers.IO) {
        val encoded = prefs.getString(providerKey, null) ?: return@withContext ""
        decrypt(encoded).orEmpty()
    }

    suspend fun hasStoredKey(providerKey: String): Boolean = withContext(Dispatchers.IO) {
        prefs.contains(providerKey)
    }

    suspend fun saveApiKey(providerKey: String, rawValue: String) = withContext(Dispatchers.IO) {
        val clean = rawValue.trim()
        if (clean.isEmpty()) {
            prefs.edit().remove(providerKey).apply()
            return@withContext
        }
        val encrypted = encrypt(clean)
        if (encrypted != null) {
            prefs.edit().putString(providerKey, encrypted).apply()
        }
    }

    suspend fun clearApiKey(providerKey: String) = withContext(Dispatchers.IO) {
        prefs.edit().remove(providerKey).apply()
    }

    suspend fun hasPin(): Boolean = withContext(Dispatchers.IO) {
        !prefs.getString(KEY_APP_PIN_HASH, null).isNullOrBlank()
    }

    suspend fun savePin(pin: String) = withContext(Dispatchers.IO) {
        val clean = pin.trim()
        require(clean.length == 4 && clean.all { it.isDigit() }) {
            "PIN must be exactly 4 digits."
        }
        val salt = ByteArray(PIN_SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val digest = sha256(salt, clean)
        val encoded = "${Base64.encodeToString(salt, Base64.NO_WRAP)}:${Base64.encodeToString(digest, Base64.NO_WRAP)}"
        prefs.edit().putString(KEY_APP_PIN_HASH, encoded).apply()
    }

    suspend fun verifyPin(pin: String): Boolean = withContext(Dispatchers.IO) {
        val stored = prefs.getString(KEY_APP_PIN_HASH, null) ?: return@withContext false
        val parts = stored.split(':')
        if (parts.size != 2) return@withContext false
        val salt = runCatching { Base64.decode(parts[0], Base64.NO_WRAP) }.getOrNull() ?: return@withContext false
        val expectedHash = runCatching { Base64.decode(parts[1], Base64.NO_WRAP) }.getOrNull() ?: return@withContext false
        val actualHash = sha256(salt, pin.trim())
        MessageDigest.isEqual(expectedHash, actualHash)
    }

    suspend fun clearPin() = withContext(Dispatchers.IO) {
        prefs.edit().remove(KEY_APP_PIN_HASH).apply()
    }

    private fun sha256(salt: ByteArray, rawPin: String): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        return digest.digest(rawPin.toByteArray(Charsets.UTF_8))
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) {
            return existing.secretKey
        }
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(AES_KEY_SIZE_BITS)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun encrypt(plainText: String): String? = runCatching {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val cipherText = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + cipherText.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(cipherText, 0, combined, 1 + iv.size, cipherText.size)
        Base64.encodeToString(combined, Base64.NO_WRAP)
    }.getOrNull()

    private fun decrypt(encoded: String): String? = runCatching {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        if (combined.isEmpty()) return null
        val ivLength = combined[0].toInt() and 0xFF
        if (ivLength <= 0 || combined.size <= 1 + ivLength) return null
        val iv = combined.copyOfRange(1, 1 + ivLength)
        val cipherText = combined.copyOfRange(1 + ivLength, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        String(cipher.doFinal(cipherText), Charsets.UTF_8)
    }.getOrNull()

    companion object {
        const val PREFS_FILE_NAME = "moneytracker_secure_keys"
        const val KEY_GEMINI_API = "gemini_api_key"
        const val KEY_DEEPSEEK_API = "deepseek_api_key"
        private const val KEY_APP_PIN_HASH = "app_lock_pin_sha256"
        private const val PIN_SALT_BYTES = 16

        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "moneytracker_api_key_aes_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val AES_KEY_SIZE_BITS = 256
        private const val GCM_TAG_LENGTH_BITS = 128
    }
}
