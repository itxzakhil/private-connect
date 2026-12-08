package com.example.data.crypto

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

private val Context.cryptoDataStore by preferencesDataStore(name = "privateconnect_keystore")

data class IdentityKeyInfo(
    val publicKeyBase64: String,
    val fingerprint: String
)

data class EncryptedEnvelope(
    val ciphertextBase64: String,
    val ivBase64: String,
    val ephemeralPublicKeyBase64: String,
    val wrappedKeys: Map<String, String>
)

sealed interface DecryptionResult {
    data class Success(
        val text: String,
        val replyPreview: String? = null,
        val attachmentName: String? = null,
        val attachmentMeta: String? = null,
        val mediaThumb: String? = null,
        val voiceDurationSec: Int? = null
    ) : DecryptionResult

    data object KeyUnavailable : DecryptionResult
    data object IntegrityError : DecryptionResult
}

/**
 * Genuine End-to-End Encryption manager using:
 * - AndroidKeyStore AES-256-GCM master wrapping key (hardware-backed where supported)
 * - NIST P-256 (secp256r1) Identity KeyPair + Ephemeral ECDH per message (forward secrecy)
 * - HKDF-SHA256 key derivation + AES-256-GCM authenticated encryption
 */
class CryptoManager(private val appContext: Context) {
    private val mutex = Mutex()
    private val secureRandom = SecureRandom()

    @Volatile
    private var cachedKeyPair: KeyPair? = null

    private fun masterKeyAlias(): String = "privateconnect_master_aes_key_v1"

