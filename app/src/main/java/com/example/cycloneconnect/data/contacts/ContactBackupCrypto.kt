
package com.example.cycloneconnect.data.contacts

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class ContactBackupPayload(
    val ownerUid: String,
    val exportedAtMillis: Long,
    val contacts: List<ContactEntity>
)

object ContactBackupCrypto {

    private const val MAGIC = "CCBK"
    private const val FORMAT_VERSION = 1

    private const val SALT_SIZE = 16
    private const val IV_SIZE = 12
    private const val KEY_SIZE_BITS = 256
    private const val GCM_TAG_SIZE_BITS = 128

    private const val PBKDF2_ITERATIONS = 310_000
    private const val MIN_ITERATIONS = 210_000
    private const val MAX_ITERATIONS = 500_000

    private const val MAX_BACKUP_SIZE = 10 * 1024 * 1024

    private val secureRandom = SecureRandom()

    /**
     * Converts contacts into JSON and encrypts the payload.
     *
     * The returned byte array is encrypted and can be written
     * directly to a .ccbackup file.
     */
    fun encrypt(
        ownerUid: String,
        contacts: List<ContactEntity>,
        password: CharArray
    ): ByteArray {

        require(ownerUid.isNotBlank()) {
            "Account ID cannot be empty."
        }

        require(password.size >= 8) {
            "Backup password must contain at least 8 characters."
        }

        require(contacts.all { it.ownerUid == ownerUid }) {
            "Backup contains contacts belonging to another account."
        }

        val payload = ContactBackupPayload(
            ownerUid = ownerUid,
            exportedAtMillis = System.currentTimeMillis(),
            contacts = contacts
        )

        val plaintext = payloadToJson(payload)
            .toByteArray(StandardCharsets.UTF_8)

        val salt = ByteArray(SALT_SIZE)
        val iv = ByteArray(IV_SIZE)

        secureRandom.nextBytes(salt)
        secureRandom.nextBytes(iv)

        val headerBytes = createHeader(
            iterations = PBKDF2_ITERATIONS,
            salt = salt,
            iv = iv
        )

        val keyBytes = deriveKey(
            password = password,
            salt = salt,
            iterations = PBKDF2_ITERATIONS
        )

        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")

            cipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(keyBytes, "AES"),
                GCMParameterSpec(GCM_TAG_SIZE_BITS, iv)
            )

            cipher.updateAAD(headerBytes)

            val encryptedData = cipher.doFinal(plaintext)

