package com.example.data.crypto

import android.content.Context
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedPayload(
    val cipherTextBase64: String,
    val ivBase64: String,
    val keyFingerprint: String,
    val algorithm: String = ALGORITHM_LABEL
)

data class EcKeyMaterial(
    val publicKeyBase64: String,
    val privateKeyBase64: String,
    val safetyNumber: String,
    val shortFingerprint: String
)

data class CryptoSelfTestResult(
    val passed: Boolean,
    val algorithm: String,
    val encryptMicros: Long,
    val decryptMicros: Long,
    val sampleHash: String,
    val deviceFingerprint: String
)

const val ALGORITHM_LABEL = "ECDH-P256 + AES-256-GCM"
private const val GCM_TAG_BITS = 128
private const val GCM_IV_BYTES = 12
private const val PREFS_NAME = "cyber_os_keystore_prefs"
private const val KEY_DEVICE_PUB = "device_ec_pub"
private const val KEY_DEVICE_PRIV = "device_ec_priv"
private const val KEY_VAULT_SECRET = "vault_aes_256"

/**
 * Real cryptographic engine providing:
 * - EC P-256 (secp256r1) identity & peer keypairs
 * - ECDH shared secret agreement + SHA-256 key derivation
 * - AES-256-GCM authenticated encryption with fresh random 96-bit IVs
 * - Deterministic 60-digit Safety Number fingerprint verification
 */
