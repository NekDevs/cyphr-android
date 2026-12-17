package org.cyphr.app.crypto

import android.content.Context
import android.util.Log
import org.cyphr.app.crypto.EncryptedStoreException
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

data class SenderCheckResult(
    val senderName: String?,
    val senderFingerprint: String?,
    val replayRejected: Boolean,
    val keyChanged: Boolean = false,
    val status: String? = null,
    val senderContactUuid: String? = null
)

sealed class SenderResolution {
    data class KnownContact(
        val contactUuid: String,
        val displayName: String,
        val status: String,
        val keyChanged: Boolean
    ) : SenderResolution()
    data class UnknownKey(val shortFingerprint: String) : SenderResolution()
    data object NoSenderInfo : SenderResolution()
}

data class ContactKeyMeta(
    val contactUuid: String,
    val displayName: String,
    val keyEpoch: Int,
    val status: String,
    val shortFingerprint: String,
    val keyChanged: Boolean = false
)

object ContactKeyStore {

    fun keyFingerprintMatchesMetadata(
        context: Context,
        profileUuid: String,
        contactUuid: String
    ): Boolean {
        val meta = loadContactMetadata(context, profileUuid, contactUuid) ?: return true
        val storedFp = meta.optString("publicKeyFingerprint", "")
        if (storedFp.isEmpty()) return true
        val rawKey = loadContactPublicKey(context, profileUuid, contactUuid) ?: return true
        val computedFp = ExchangeBlob.fingerprint(rawKey)
        return computedFp == storedFp
    }

    fun findContactByFingerprint(
        context: Context,
        profileUuid: String,
        fingerprint: String
    ): String? {
        val contactsDir = File(profileDir(context, profileUuid), "contacts")
        if (!contactsDir.isDirectory) return null
        return contactsDir.listFiles()
            ?.filter { it.isDirectory }
            ?.firstOrNull { dir ->
                val meta = loadContactMetadata(context, profileUuid, dir.name) ?: return@firstOrNull false
                meta.optString("publicKeyFingerprint", "") == fingerprint
            }
            ?.name
    }

    fun resolveSender(
        context: Context,
        profileUuid: String,
        senderPublicKeyBytes: ByteArray?
    ): SenderResolution {
        if (senderPublicKeyBytes == null) return SenderResolution.NoSenderInfo
        val fp = ExchangeBlob.fingerprint(senderPublicKeyBytes)
        val contactUuid = findContactByFingerprint(context, profileUuid, fp)
        if (contactUuid != null) {
            val meta = getContact(context, profileUuid, contactUuid)
            return SenderResolution.KnownContact(
                contactUuid = contactUuid,
                displayName = meta?.displayName ?: contactUuid,
                status = meta?.status ?: "unverified",
                keyChanged = meta?.keyChanged ?: false
            )
        }
        return SenderResolution.UnknownKey(
            shortFingerprint = ExchangeBlob.shortFingerprint(senderPublicKeyBytes)
        )
    }

    private val ISO_8601: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssX", Locale.US).withZone(ZoneOffset.UTC)

    fun resolveAndCheckReplay(
        context: Context,
        profileUuid: String,
        decoded: DecodedPayload
    ): SenderCheckResult {
        val res = resolveSender(context, profileUuid, decoded.senderPublicKeyBytes)
        return when (res) {
            is SenderResolution.KnownContact -> {
                val accepted = ReplayProtectionStore.acceptReceivedCounter(
                    context, profileUuid, res.contactUuid, decoded.replayCounter
                )
                if (!accepted) {
                    SenderCheckResult(null, null, replayRejected = true)
                } else {
                    SenderCheckResult(
                        senderName = res.displayName,
                        senderFingerprint = decoded.senderPublicKeyBytes?.let {
                            ExchangeBlob.shortFingerprint(it)
                        },
                        replayRejected = false,
                        keyChanged = res.keyChanged,
                        status = res.status,
                        senderContactUuid = res.contactUuid
                    )
                }
            }
            is SenderResolution.UnknownKey -> SenderCheckResult(
                senderName = null,
                senderFingerprint = res.shortFingerprint,
                replayRejected = false
            )
            SenderResolution.NoSenderInfo -> SenderCheckResult(
                senderName = null,
                senderFingerprint = null,
                replayRejected = false
            )
        }
    }