            return ByteArrayOutputStream().use { output ->
                output.write(headerBytes)
                output.write(encryptedData)
                output.toByteArray()
            }
        } finally {
            plaintext.fill(0)
            keyBytes.fill(0)
        }
    }

    /**
     * Decrypts a .ccbackup file and returns its contact data.
     *
     * An incorrect password or modified backup will fail
     * authentication.
     */
    fun decrypt(
        backupBytes: ByteArray,
        password: CharArray
    ): ContactBackupPayload {

        require(password.size >= 8) {
            "Invalid backup password."
        }

        require(
            backupBytes.size > HEADER_SIZE &&
                    backupBytes.size <= MAX_BACKUP_SIZE
        ) {
            "Invalid backup file size."
        }

        val input = DataInputStream(
            ByteArrayInputStream(backupBytes)
        )

        val magicBytes = ByteArray(4)
        input.readFully(magicBytes)

        require(
            String(magicBytes, StandardCharsets.US_ASCII) == MAGIC
        ) {
            "This is not a CycloneConnect backup file."
        }

        val version = input.readInt()

        require(version == FORMAT_VERSION) {
            "This backup version is not supported."
        }

        val iterations = input.readInt()

        require(
            iterations in MIN_ITERATIONS..MAX_ITERATIONS
        ) {
            "Invalid backup encryption settings."
        }

        val salt = ByteArray(SALT_SIZE)
        val iv = ByteArray(IV_SIZE)

        input.readFully(salt)
        input.readFully(iv)

        val headerBytes = backupBytes.copyOfRange(
            0,
            HEADER_SIZE
        )

        val encryptedData = backupBytes.copyOfRange(
            HEADER_SIZE,
            backupBytes.size
        )

        val keyBytes = deriveKey(
            password = password,
            salt = salt,
            iterations = iterations
        )

        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")

            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(keyBytes, "AES"),
                GCMParameterSpec(GCM_TAG_SIZE_BITS, iv)
            )

            cipher.updateAAD(headerBytes)

            val plaintext = try {
                cipher.doFinal(encryptedData)
            } catch (exception: AEADBadTagException) {
                throw SecurityException(
                    "Incorrect password or damaged backup file.",
                    exception
                )
            }

            try {
                return jsonToPayload(
                    String(plaintext, StandardCharsets.UTF_8)
                )
            } finally {
                plaintext.fill(0)
            }
        } finally {
            keyBytes.fill(0)
        }
    }

    private val HEADER_SIZE =
        4 + 4 + 4 + SALT_SIZE + IV_SIZE

    private fun createHeader(
        iterations: Int,
        salt: ByteArray,
        iv: ByteArray
    ): ByteArray {

        return ByteArrayOutputStream().use { output ->
            DataOutputStream(output).use { data ->
                data.write(MAGIC.toByteArray(StandardCharsets.US_ASCII))
                data.writeInt(FORMAT_VERSION)
                data.writeInt(iterations)
                data.write(salt)
                data.write(iv)
            }

            output.toByteArray()
        }
    }

    private fun deriveKey(
        password: CharArray,
        salt: ByteArray,
        iterations: Int
    ): ByteArray {

        val specification = PBEKeySpec(
            password,
            salt,
            iterations,
            KEY_SIZE_BITS
        )

        return try {
            SecretKeyFactory
                .getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(specification)
                .encoded
        } finally {
            specification.clearPassword()
        }
    }

    private fun payloadToJson(
        payload: ContactBackupPayload
    ): String {

        val contactsArray = JSONArray()

        payload.contacts.forEach { contact ->
            val item = JSONObject().apply {
                put("contactId", contact.contactId)
                put("ownerUid", contact.ownerUid)
                put("name", contact.name)
                put("phoneNumber", contact.phoneNumber)
                put("relationship", contact.relationship)
                put("createdAtMillis", contact.createdAtMillis)
                put("updatedAtMillis", contact.updatedAtMillis)
                put("syncStatus", contact.syncStatus)
                put("isDeleted", contact.isDeleted)
            }

            contactsArray.put(item)
        }

        return JSONObject().apply {
            put("formatVersion", FORMAT_VERSION)
            put("ownerUid", payload.ownerUid)
            put("exportedAtMillis", payload.exportedAtMillis)
            put("contacts", contactsArray)
        }.toString()
    }

    private fun jsonToPayload(jsonString: String): ContactBackupPayload {

        val json = JSONObject(jsonString)

        require(json.getInt("formatVersion") == FORMAT_VERSION) {
            "Unsupported backup data version."
        }

        val ownerUid = json.getString("ownerUid")

        require(ownerUid.isNotBlank()) {
            "Backup account information is missing."
        }

        val exportedAtMillis = json.getLong("exportedAtMillis")
        val contactsArray = json.getJSONArray("contacts")

        val contacts = mutableListOf<ContactEntity>()

        for (index in 0 until contactsArray.length()) {
            val item = contactsArray.getJSONObject(index)

            val contactOwnerUid = item.getString("ownerUid")

            require(contactOwnerUid == ownerUid) {
                "Backup contains contacts belonging to another account."
            }

            contacts.add(
                ContactEntity(
                    contactId = item.getString("contactId"),
                    ownerUid = contactOwnerUid,
                    name = item.getString("name"),
                    phoneNumber = item.getString("phoneNumber"),
                    relationship = item.optString("relationship", ""),
                    createdAtMillis = item.getLong("createdAtMillis"),
                    updatedAtMillis = item.getLong("updatedAtMillis"),
                    syncStatus = item.optString("syncStatus", "PENDING"),
                    isDeleted = item.optBoolean("isDeleted", false)
                )
            )
        }

        return ContactBackupPayload(
            ownerUid = ownerUid,
            exportedAtMillis = exportedAtMillis,
            contacts = contacts
        )
    }
}