class CyberCryptoEngine(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val secureRandom = SecureRandom()

    val deviceKeyPair: KeyPair by lazy { loadOrCreateDeviceKeyPair() }
    val vaultSecretKey: SecretKey by lazy { loadOrCreateVaultKey() }

    val devicePublicKeyBase64: String
        get() = Base64.encodeToString(deviceKeyPair.public.encoded, Base64.NO_WRAP)

    val deviceShortFingerprint: String
        get() = shortFingerprint(deviceKeyPair.public.encoded)

    private fun loadOrCreateDeviceKeyPair(): KeyPair {
        val pubB64 = prefs.getString(KEY_DEVICE_PUB, null)
        val privB64 = prefs.getString(KEY_DEVICE_PRIV, null)
        if (!pubB64.isNullOrBlank() && !privB64.isNullOrBlank()) {
            return runCatching {
                val kf = KeyFactory.getInstance("EC")
                val pub = kf.generatePublic(X509EncodedKeySpec(Base64.decode(pubB64, Base64.NO_WRAP)))
                val priv = kf.generatePrivate(PKCS8EncodedKeySpec(Base64.decode(privB64, Base64.NO_WRAP)))
                KeyPair(pub, priv)
            }.getOrElse { generateAndSaveDeviceKeyPair() }
        }
        return generateAndSaveDeviceKeyPair()
    }

    private fun generateAndSaveDeviceKeyPair(): KeyPair {
        val kp = generateFreshEcKeyPair()
        prefs.edit()
            .putString(KEY_DEVICE_PUB, Base64.encodeToString(kp.public.encoded, Base64.NO_WRAP))
            .putString(KEY_DEVICE_PRIV, Base64.encodeToString(kp.private.encoded, Base64.NO_WRAP))
            .commit()
        return kp
    }

    private fun loadOrCreateVaultKey(): SecretKey {
        val existing = prefs.getString(KEY_VAULT_SECRET, null)
        if (!existing.isNullOrBlank()) {
            val bytes = Base64.decode(existing, Base64.NO_WRAP)
            if (bytes.size == 32) return SecretKeySpec(bytes, "AES")
        }
        val bytes = ByteArray(32).also { secureRandom.nextBytes(it) }
        prefs.edit()
            .putString(KEY_VAULT_SECRET, Base64.encodeToString(bytes, Base64.NO_WRAP))
            .commit()
        return SecretKeySpec(bytes, "AES")
    }

    fun generateFreshEcKeyPair(): KeyPair {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
        return generator.generateKeyPair()
    }

    fun createContactKeyMaterial(): EcKeyMaterial {
        val kp = generateFreshEcKeyPair()
        val pubB64 = Base64.encodeToString(kp.public.encoded, Base64.NO_WRAP)
        val privB64 = Base64.encodeToString(kp.private.encoded, Base64.NO_WRAP)
        val safety = computeSafetyNumber(deviceKeyPair.public.encoded, kp.public.encoded)
        val shortFp = shortFingerprint(kp.public.encoded)
        return EcKeyMaterial(pubB64, privB64, safety, shortFp)
    }

    fun deriveSharedKey(peerPublicKeyBase64: String, localPrivateKey: PrivateKey = deviceKeyPair.private): SecretKey {
        val kf = KeyFactory.getInstance("EC")
        val peerPub: PublicKey = kf.generatePublic(X509EncodedKeySpec(Base64.decode(peerPublicKeyBase64, Base64.NO_WRAP)))
        val ka = KeyAgreement.getInstance("ECDH")
        ka.init(localPrivateKey)
        ka.doPhase(peerPub, true)
        val rawShared = ka.generateSecret()
        val digest = MessageDigest.getInstance("SHA-256").digest(rawShared)
        return SecretKeySpec(digest, "AES")
    }

    fun encryptForPeer(plaintext: String, peerPublicKeyBase64: String): EncryptedPayload {
        val sharedKey = deriveSharedKey(peerPublicKeyBase64, deviceKeyPair.private)
        val fp = shortFingerprint(Base64.decode(peerPublicKeyBase64, Base64.NO_WRAP))
        return encryptAesGcm(plaintext, sharedKey, fp, ALGORITHM_LABEL)
    }

    fun decryptFromPeer(cipherTextBase64: String, ivBase64: String, peerPublicKeyBase64: String): String {
        val sharedKey = deriveSharedKey(peerPublicKeyBase64, deviceKeyPair.private)
        return decryptAesGcm(cipherTextBase64, ivBase64, sharedKey)
    }

    fun encodeMessageEnvelope(
        payload: EncryptedPayload,
        burnAfterSeconds: Int = 0
    ): String {
        val json = org.json.JSONObject().apply {
            put("v", 1)
            put("alg", payload.algorithm)
            put("senderPub", devicePublicKeyBase64)
            put("senderFp", deviceShortFingerprint)
            put("ct", payload.cipherTextBase64)
            put("iv", payload.ivBase64)
            put("burn", burnAfterSeconds)
            put("ts", System.currentTimeMillis())
        }.toString()
        return "cybermsg://" + Base64.encodeToString(
            json.toByteArray(StandardCharsets.UTF_8),
            Base64.NO_WRAP or Base64.URL_SAFE
        )
    }

    data class DecodedMessageEnvelope(
        val senderPublicKeyBase64: String,
        val senderFingerprint: String,
        val cipherTextBase64: String,
        val ivBase64: String,
        val algorithm: String,
        val burnAfterSeconds: Int,
        val timestamp: Long
    )

    fun decodeMessageEnvelope(raw: String): DecodedMessageEnvelope {
        val cleaned = raw.trim().removePrefix("cybermsg://")
        val jsonStr = String(
            Base64.decode(cleaned, Base64.NO_WRAP or Base64.URL_SAFE),
            StandardCharsets.UTF_8
        )
        val o = org.json.JSONObject(jsonStr)
        require(o.optInt("v", 0) == 1) { "Nicht unterstütztes cybermsg-Format." }
        return DecodedMessageEnvelope(
            senderPublicKeyBase64 = o.getString("senderPub"),
            senderFingerprint = o.getString("senderFp"),
            cipherTextBase64 = o.getString("ct"),
            ivBase64 = o.getString("iv"),
            algorithm = o.optString("alg", ALGORITHM_LABEL),
            burnAfterSeconds = o.optInt("burn", 0),
            timestamp = o.optLong("ts", System.currentTimeMillis())
        )
    }

    fun encryptVaultNote(plaintext: String): EncryptedPayload {
        val fp = shortFingerprint(vaultSecretKey.encoded)
        return encryptAesGcm(plaintext, vaultSecretKey, fp, "AES-256-GCM (Tresor)")
    }

    fun decryptVaultNote(cipherTextBase64: String, ivBase64: String): String {
        return decryptAesGcm(cipherTextBase64, ivBase64, vaultSecretKey)
    }

    private fun encryptAesGcm(
        plaintext: String,
        secretKey: SecretKey,
        fingerprint: String,
        algorithmLabel: String
    ): EncryptedPayload {
        val iv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val cipherBytes = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        return EncryptedPayload(
            cipherTextBase64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP),
            ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP),
            keyFingerprint = fingerprint,
            algorithm = algorithmLabel
        )
    }

    private fun decryptAesGcm(
        cipherTextBase64: String,
        ivBase64: String,
        secretKey: SecretKey
    ): String {
        return runCatching {
            val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
            val cipherBytes = Base64.decode(cipherTextBase64, Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
        }.getOrElse { "[Entschlüsselung fehlgeschlagen – Schlüssel ungültig]" }
    }

    fun computeSafetyNumber(pubA: ByteArray, pubB: ByteArray): String {
        val cmp = compareByteArrays(pubA, pubB)
        val md = MessageDigest.getInstance("SHA-256")
        if (cmp <= 0) {
            md.update(pubA)
            md.update(pubB)
        } else {
            md.update(pubB)
            md.update(pubA)
        }
        val hash = md.digest()
        val digits = StringBuilder()
        var idx = 0
        repeat(12) {
            val b0 = hash[idx % hash.size].toInt() and 0xFF
            val b1 = hash[(idx + 1) % hash.size].toInt() and 0xFF
            val b2 = hash[(idx + 2) % hash.size].toInt() and 0xFF
            val num = ((b0 shl 16) or (b1 shl 8) or b2) % 100000
            if (digits.isNotEmpty()) digits.append(' ')
            digits.append(num.toString().padStart(5, '0'))
            idx += 2
        }
        return digits.toString()
    }

    fun shortFingerprint(bytes: ByteArray): String {
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes)
        return hash.take(8).joinToString(":") { "%02X".format(it) }
    }

    fun sha256Hex(input: String): String {
        val hash = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(StandardCharsets.UTF_8))
        return hash.joinToString("") { "%02x".format(it) }
    }

    fun runSelfTest(): CryptoSelfTestResult {
        val probe = "CyberOS-ZeroTrust-Probe-${System.nanoTime()}"
        val peer = generateFreshEcKeyPair()
        val peerPubB64 = Base64.encodeToString(peer.public.encoded, Base64.NO_WRAP)

        val t0 = System.nanoTime()
        val enc = encryptForPeer(probe, peerPubB64)
        val t1 = System.nanoTime()
        val dec = decryptFromPeer(enc.cipherTextBase64, enc.ivBase64, peerPubB64)
        val t2 = System.nanoTime()

        return CryptoSelfTestResult(
            passed = dec == probe,
            algorithm = ALGORITHM_LABEL,
            encryptMicros = ((t1 - t0) / 1000L).coerceAtLeast(1L),
            decryptMicros = ((t2 - t1) / 1000L).coerceAtLeast(1L),
            sampleHash = sha256Hex(enc.cipherTextBase64).take(16).uppercase(),
            deviceFingerprint = deviceShortFingerprint
        )
    }

    private fun compareByteArrays(a: ByteArray, b: ByteArray): Int {
        val len = minOf(a.size, b.size)
        for (i in 0 until len) {
            val av = a[i].toInt() and 0xFF
            val bv = b[i].toInt() and 0xFF
            if (av != bv) return av - bv
        }
        return a.size - b.size
    }
}
