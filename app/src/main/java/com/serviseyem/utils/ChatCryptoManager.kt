package com.serviseyem.utils

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.google.firebase.crashlytics.FirebaseCrashlytics
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * 🔐 ChatCryptoManager
 * تشفير وفك تشفير الرسائل بتقنية AES-256-GCM الموثقة لتأمين الرسائل محلياً على الجهاز.
 */
object ChatCryptoManager {

    private const val ALGORITHM_GCM = "AES/GCM/NoPadding"
    private const val LEGACY_ALGORITHM_CBC = "AES/CBC/PKCS5Padding"
    private const val KEYSTORE_ALIAS_GCM = "WAM_Chat_LocalKey_GCM"
    private const val LEGACY_KEYSTORE_ALIAS = "WAM_Chat_LocalKey"
    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 100000
    private const val LEGACY_PBKDF2_ITERATIONS = 10000
    private const val KEY_SIZE_BITS = 256
    private const val SALT_LENGTH = 16
    private const val GCM_IV_LENGTH = 12
    private const val GCM_TAG_LENGTH_BITS = 128
    private const val MAX_CACHED_KEYS = 64

    private val secureRandom = SecureRandom()
    private val derivedKeyCache = java.util.concurrent.ConcurrentHashMap<String, SecretKeySpec>()
    private val legacyDerivedKeyCache = java.util.concurrent.ConcurrentHashMap<String, SecretKeySpec>()

    private fun getOrCreateKeystoreKey(): SecretKey {
        return try {
            val keyStore = KeyStore.getInstance("AndroidKeyStore")
            keyStore.load(null)
            if (!keyStore.containsAlias(KEYSTORE_ALIAS_GCM)) {
                val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                val keyGenSpec = KeyGenParameterSpec.Builder(
                    KEYSTORE_ALIAS_GCM,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(KEY_SIZE_BITS)
                    .setRandomizedEncryptionRequired(true)
                    .build()
                keyGenerator.init(keyGenSpec)
                keyGenerator.generateKey()
            } else {
                val entry = keyStore.getEntry(KEYSTORE_ALIAS_GCM, null) as? KeyStore.SecretKeyEntry
                entry?.secretKey ?: SecurityCryptoUtils.getSecretKey()
            }
        } catch (_: Exception) {
            SecurityCryptoUtils.getSecretKey()
        }
    }

    private fun getLegacyKeystoreKey(): java.security.Key {
        return try {
            val keyStore = KeyStore.getInstance("AndroidKeyStore")
            keyStore.load(null)
            val entry = keyStore.getEntry(LEGACY_KEYSTORE_ALIAS, null) as? KeyStore.SecretKeyEntry
            entry?.secretKey ?: SecurityCryptoUtils.getSecretKey()
        } catch (_: Exception) {
            SecurityCryptoUtils.getSecretKey()
        }
    }

    private fun deriveKeyWithSalt(passphrase: String, salt: ByteArray, iterations: Int = PBKDF2_ITERATIONS): SecretKeySpec {
        val cacheKey = "${base64Encode(salt)}|$iterations|$passphrase"
        derivedKeyCache[cacheKey]?.let { return it }
        val derived = try {
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
            val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, KEY_SIZE_BITS)
            try {
                val tmp = factory.generateSecret(spec)
                SecretKeySpec(tmp.encoded, "AES")
            } finally {
                spec.clearPassword()
            }
        } catch (_: Exception) {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            val combined = passphrase.toByteArray(Charsets.UTF_8) + salt
            SecretKeySpec(digest.digest(combined), "AES")
        }
        if (derivedKeyCache.size >= MAX_CACHED_KEYS) {
            derivedKeyCache.clear()
        }
        derivedKeyCache[cacheKey] = derived
        return derived
    }

    private fun deriveLegacyKeyFromPassphrase(passphrase: String, deterministicV2: Boolean = false): SecretKeySpec {
        val cacheKey = if (deterministicV2) "v2:$passphrase" else "v1:$passphrase"
        legacyDerivedKeyCache[cacheKey]?.let { return it }
        val salt = if (deterministicV2) {
            java.security.MessageDigest.getInstance("SHA-256")
                .digest(("WAM_E2EE_Salt_v2_" + passphrase).toByteArray(Charsets.UTF_8))
                .copyOfRange(0, 16)
        } else {
            passphrase.toByteArray(Charsets.UTF_8)
        }
        val derived = deriveKeyWithSalt(passphrase, salt, LEGACY_PBKDF2_ITERATIONS)
        if (legacyDerivedKeyCache.size >= MAX_CACHED_KEYS) {
            legacyDerivedKeyCache.clear()
        }
        legacyDerivedKeyCache[cacheKey] = derived
        return derived
    }

    private fun base64Encode(bytes: ByteArray): String {
        return try {
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Throwable) {
            java.util.Base64.getEncoder().encodeToString(bytes)
        }
    }

    private fun base64Decode(str: String): ByteArray {
        val clean = str.trim()
        return try {
            Base64.decode(clean, Base64.DEFAULT)
        } catch (_: Throwable) {
            java.util.Base64.getMimeDecoder().decode(clean)
        }
    }