    @Throws(EncryptedStoreException::class)
    fun updateContactFromBlob(
        context: Context,
        profileUuid: String,
        contactUuid: String,
        publicKeyBytes: ByteArray,
        algorithmTag: String,
        keyEpoch: Int
    ): Boolean {
        if (!CryptoFeatureFlag.isEnabled) return false
        val meta = loadContactMetadata(context, profileUuid, contactUuid) ?: return false
        val prevKey = loadContactPublicKey(context, profileUuid, contactUuid)
        saveContactPublicKey(context, profileUuid, contactUuid, publicKeyBytes, keyEpoch)
        try {
            val fp = ExchangeBlob.fingerprint(publicKeyBytes)
            meta.put("publicKeyAlgorithm", algorithmTag)
            meta.put("keyEpoch", keyEpoch)
            meta.put("publicKeyFingerprint", fp)
            meta.put("verificationStatus", "unverified")
            saveContactMetadata(context, profileUuid, contactUuid, meta)
        } catch (e: EncryptedStoreException) {
            if (prevKey != null) {
                try {
                    saveContactPublicKey(context, profileUuid, contactUuid, prevKey, meta.optInt("keyEpoch", 1))
                } catch (_: Exception) {
                    Log.w("CyphrContact", "updateContactFromBlob rollback failed")
                }
            }
            throw e
        }
        return true
    }

    fun saveContactWithFullMetadata(
        context: Context,
        profileUuid: String,
        contactUuid: String,
        displayName: String,
        publicKeyBytes: ByteArray,
        algorithmTag: String,
        keyEpoch: Int,
        fingerprint: String,
        verificationStatus: String
    ) {
        saveContactPublicKey(context, profileUuid, contactUuid, publicKeyBytes, keyEpoch)
        val now = ISO_8601.format(Instant.now())
        val json = JSONObject().apply {
            put("contactUuid", contactUuid)
            put("displayName", displayName)
            put("publicKeyAlgorithm", algorithmTag)
            put("keyEpoch", keyEpoch)
            put("publicKeyFingerprint", fingerprint)
            put("verificationStatus", verificationStatus)
            put("createdAt", now)
        }
        saveContactMetadata(context, profileUuid, contactUuid, json)
    }

    @Throws(EncryptedStoreException::class)
    fun updateContactVerificationStatus(
        context: Context,
        profileUuid: String,
        contactUuid: String,
        status: String
    ) {
        val meta = loadContactMetadata(context, profileUuid, contactUuid) ?: return
        meta.put("verificationStatus", status)
        if (status == "verified") {
            meta.put("verifiedAt", ISO_8601.format(Instant.now()))
        }
        saveContactMetadata(context, profileUuid, contactUuid, meta)
    }

    @Throws(EncryptedStoreException::class)
    fun renameContact(
        context: Context,
        profileUuid: String,
        contactUuid: String,
        newName: String
    ): Boolean {
        if (!CryptoFeatureFlag.isEnabled) return false
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return false
        val meta = loadContactMetadata(context, profileUuid, contactUuid) ?: return false
        meta.put("displayName", trimmed)
        saveContactMetadata(context, profileUuid, contactUuid, meta)
        return true
    }

    @Throws(EncryptedStoreException::class)
    fun saveContactPublicKey(
        context: Context,
        profileUuid: String,
        contactUuid: String,
        publicKeyBytes: ByteArray,
        epoch: Int
    ) {
        if (!CryptoFeatureFlag.isEnabled) return
        EncryptedStore.writeBytes(context, File(contactDir(context, profileUuid, contactUuid), "public-key.bin"), publicKeyBytes)
    }