    private fun getOrCreateMasterKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = ks.getKey(masterKeyAlias(), null) as? SecretKey
        if (existing != null) return existing
        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            masterKeyAlias(),
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    suspend fun getOrCreateIdentityKeyPair(userId: String): KeyPair = mutex.withLock {
        cachedKeyPair?.let { return it }
        val privPrefKey = stringPreferencesKey("ec_priv_$userId")
        val pubPrefKey = stringPreferencesKey("ec_pub_$userId")
        val prefs = appContext.cryptoDataStore.data.first()
        val wrappedPriv = prefs[privPrefKey]
        val pubB64 = prefs[pubPrefKey]
        if (!wrappedPriv.isNullOrBlank() && !pubB64.isNullOrBlank()) {
            runCatching {
                val parts = wrappedPriv.split(":")
                val iv = Base64.decode(parts[0], Base64.NO_WRAP)
                val enc = Base64.decode(parts[1], Base64.NO_WRAP)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(128, iv))
                val privBytes = cipher.doFinal(enc)
                val kf = KeyFactory.getInstance("EC")
                val privKey = kf.generatePrivate(PKCS8EncodedKeySpec(privBytes))
                val pubKey = kf.generatePublic(X509EncodedKeySpec(Base64.decode(pubB64, Base64.NO_WRAP)))
                return KeyPair(pubKey, privKey).also { cachedKeyPair = it }
            }
        }
        return generateAndStoreIdentityKeyPairLocked(userId)
    }

    suspend fun rotateIdentityKeyPair(userId: String): IdentityKeyInfo = mutex.withLock {
        val kp = generateAndStoreIdentityKeyPairLocked(userId)
        val pubB64 = Base64.encodeToString(kp.public.encoded, Base64.NO_WRAP)
        IdentityKeyInfo(pubB64, computeFingerprint(kp.public.encoded))
    }

    private suspend fun generateAndStoreIdentityKeyPairLocked(userId: String): KeyPair {
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
        val kp = kpg.generateKeyPair()

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        val wrappedPriv = cipher.doFinal(kp.private.encoded)
        val wrappedPayload = "${Base64.encodeToString(cipher.iv, Base64.NO_WRAP)}:${Base64.encodeToString(wrappedPriv, Base64.NO_WRAP)}"
        val pubB64 = Base64.encodeToString(kp.public.encoded, Base64.NO_WRAP)

        appContext.cryptoDataStore.edit { prefs ->
            prefs[stringPreferencesKey("ec_priv_$userId")] = wrappedPayload
            prefs[stringPreferencesKey("ec_pub_$userId")] = pubB64
        }
        cachedKeyPair = kp
        return kp
    }

    suspend fun getIdentityKeyInfo(userId: String): IdentityKeyInfo {
        val kp = getOrCreateIdentityKeyPair(userId)
        val pubB64 = Base64.encodeToString(kp.public.encoded, Base64.NO_WRAP)
        return IdentityKeyInfo(pubB64, computeFingerprint(kp.public.encoded))
    }

    fun computeFingerprint(publicKeyBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(publicKeyBytes)
        return digest.take(16).joinToString(":") { "%02X".format(it) }
    }

    /**
     * Computes a deterministic 60-digit Signal-style safety number for peer identity verification.
     */
    fun computeSafetyNumber(
        localUid: String,
        localPubB64: String,
        peerUid: String,
        peerPubB64: String
    ): String {
        val pairs = listOf(localUid to localPubB64, peerUid to peerPubB64).sortedBy { it.first }
        val md = MessageDigest.getInstance("SHA-256")
        pairs.forEach { (uid, pub) ->
            md.update(uid.toByteArray(Charsets.UTF_8))
            md.update(pub.toByteArray(Charsets.UTF_8))
        }
        var hash = md.digest()
        val sb = StringBuilder()
        repeat(12) { chunkIdx ->
            if (chunkIdx % 4 == 0 && chunkIdx > 0) sb.append('\n')
            else if (chunkIdx > 0) sb.append(' ')
            val offset = (chunkIdx * 2) % (hash.size - 3)
            val val24 = ((hash[offset].toInt() and 0xFF) shl 16) or
                ((hash[offset + 1].toInt() and 0xFF) shl 8) or
                (hash[offset + 2].toInt() and 0xFF)
            sb.append("%05d".format(val24 % 100000))
            if (chunkIdx == 5) hash = MessageDigest.getInstance("SHA-256").digest(hash)
        }
        return sb.toString()
    }

    suspend fun encryptPayload(
        senderUid: String,
        conversationId: String,
        recipientPublicKeys: Map<String, String>,
        text: String,
        replyPreview: String? = null,
        attachmentName: String? = null,
        attachmentMeta: String? = null,
        mediaThumb: String? = null,
        voiceDurationSec: Int? = null
    ): EncryptedEnvelope {
        val senderKp = getOrCreateIdentityKeyPair(senderUid)
        val senderPubB64 = Base64.encodeToString(senderKp.public.encoded, Base64.NO_WRAP)
        val allTargets = recipientPublicKeys.toMutableMap().apply {
            if (!containsKey(senderUid)) put(senderUid, senderPubB64)
        }

        // Generate fresh 256-bit Content Encryption Key (CEK)
        val cekBytes = ByteArray(32).also { secureRandom.nextBytes(it) }
        val cekKey = SecretKeySpec(cekBytes, "AES")

        val json = JSONObject().apply {
            put("t", text)
            if (!replyPreview.isNullOrBlank()) put("r", replyPreview)
            if (!attachmentName.isNullOrBlank()) put("an", attachmentName)
            if (!attachmentMeta.isNullOrBlank()) put("am", attachmentMeta)
            if (!mediaThumb.isNullOrBlank()) put("mt", mediaThumb)
            if (voiceDurationSec != null) put("vd", voiceDurationSec)
        }.toString()

        val iv = ByteArray(12).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, cekKey, GCMParameterSpec(128, iv))
        cipher.updateAAD("$conversationId|$senderUid".toByteArray(Charsets.UTF_8))
        val ciphertext = cipher.doFinal(json.toByteArray(Charsets.UTF_8))

        // Generate ephemeral P-256 keypair for forward secrecy
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
        val ephemeralKp = kpg.generateKeyPair()
        val ephPubB64 = Base64.encodeToString(ephemeralKp.public.encoded, Base64.NO_WRAP)

        val kf = KeyFactory.getInstance("EC")
        val wrappedKeys = mutableMapOf<String, String>()
        for ((uid, targetPubB64) in allTargets) {
            if (targetPubB64.isBlank()) continue
            runCatching {
                val targetPub: PublicKey = kf.generatePublic(
                    X509EncodedKeySpec(Base64.decode(targetPubB64, Base64.NO_WRAP))
                )
                val shared = deriveSharedKey(ephemeralKp.private, targetPub, "$conversationId|$uid")
                val wrapIv = ByteArray(12).also { secureRandom.nextBytes(it) }
                val wrapCipher = Cipher.getInstance("AES/GCM/NoPadding")
                wrapCipher.init(Cipher.ENCRYPT_MODE, shared, GCMParameterSpec(128, wrapIv))
                val wrapped = wrapCipher.doFinal(cekBytes)
                wrappedKeys[uid] = "${Base64.encodeToString(wrapIv, Base64.NO_WRAP)}:${Base64.encodeToString(wrapped, Base64.NO_WRAP)}"
            }
        }
        cekBytes.fill(0)

        return EncryptedEnvelope(
            ciphertextBase64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP),
            ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP),
            ephemeralPublicKeyBase64 = ephPubB64,
            wrappedKeys = wrappedKeys
        )
    }

    suspend fun decryptPayload(
        currentUid: String,
        conversationId: String,
        senderUid: String,
        ciphertextBase64: String,
        ivBase64: String,
        ephemeralPublicKeyBase64: String,
        wrappedKeys: Map<String, String>
    ): DecryptionResult {
        val wrapped = wrappedKeys[currentUid] ?: return DecryptionResult.KeyUnavailable
        return try {
            val localKp = getOrCreateIdentityKeyPair(currentUid)
            val kf = KeyFactory.getInstance("EC")
            val ephPub = kf.generatePublic(
                X509EncodedKeySpec(Base64.decode(ephemeralPublicKeyBase64, Base64.NO_WRAP))
            )
            val shared = deriveSharedKey(localKp.private, ephPub, "$conversationId|$currentUid")
            val parts = wrapped.split(":")
            if (parts.size != 2) return DecryptionResult.IntegrityError
            val wrapIv = Base64.decode(parts[0], Base64.NO_WRAP)
            val wrappedCek = Base64.decode(parts[1], Base64.NO_WRAP)

            val unwrapCipher = Cipher.getInstance("AES/GCM/NoPadding")
            unwrapCipher.init(Cipher.DECRYPT_MODE, shared, GCMParameterSpec(128, wrapIv))
            val cekBytes = unwrapCipher.doFinal(wrappedCek)

            val msgCipher = Cipher.getInstance("AES/GCM/NoPadding")
            msgCipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(cekBytes, "AES"),
                GCMParameterSpec(128, Base64.decode(ivBase64, Base64.NO_WRAP))
            )
            msgCipher.updateAAD("$conversationId|$senderUid".toByteArray(Charsets.UTF_8))
            val plainBytes = msgCipher.doFinal(Base64.decode(ciphertextBase64, Base64.NO_WRAP))
            cekBytes.fill(0)

            val json = JSONObject(String(plainBytes, Charsets.UTF_8))
            DecryptionResult.Success(
                text = json.optString("t", ""),
                replyPreview = json.optString("r").takeIf { it.isNotBlank() },
                attachmentName = json.optString("an").takeIf { it.isNotBlank() },
                attachmentMeta = json.optString("am").takeIf { it.isNotBlank() },
                mediaThumb = json.optString("mt").takeIf { it.isNotBlank() },
                voiceDurationSec = if (json.has("vd")) json.optInt("vd") else null
            )
        } catch (_: Exception) {
            DecryptionResult.KeyUnavailable
        }
    }

    private fun deriveSharedKey(privateKey: PrivateKey, publicKey: PublicKey, info: String): SecretKey {
        val ka = KeyAgreement.getInstance("ECDH")
        ka.init(privateKey)
        ka.doPhase(publicKey, true)
        val rawSecret = ka.generateSecret()

        // HKDF-SHA256 Extract & Expand (RFC 5869)
        val extractMac = Mac.getInstance("HmacSHA256")
        extractMac.init(SecretKeySpec(ByteArray(32), "HmacSHA256"))
        val prk = extractMac.doFinal(rawSecret)

        val expandMac = Mac.getInstance("HmacSHA256")
        expandMac.init(SecretKeySpec(prk, "HmacSHA256"))
        expandMac.update(info.toByteArray(Charsets.UTF_8))
        expandMac.update(0x01.toByte())
        val okm = expandMac.doFinal().copyOf(32)
        return SecretKeySpec(okm, "AES")
    }

    fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest("pc_pin_v1:$pin".toByteArray())
        return Base64.encodeToString(digest, Base64.NO_WRAP)
    }
}
