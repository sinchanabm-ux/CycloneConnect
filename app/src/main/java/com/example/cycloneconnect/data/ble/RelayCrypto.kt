package com.example.cycloneconnect.data.ble

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Encrypts and authenticates everything that goes over Bluetooth (AES-256-GCM).
 *
 * What this gives: someone with an ordinary Bluetooth tool can't read an SOS or its GPS position,
 * can't change one, and can't inject a made-up one.
 *
 * What it can't give: an SOS is meant for any CycloneConnect phone nearby, so every copy of the
 * app holds the same key. Anyone who takes the app (or this source file) apart can extract it.
 * It also doesn't prove who a sender is. That needs verified accounts.
 */
internal object RelayCrypto {
    // All devices must use the same value. Changing it separates them from older installs.
    private const val APP_SECRET = "XkUA8XLE0JUB3ZsZ1JYJbzhirL8rWEKTDonf82LKfFk"

    // To rotate: ship a release that adds version 2 here but still seals with 1, then a later
    // release that seals with 2. Remove 1 only when old installs no longer matter.
    private val cipher = RelayCipher(mapOf<Byte, String>(1.toByte() to APP_SECRET), sealVersion = 1)

    fun seal(text: String): ByteArray = cipher.seal(text)

    /** The original text, or null if this was not sealed by a CycloneConnect app. */
    fun open(bytes: ByteArray): String? = cipher.open(bytes)
}

/** AES-256-GCM with one key per version byte, so a new key can be introduced gradually. */
internal class RelayCipher(secrets: Map<Byte, String>, private val sealVersion: Byte) {
    private val keys = secrets.mapValues { (_, secret) ->
        SecretKeySpec(
            MessageDigest.getInstance("SHA-256").digest(secret.toByteArray(Charsets.UTF_8)), "AES"
        )
    }
    private val random = SecureRandom()

    init {
        require(sealVersion in keys) { "No key for the sealing version" }
    }

    /** version (1) + nonce (12) + ciphertext + tag (16) */
    fun seal(text: String): ByteArray {
        val nonce = ByteArray(NONCE_BYTES).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, keys.getValue(sealVersion), GCMParameterSpec(TAG_BITS, nonce))
        return byteArrayOf(sealVersion) + nonce + cipher.doFinal(text.toByteArray(Charsets.UTF_8))
    }

    fun open(bytes: ByteArray): String? {
        if (bytes.size <= 1 + NONCE_BYTES) return null
        val key = keys[bytes[0]] ?: return null
        return runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, bytes, 1, NONCE_BYTES))
            cipher.doFinal(bytes, 1 + NONCE_BYTES, bytes.size - 1 - NONCE_BYTES).toString(Charsets.UTF_8)
        }.getOrNull()
    }

    private companion object {
        const val NONCE_BYTES = 12
        const val TAG_BITS = 128
    }
}