    /**
     * تشفير النص العادي باستخدام AES/GCM/NoPadding مع ملح عشوائي لكل رسالة (للمفاتيح المشتركة) أو IV عتادي
     */
    fun encrypt(plainText: String, roomKey: String? = null): String {
        if (plainText.isBlank()) return plainText
        return try {
            val cipher = Cipher.getInstance(ALGORITHM_GCM)
            val trimmedRoomKey = roomKey?.trim()
            if (!trimmedRoomKey.isNullOrBlank()) {
                val salt = ByteArray(SALT_LENGTH).also { secureRandom.nextBytes(it) }
                val iv = ByteArray(GCM_IV_LENGTH).also { secureRandom.nextBytes(it) }
                val key = deriveKeyWithSalt("WAM_E2EE_v3:$trimmedRoomKey", salt, PBKDF2_ITERATIONS)
                cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
                val encryptedBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
                "enc::gcm2:" + base64Encode(salt + iv + encryptedBytes)
            } else {
                val key = getOrCreateKeystoreKey()
                val (iv, encryptedBytes) = if (key is SecretKeySpec) {
                    val generatedIv = ByteArray(GCM_IV_LENGTH).also { secureRandom.nextBytes(it) }
                    cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, generatedIv))
                    generatedIv to cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
                } else {
                    cipher.init(Cipher.ENCRYPT_MODE, key)
                    val hardwareIv = cipher.iv
                    hardwareIv to cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
                }
                "enc::gcm:" + base64Encode(iv + encryptedBytes)
            }
        } catch (e: Exception) {
            try {
                FirebaseCrashlytics.getInstance().recordException(e)
            } catch (_: Throwable) {}
            throw SecurityException("فشل تشفير البيانات الحساسة بأمان: ${e.message}", e)
        }
    }

    /**
     * فك تشفير النص المشفر مع دعم enc::gcm2 الحديث، وenc::gcm، وAES-CBC القديم
     */
    fun decrypt(cipherText: String, roomKey: String? = null): String {
        if (!cipherText.startsWith("enc::")) return cipherText
        return try {
            val cleanCipher = cipherText.removePrefix("enc::")
            val trimmedRoomKey = roomKey?.trim()

            if (cleanCipher.startsWith("gcm2:")) {
                val combined = base64Decode(cleanCipher.removePrefix("gcm2:"))
                if (combined.size <= SALT_LENGTH + GCM_IV_LENGTH) {
                    throw SecurityException("حمولة GCM2 قصيرة جداً")
                }
                val salt = combined.copyOfRange(0, SALT_LENGTH)
                val iv = combined.copyOfRange(SALT_LENGTH, SALT_LENGTH + GCM_IV_LENGTH)
                val encrypted = combined.copyOfRange(SALT_LENGTH + GCM_IV_LENGTH, combined.size)
                val passphrase = trimmedRoomKey?.let { "WAM_E2EE_v3:$it" } ?: ""
                val key = deriveKeyWithSalt(passphrase, salt, PBKDF2_ITERATIONS)
                val cipher = Cipher.getInstance(ALGORITHM_GCM)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
                return String(cipher.doFinal(encrypted), Charsets.UTF_8)
            }

            if (cleanCipher.startsWith("gcm:")) {
                val combined = base64Decode(cleanCipher.removePrefix("gcm:"))
                if (combined.size <= GCM_IV_LENGTH) {
                    throw SecurityException("حمولة GCM قصيرة جداً")
                }
                val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
                val encrypted = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
                val candidateKeys: List<java.security.Key> = if (!trimmedRoomKey.isNullOrBlank()) {
                    listOf(
                        deriveLegacyKeyFromPassphrase(trimmedRoomKey, deterministicV2 = true),
                        deriveLegacyKeyFromPassphrase(trimmedRoomKey, deterministicV2 = false)
                    )
                } else {
                    listOf(getOrCreateKeystoreKey(), getLegacyKeystoreKey())
                }
                for (key in candidateKeys) {
                    try {
                        val cipher = Cipher.getInstance(ALGORITHM_GCM)
                        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
                        return String(cipher.doFinal(encrypted), Charsets.UTF_8)
                    } catch (_: Exception) {}
                }
                throw SecurityException("تعذر فك التشفير بأي مفتاح صالح")
            }

            val combined = base64Decode(cleanCipher)
            val key = if (!trimmedRoomKey.isNullOrBlank()) {
                deriveLegacyKeyFromPassphrase(trimmedRoomKey, deterministicV2 = false)
            } else {
                getLegacyKeystoreKey()
            }
            val cipher = Cipher.getInstance(LEGACY_ALGORITHM_CBC)
            if (combined.size <= 16) {
                throw SecurityException("حمولة التشفير غير صالحة")
            }
            val iv = combined.copyOfRange(0, 16)
            val encrypted = combined.copyOfRange(16, combined.size)
            cipher.init(Cipher.DECRYPT_MODE, key, IvParameterSpec(iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        } catch (e: Exception) {
            try {
                FirebaseCrashlytics.getInstance().recordException(e)
            } catch (_: Throwable) {}
            throw SecurityException("فشل فك تشفير الرسالة المشفرة (enc::): ${e.message}", e)
        }
    }
}
