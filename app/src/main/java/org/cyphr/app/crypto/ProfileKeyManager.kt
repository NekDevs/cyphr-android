package org.cyphr.app.crypto

import android.content.Context
import android.util.Log
import com.google.crypto.tink.InsecureSecretKeyAccess
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.TinkProtoKeysetFormat
import com.google.crypto.tink.hybrid.HpkeParameters
import com.google.crypto.tink.hybrid.HpkePrivateKey
import org.cyphr.app.crypto.EncryptedStoreException
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

object ProfileKeyManager {

    private val ALGORITHM_TAG get() = ExchangeBlob.ALGORITHM_TAG

    private val hpkeParams: HpkeParameters by lazy {
        HpkeParameters.builder()
            .setKemId(HpkeParameters.KemId.DHKEM_X25519_HKDF_SHA256)
            .setKdfId(HpkeParameters.KdfId.HKDF_SHA256)
            .setAeadId(HpkeParameters.AeadId.AES_256_GCM)
            .setVariant(HpkeParameters.Variant.NO_PREFIX)
            .build()
    }

    fun generateProfileKeys(context: Context): ByteArray? {
        if (!CryptoFeatureFlag.isEnabled) return null
        return try {
            val handle = KeysetHandle.generateNew(hpkeParams)
            TinkProtoKeysetFormat.serializeKeyset(
                handle,
                InsecureSecretKeyAccess.get(),
                RegistryConfiguration.get()
            )
        } catch (_: Exception) {
            Log.w("CyphrKeys", "generateProfileKeys failed")
            null
        }
    }

    fun saveProfileKeys(context: Context, profileUuid: String, keysetBytes: ByteArray) {
        if (!CryptoFeatureFlag.isEnabled) return
        EncryptedStore.writeBytes(context, File(profileDir(context, profileUuid), "keyset.bin"), keysetBytes)
    }

    fun loadProfileKeys(context: Context, profileUuid: String): ByteArray? {
        if (!CryptoFeatureFlag.isEnabled) return null
        return EncryptedStore.readBytes(context, File(profileDir(context, profileUuid), "keyset.bin"))
    }

    fun profileKeyExists(context: Context, profileUuid: String): Boolean =
        EncryptedStore.hasFileOrBackup(File(profileDir(context, profileUuid), "keyset.bin"))

    @Throws(EncryptedStoreException::class)
    fun loadProfileKeysChecked(context: Context, profileUuid: String): ByteArray? {
        if (!CryptoFeatureFlag.isEnabled) return null
        val file = File(profileDir(context, profileUuid), "keyset.bin")
        if (!EncryptedStore.hasFileOrBackup(file)) return null
        return EncryptedStore.readBytes(context, file)
            ?: throw EncryptedStoreException("Failed to decrypt keyset for profile $profileUuid", null)
    }

    fun getPublicKey(keysetBytes: ByteArray): ByteArray? {
        if (!CryptoFeatureFlag.isEnabled) return null
        return try {
            val handle = TinkProtoKeysetFormat.parseKeyset(
                keysetBytes,
                InsecureSecretKeyAccess.get(),
                RegistryConfiguration.get()
            )
            val primaryKey = handle.getPrimary().getKey()
            val privateKey = primaryKey as? HpkePrivateKey ?: return null
            privateKey.publicKey.publicKeyBytes.toByteArray()
        } catch (_: Exception) {
            Log.w("CyphrKeys", "getPublicKey failed")
            null
        }
    }

    fun saveProfileMetadata(context: Context, profileUuid: String, displayName: String? = null, keyEpoch: Int = 1) {
        if (!CryptoFeatureFlag.isEnabled) return
        val dir = profileDir(context, profileUuid)
        dir.mkdirs()
        val json = JSONObject().apply {
            put("profileUuid", profileUuid)
            put("displayName", displayName ?: defaultDisplayName(profileUuid))
            put("algorithmTag", ALGORITHM_TAG)
            put("createdAt", ISO_8601_DATE_FORMAT.format(Instant.now()))
            put("status", "active")
            put("keyEpoch", keyEpoch)
        }
        writeMetadataFile(context, profileUuid, json)
    }

    fun loadProfileMetadata(context: Context, profileUuid: String): JSONObject? {
        if (!CryptoFeatureFlag.isEnabled) return null
        val text = EncryptedStore.readText(context, File(profileDir(context, profileUuid), "keyset-info.json"))
        return if (text != null) try { JSONObject(text) } catch (_: Exception) { Log.w("CyphrKeys", "loadProfileMetadata JSON failed"); null } else null
    }

    data class ProfileInfo(
        val uuid: String,
        val displayName: String,
        val algorithmTag: String,
        val createdAt: String,
        val status: String,
        val keyEpoch: Int
    )

    fun listProfiles(context: Context): List<ProfileInfo> {
        if (!CryptoFeatureFlag.isEnabled) return emptyList()
        val profilesDir = File(context.filesDir, "cyphr/profiles")
        if (!profilesDir.isDirectory) return emptyList()
        return profilesDir.listFiles()
            ?.filter { it.isDirectory }
            ?.mapNotNull { dir ->
                val meta = loadProfileMetadata(context, dir.name) ?: return@mapNotNull null
                ProfileInfo(
                    uuid = dir.name,
                    displayName = meta.optString("displayName", defaultDisplayName(dir.name)),
                    algorithmTag = meta.optString("algorithmTag", ALGORITHM_TAG),
                    createdAt = meta.optString("createdAt", ""),
                    status = meta.optString("status", "unknown"),
                    keyEpoch = meta.optInt("keyEpoch", 1)
                )
            } ?: emptyList()
    }

