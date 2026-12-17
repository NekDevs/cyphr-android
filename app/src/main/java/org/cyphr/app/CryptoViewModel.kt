package org.cyphr.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import org.cyphr.app.crypto.CryptoFeatureFlag
import org.cyphr.app.crypto.EncryptedStore
import org.cyphr.app.crypto.EncryptedStoreException
import org.cyphr.app.crypto.ExchangeBlob
import org.cyphr.app.crypto.ProfileKeyManager
import org.cyphr.app.crypto.ProfileKeyManager.ProfileInfo
import org.json.JSONObject
import java.io.File
import java.util.UUID

sealed interface InitializationState {
    data object Loading : InitializationState
    data object Ready : InitializationState
    data class Error(val message: String) : InitializationState
}

class CryptoViewModel : ViewModel() {

    @Volatile
    var activeProfileUuid: String = CryptoState.DEFAULT_PROFILE_UUID
    @Volatile
    var activeProfileName: String = "Personal"
    @Volatile
    var profileKeysetBytes: ByteArray? = null
    @Volatile
    var profilePublicKeyBytes: ByteArray? = null
    @Volatile
    var profileKeyEpoch: Int = 1

    var initializationState: InitializationState by mutableStateOf(InitializationState.Loading)
        private set

    val initializationError: String?
        get() = (initializationState as? InitializationState.Error)?.message

    private var appContext: Context? = null

    fun initialize(context: Context) {
        appContext = context.applicationContext
        if (!CryptoFeatureFlag.isEnabled) {
            initializationState = InitializationState.Ready
            return
        }
        if (profileKeysetBytes != null) return

        try {
            val persisted = loadActiveProfileUuid(context)
            val target = if (persisted != null && profileExists(context, persisted)) persisted else CryptoState.DEFAULT_PROFILE_UUID
            loadProfileIntoMemory(context, target)
            initializationState = InitializationState.Ready
        } catch (e: EncryptedStoreException) {
            initializationState = InitializationState.Error(e.message ?: "Initialization failed")
        }
    }

    fun clearInitializationError() {
        initializationState = InitializationState.Loading
    }

    fun listProfiles(): List<ProfileInfo> {
        val ctx = appContext ?: return emptyList()
        return ProfileKeyManager.listProfiles(ctx)
    }

    fun switchProfile(context: Context, uuid: String): Boolean {
        if (uuid == activeProfileUuid) return true
        val keys = ProfileKeyManager.loadProfileKeys(context, uuid) ?: return false
        val prevUuid = activeProfileUuid
        val prevName = activeProfileName
        val prevKeyset = profileKeysetBytes
        val prevPubKey = profilePublicKeyBytes
        val prevEpoch = profileKeyEpoch
        return try {
            val meta = ProfileKeyManager.loadProfileMetadata(context, uuid)
            activeProfileUuid = uuid
            activeProfileName = meta?.optString("displayName", uuid) ?: uuid
            profileKeysetBytes = keys
            profilePublicKeyBytes = ProfileKeyManager.getPublicKey(keys)
            profileKeyEpoch = meta?.optInt("keyEpoch", 1) ?: 1
            persistActiveProfileUuid(context, uuid)
            if (AppSettings.getSelectedContactUuid(context) != null) {
                AppSettings.setSelectedContactUuid(context, null, null)
            }
            true
        } catch (e: EncryptedStoreException) {
            activeProfileUuid = prevUuid
            activeProfileName = prevName
            profileKeysetBytes = prevKeyset
            profilePublicKeyBytes = prevPubKey
            profileKeyEpoch = prevEpoch
            false
        }
    }

    fun createProfile(context: Context, uuid: String = UUID.randomUUID().toString(), displayName: String? = null): ProfileInfo? {
        if (!CryptoFeatureFlag.isEnabled) return null
        return try {
            val keys = ProfileKeyManager.generateProfileKeys(context) ?: return null
            ProfileKeyManager.saveProfileKeys(context, uuid, keys)
            ProfileKeyManager.saveProfileMetadata(context, uuid, displayName)
            val meta = ProfileKeyManager.loadProfileMetadata(context, uuid) ?: return null
            activeProfileUuid = uuid
            activeProfileName = meta.optString("displayName", uuid)
            profileKeysetBytes = keys
            profilePublicKeyBytes = ProfileKeyManager.getPublicKey(keys)
            profileKeyEpoch = meta.optInt("keyEpoch", 1)
            persistActiveProfileUuid(context, uuid)
            if (AppSettings.getSelectedContactUuid(context) != null) {
                AppSettings.setSelectedContactUuid(context, null, null)
            }
            ProfileInfo(
                uuid = uuid,
                displayName = meta.optString("displayName", uuid),
                algorithmTag = meta.optString("algorithmTag", ""),
                createdAt = meta.optString("createdAt", ""),
                status = meta.optString("status", "active"),
                keyEpoch = meta.optInt("keyEpoch", 1)
            )
        } catch (e: EncryptedStoreException) {
            null
        }
    }