    fun loadContactPublicKey(
        context: Context,
        profileUuid: String,
        contactUuid: String
    ): ByteArray? {
        if (!CryptoFeatureFlag.isEnabled) return null
        return EncryptedStore.readBytes(context, File(contactDir(context, profileUuid, contactUuid), "public-key.bin"))
    }

    @Throws(EncryptedStoreException::class)
    fun saveContactMetadata(
        context: Context,
        profileUuid: String,
        contactUuid: String,
        metadata: JSONObject
    ) {
        if (!CryptoFeatureFlag.isEnabled) return
        EncryptedStore.writeText(
            context,
            File(contactDir(context, profileUuid, contactUuid), "contact-info.json"),
            metadata.toString()
        )
    }

    fun loadContactMetadata(
        context: Context,
        profileUuid: String,
        contactUuid: String
    ): JSONObject? {
        if (!CryptoFeatureFlag.isEnabled) return null
        val text = EncryptedStore.readText(context, File(contactDir(context, profileUuid, contactUuid), "contact-info.json"))
        return if (text != null) try { JSONObject(text) } catch (_: Exception) { Log.w("CyphrContact", "loadContactMetadata JSON failed"); null } else null
    }

    fun listContactKeys(context: Context, profileUuid: String): List<ContactKeyMeta> {
        if (!CryptoFeatureFlag.isEnabled) return emptyList()
        val contactsDir = File(profileDir(context, profileUuid), "contacts")
        if (!contactsDir.isDirectory) return emptyList()
        return contactsDir.listFiles()
            ?.filter { it.isDirectory }
            ?.mapNotNull { dir ->
                val meta = loadContactMetadata(context, profileUuid, dir.name) ?: return@mapNotNull null
                val fp = meta.optString("publicKeyFingerprint", "")
                val keyChanged = fp.isNotEmpty() && !keyFingerprintMatchesMetadata(context, profileUuid, dir.name)
                ContactKeyMeta(
                    contactUuid = dir.name,
                    displayName = meta.optString("displayName", dir.name),
                    keyEpoch = meta.optInt("keyEpoch", 1),
                    status = meta.optString("verificationStatus", "unverified"),
                    shortFingerprint = if (fp.length >= 8) "${fp.substring(0, 4)} ${fp.substring(4, 8)}" else fp,
                    keyChanged = keyChanged
                )
            } ?: emptyList()
    }

    fun getContact(context: Context, profileUuid: String, contactUuid: String): ContactKeyMeta? {
        if (!CryptoFeatureFlag.isEnabled) return null
        val meta = loadContactMetadata(context, profileUuid, contactUuid) ?: return null
        val fp = meta.optString("publicKeyFingerprint", "")
        val keyChanged = fp.isNotEmpty() && !keyFingerprintMatchesMetadata(context, profileUuid, contactUuid)
        return ContactKeyMeta(
            contactUuid = contactUuid,
            displayName = meta.optString("displayName", contactUuid),
            keyEpoch = meta.optInt("keyEpoch", 1),
            status = meta.optString("verificationStatus", "unverified"),
            shortFingerprint = if (fp.length >= 8) "${fp.substring(0, 4)} ${fp.substring(4, 8)}" else fp,
            keyChanged = keyChanged
        )
    }

    fun deleteContactKey(context: Context, profileUuid: String, contactUuid: String) {
        if (!CryptoFeatureFlag.isEnabled) return
        val dir = contactDir(context, profileUuid, contactUuid)
        if (dir.exists()) {
            dir.deleteRecursively()
        }
    }

    fun contactDir(context: Context, profileUuid: String, contactUuid: String): File =
        File(profileDir(context, profileUuid), "contacts/$contactUuid")

    private fun profileDir(context: Context, profileUuid: String): File =
        File(context.filesDir, "cyphr/profiles/$profileUuid")
}