    fun rotateProfileKeys(context: Context, profileUuid: String): ByteArray? {
        if (!CryptoFeatureFlag.isEnabled) return null
        return try {
            val currentKeyset = loadProfileKeys(context, profileUuid)
            val prevKeyset = loadPreviousProfileKeys(context, profileUuid)
            val newKeyset = generateProfileKeys(context) ?: return null
            saveProfileKeys(context, profileUuid, newKeyset)
            try {
                val meta = loadProfileMetadata(context, profileUuid)
                    ?: throw EncryptedStoreException("Missing metadata for profile $profileUuid", null)
                val currentEpoch = meta.optInt("keyEpoch", 1)
                meta.put("keyEpoch", currentEpoch + 1)
                meta.put("rotatedAt", ISO_8601_DATE_FORMAT.format(Instant.now()))
                writeMetadataFile(context, profileUuid, meta)
                if (currentKeyset != null) {
                    savePreviousProfileKeys(context, profileUuid, currentKeyset)
                }
            } catch (rollback: Exception) {
                if (currentKeyset != null) {
                    try {
                        saveProfileKeys(context, profileUuid, currentKeyset)
                    } catch (_: Exception) {
                        Log.w("CyphrKeys", "rotateProfileKeys rollback failed")
                    }
                }
                if (prevKeyset != null) {
                    try {
                        savePreviousProfileKeys(context, profileUuid, prevKeyset)
                    } catch (_: Exception) {
                        Log.w("CyphrKeys", "rotateProfileKeys prev rollback failed")
                    }
                }
                throw rollback
            }
            newKeyset
        } catch (_: Exception) {
            Log.w("CyphrKeys", "rotateProfileKeys failed")
            null
        }
    }

    fun loadPreviousProfileKeys(context: Context, profileUuid: String): ByteArray? {
        if (!CryptoFeatureFlag.isEnabled) return null
        return EncryptedStore.readBytes(context, File(profileDir(context, profileUuid), "previous-keyset.bin"))
    }

    private fun savePreviousProfileKeys(context: Context, profileUuid: String, keysetBytes: ByteArray) {
        EncryptedStore.writeBytes(context, File(profileDir(context, profileUuid), "previous-keyset.bin"), keysetBytes)
    }

    private fun writeMetadataFile(context: Context, profileUuid: String, json: JSONObject) {
        EncryptedStore.writeText(context, File(profileDir(context, profileUuid), "keyset-info.json"), json.toString())
    }

    fun isKeyRecentlyRotated(context: Context, profileUuid: String): Boolean {
        val meta = loadProfileMetadata(context, profileUuid) ?: return false
        val rotatedAt = meta.optString("rotatedAt", "")
        if (rotatedAt.isEmpty()) return false
        return try {
            val instant = Instant.from(ISO_8601_DATE_FORMAT.parse(rotatedAt))
            System.currentTimeMillis() - instant.toEpochMilli() < 3600_000L
        } catch (_: Exception) {
            Log.w("CyphrKeys", "isKeyRecentlyRotated date parse failed")
            false
        }
    }

    fun loadActiveProfileUuid(context: Context): String? {
        val file = File(context.filesDir, "cyphr/active-profile.json")
        val text = EncryptedStore.readText(context, file)
        if (text == null) return null
        return try {
            JSONObject(text).optString("activeProfileUuid", "default")
        } catch (_: Exception) {
            Log.w("CyphrKeys", "loadActiveProfileUuid JSON failed")
            null
        }
    }

    fun listAllProfileUuids(context: Context): List<String> {
        val profilesDir = File(context.filesDir, "cyphr/profiles")
        if (!profilesDir.isDirectory) return emptyList()
        return profilesDir.listFiles()
            ?.filter { it.isDirectory }
            ?.map { it.name }
            ?.sorted()
            ?: emptyList()
    }

    fun updateProfileMetadata(context: Context, profileUuid: String, displayName: String) {
        if (!CryptoFeatureFlag.isEnabled) return
        val meta = loadProfileMetadata(context, profileUuid) ?: return
        meta.put("displayName", displayName)
        writeMetadataFile(context, profileUuid, meta)
    }

    fun deleteProfile(context: Context, profileUuid: String): Boolean {
        if (!CryptoFeatureFlag.isEnabled) return false
        val dir = profileDir(context, profileUuid)
        return if (dir.exists()) {
            dir.deleteRecursively()
        } else false
    }

    fun profileDir(context: Context, profileUuid: String): File =
        File(context.filesDir, "cyphr/profiles/$profileUuid")

    private fun defaultDisplayName(uuid: String): String =
        if (uuid == "default") "Personal" else "Profile ${uuid.take(8)}"

    private val ISO_8601_DATE_FORMAT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssX", Locale.US).withZone(ZoneOffset.UTC)
}