    private fun loadProfileIntoMemory(context: Context, uuid: String) {
        val existing = ProfileKeyManager.loadProfileKeysChecked(context, uuid)
        if (existing != null) {
            val meta = ProfileKeyManager.loadProfileMetadata(context, uuid)
            activeProfileUuid = uuid
            activeProfileName = meta?.optString("displayName", if (uuid == "default") "Personal" else uuid)
                ?: if (uuid == "default") "Personal" else uuid
            profileKeysetBytes = existing
            profilePublicKeyBytes = ProfileKeyManager.getPublicKey(existing)
            profileKeyEpoch = meta?.optInt("keyEpoch", 1) ?: 1
        } else {
            val generated = ProfileKeyManager.generateProfileKeys(context) ?: return
            ProfileKeyManager.saveProfileKeys(context, uuid, generated)
            ProfileKeyManager.saveProfileMetadata(context, uuid)
            activeProfileUuid = uuid
            activeProfileName = if (uuid == "default") "Personal" else "Profile ${uuid.take(8)}"
            profileKeysetBytes = generated
            profilePublicKeyBytes = ProfileKeyManager.getPublicKey(generated)
            profileKeyEpoch = 1
        }
        try {
            persistActiveProfileUuid(context, activeProfileUuid)
        } catch (e: EncryptedStoreException) {
            initializationState = InitializationState.Error(e.message ?: "Initialization failed")
        }
    }

    private fun activeProfileFile(context: Context): File =
        File(context.filesDir, "cyphr/active-profile.json")

    private fun persistActiveProfileUuid(context: Context, uuid: String) {
        val json = JSONObject().apply { put("activeProfileUuid", uuid) }
        EncryptedStore.writeText(context, activeProfileFile(context), json.toString())
    }

    private fun loadActiveProfileUuid(context: Context): String? {
        val text = EncryptedStore.readText(context, activeProfileFile(context))
        if (text == null) return null
        return try {
            val json = JSONObject(text)
            json.optString("activeProfileUuid", CryptoState.DEFAULT_PROFILE_UUID)
        } catch (_: Exception) {
            null
        }
    }

    private fun profileExists(context: Context, uuid: String): Boolean =
        ProfileKeyManager.profileKeyExists(context, uuid)

    fun getMyFingerprint(): String? =
        profilePublicKeyBytes?.let { ExchangeBlob.fingerprint(it) }

    fun getMyShortFingerprint(): String? =
        profilePublicKeyBytes?.let { ExchangeBlob.shortFingerprint(it) }

    fun rotateKeys(context: Context): Boolean {
        if (!CryptoFeatureFlag.isEnabled) return false
        return try {
            val newKeyset = ProfileKeyManager.rotateProfileKeys(context, activeProfileUuid) ?: return false
            profileKeysetBytes = newKeyset
            profilePublicKeyBytes = ProfileKeyManager.getPublicKey(newKeyset)
            profileKeyEpoch = ProfileKeyManager.loadProfileMetadata(context, activeProfileUuid)?.optInt("keyEpoch", profileKeyEpoch + 1)
                ?: (profileKeyEpoch + 1)
            true
        } catch (e: EncryptedStoreException) {
            false
        }
    }

    fun renameProfile(context: Context, uuid: String, newName: String): Boolean {
        if (!CryptoFeatureFlag.isEnabled) return false
        return try {
            ProfileKeyManager.updateProfileMetadata(context, uuid, newName)
            if (uuid == activeProfileUuid) {
                activeProfileName = newName
            }
            true
        } catch (e: EncryptedStoreException) {
            false
        }
    }

    fun deleteProfile(context: Context, uuid: String): Boolean {
        if (!CryptoFeatureFlag.isEnabled) return false
        if (ProfileKeyManager.listProfiles(context).size <= 1) return false
        ProfileKeyManager.deleteProfile(context, uuid)
        if (uuid == activeProfileUuid) {
            val remaining = ProfileKeyManager.listProfiles(context)
            if (remaining.isNotEmpty()) {
                switchProfile(context, remaining.first().uuid)
            } else {
                activeProfileUuid = CryptoState.DEFAULT_PROFILE_UUID
                profileKeysetBytes = null
                profilePublicKeyBytes = null
                profileKeyEpoch = 1
                try {
                    persistActiveProfileUuid(context, CryptoState.DEFAULT_PROFILE_UUID)
                } catch (e: EncryptedStoreException) {
                    initializationState = InitializationState.Error(e.message ?: "Initialization failed")
                }
            }
        }
        return true
    }

    fun getMyExchangeBlob(): String? {
        val pubKey = profilePublicKeyBytes ?: return null
        return ExchangeBlob.build(pubKey, profileKeyEpoch)
    }
}
