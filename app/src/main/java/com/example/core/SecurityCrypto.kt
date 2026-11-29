package com.example.core

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object SecurityCrypto {
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val TAG_LEN_BITS = 128
    private const val PBKDF2_ITERATIONS = 65536
    private const val KEY_LEN_BITS = 256

    fun generateSalt(): String {
        val bytes = ByteArray(SALT_LEN)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$salt:$pin".toByteArray(Charsets.UTF_8)
        val hash = digest.digest(input)
        return hash.joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(pin: String, salt: String?, expectedHash: String?): Boolean {
        if (salt.isNullOrEmpty() || expectedHash.isNullOrEmpty()) return false
        return hashPin(pin, salt) == expectedHash
    }

    fun encryptBackupJson(plainJson: String, password: String): ByteArray {
        require(password.length >= 4) { "رمز پشتیبان‌گیری باید حداقل ۴ کاراکتر باشد." }
        val random = SecureRandom()
        val salt = ByteArray(SALT_LEN).also { random.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { random.nextBytes(it) }
        val key = deriveAesKey(password, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_LEN_BITS, iv))
        val encrypted = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))

        val header = "GLBK1".toByteArray(Charsets.US_ASCII)
        return header + salt + iv + encrypted
    }

    fun decryptBackupJson(payload: ByteArray, password: String): String {
        val header = "GLBK1".toByteArray(Charsets.US_ASCII)
        if (payload.size <= header.size + SALT_LEN + IV_LEN) {
            throw IllegalArgumentException("فایل پشتیبان نامعتبر است.")
        }
        val fileHeader = payload.copyOfRange(0, header.size)
        if (!fileHeader.contentEquals(header)) {
            throw IllegalArgumentException("فرمت فایل پشتیبان پشتیبانی نمی‌شود.")
        }
        val saltStart = header.size
        val ivStart = saltStart + SALT_LEN
        val dataStart = ivStart + IV_LEN
        val salt = payload.copyOfRange(saltStart, ivStart)
        val iv = payload.copyOfRange(ivStart, dataStart)
        val cipherBytes = payload.copyOfRange(dataStart, payload.size)

        val key = deriveAesKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_LEN_BITS, iv))
        val plain = cipher.doFinal(cipherBytes)
        return String(plain, Charsets.UTF_8)
    }

    private fun deriveAesKey(password: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LEN_BITS)
        val secret = factory.generateSecret(spec)
        return SecretKeySpec(secret.encoded, "AES")
    }
}
