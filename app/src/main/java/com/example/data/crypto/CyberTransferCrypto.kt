package com.example.data.crypto

import android.util.Base64
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Real password/PIN-derived AES-256-GCM encryption envelope for:
 * - Encrypted Serial-USB / cable file transfers (.cyberenc)
 * - Cyber To New Cyber full encrypted device migration bundles (.cyberbak)
 */
object CyberTransferCrypto {
    private const val MAGIC = "CYBEROS_ENC_V1"
    private const val PBKDF2_ITERATIONS = 65_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    private val random = SecureRandom()

    data class SealedEnvelopeInfo(
        val envelopeJson: String,
        val sha256Hex: String,
        val payloadBytesCount: Int
    )

    data class UnsealedEnvelope(
        val fileName: String,
        val mimeType: String,
        val kind: String,
        val dataBytes: ByteArray
    )

    fun sealBytes(
        rawBytes: ByteArray,
        passphrase: String,
        fileName: String,
        mimeType: String = "application/octet-stream",
        kind: String = "FILE"
    ): SealedEnvelopeInfo {
        require(passphrase.length >= 4) { "Passwort/PIN muss mindestens 4 Zeichen lang sein." }
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val key = deriveKey(passphrase, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val encrypted = cipher.doFinal(rawBytes)
        val digestHex = sha256Hex(encrypted)

        val envelope = JSONObject().apply {
            put("magic", MAGIC)
            put("kind", kind)
            put("algorithm", "PBKDF2-HMAC-SHA256 + AES-256-GCM")
            put("iterations", PBKDF2_ITERATIONS)
            put("fileName", fileName)
            put("mimeType", mimeType)
            put("originalSize", rawBytes.size)
            put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            put("cipher", Base64.encodeToString(encrypted, Base64.NO_WRAP))
            put("sha256", digestHex)
            put("createdAt", System.currentTimeMillis())
        }
        val json = envelope.toString()
        return SealedEnvelopeInfo(
            envelopeJson = json,
            sha256Hex = digestHex,
            payloadBytesCount = json.toByteArray(StandardCharsets.UTF_8).size
        )
    }

    fun unsealBytes(envelopeJson: String, passphrase: String): UnsealedEnvelope {
        require(passphrase.length >= 4) { "Passwort/PIN muss mindestens 4 Zeichen lang sein." }
        val json = JSONObject(envelopeJson)
        val magic = json.optString("magic")
        require(magic == MAGIC) { "Ungültiges Cyber-OS-Archivformat." }

        val iterations = json.optInt("iterations", PBKDF2_ITERATIONS)
        val salt = Base64.decode(json.getString("salt"), Base64.NO_WRAP)
        val iv = Base64.decode(json.getString("iv"), Base64.NO_WRAP)
        val cipherBytes = Base64.decode(json.getString("cipher"), Base64.NO_WRAP)
        val expectedHash = json.optString("sha256")
        if (expectedHash.isNotBlank()) {
            val actualHash = sha256Hex(cipherBytes)
            require(actualHash == expectedHash) { "Integritätsprüfung (SHA-256) fehlgeschlagen!" }
        }

        val key = deriveKey(passphrase, salt, iterations)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plaintext = try {
            cipher.doFinal(cipherBytes)
        } catch (_: Exception) {
            throw IllegalArgumentException("Falsche Transfer-PIN oder beschädigte Datei.")
        }

        return UnsealedEnvelope(
            fileName = json.optString("fileName", "cyber_datei"),
            mimeType = json.optString("mimeType", "application/octet-stream"),
            kind = json.optString("kind", "FILE"),
            dataBytes = plaintext
        )
    }

    private fun deriveKey(passphrase: String, salt: ByteArray, iterations: Int = PBKDF2_ITERATIONS): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }

    fun sha256Hex(bytes: ByteArray): String {
        val md = MessageDigest.getInstance("SHA-256").digest(bytes)
        return md.joinToString("") { "%02x".format(it) }
    }
}
