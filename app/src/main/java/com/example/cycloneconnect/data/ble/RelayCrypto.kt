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

    private const val VERSION: Byte = 1
    private const val NONCE_BYTES = 12
    private const val TAG_BITS = 128

    private val key = SecretKeySpec(
        MessageDigest.getInstance("SHA-256").digest(APP_SECRET.toByteArray(Charsets.UTF_8)), "AES"
    )
    private val random = SecureRandom()

    /** version (1) + nonce (12) + ciphertext + tag (16) */
    fun seal(text: String): ByteArray {
        val nonce = ByteArray(NONCE_BYTES).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, nonce))
        return byteArrayOf(VERSION) + nonce + cipher.doFinal(text.toByteArray(Charsets.UTF_8))
    }

    /** The original text, or null if this was not sealed by a CycloneConnect app. */
    fun open(bytes: ByteArray): String? {
        if (bytes.size <= 1 + NONCE_BYTES || bytes[0] != VERSION) return null
        return runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, bytes, 1, NONCE_BYTES))
            cipher.doFinal(bytes, 1 + NONCE_BYTES, bytes.size - 1 - NONCE_BYTES).toString(Charsets.UTF_8)
        }.getOrNull()
    }
}
