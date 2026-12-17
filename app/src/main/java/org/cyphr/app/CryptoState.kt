package org.cyphr.app

import android.content.Context
import org.cyphr.app.crypto.ProfileKeyManager.ProfileInfo
import java.util.UUID

object CryptoState {
    const val DEFAULT_PROFILE_UUID = "default"

    @Volatile
    var viewModel: CryptoViewModel? = null

    val activeProfileUuid: String
        get() = viewModel?.activeProfileUuid ?: DEFAULT_PROFILE_UUID

    val activeProfileName: String
        get() = viewModel?.activeProfileName ?: "Personal"

    val profileKeysetBytes: ByteArray?
        get() = viewModel?.profileKeysetBytes

    val profilePublicKeyBytes: ByteArray?
        get() = viewModel?.profilePublicKeyBytes

    val profileKeyEpoch: Int
        get() = viewModel?.profileKeyEpoch ?: 1

    @Volatile
    var cachedContactsCount: Int = 0
    @Volatile
    var cachedMessagesCount: Int = 0
    @Volatile
    var cachedProfilesCount: Int = 1

    fun initialize(context: Context) {
        viewModel?.initialize(context)
    }

    fun listProfiles(): List<ProfileInfo> =
        viewModel?.listProfiles() ?: emptyList()

    fun switchProfile(context: Context, uuid: String): Boolean =
        viewModel?.switchProfile(context, uuid) ?: false

    fun createProfile(context: Context, uuid: String = UUID.randomUUID().toString(), displayName: String? = null): ProfileInfo? =
        viewModel?.createProfile(context, uuid, displayName)

    fun getMyFingerprint(): String? =
        viewModel?.getMyFingerprint()

    fun getMyShortFingerprint(): String? =
        viewModel?.getMyShortFingerprint()

    fun getMyExchangeBlob(): String? =
        viewModel?.getMyExchangeBlob()

    fun rotateKeys(context: Context): Boolean =
        viewModel?.rotateKeys(context) ?: false

    fun renameProfile(context: Context, uuid: String, newName: String): Boolean =
        viewModel?.renameProfile(context, uuid, newName) ?: false

    fun deleteProfile(context: Context, uuid: String): Boolean =
        viewModel?.deleteProfile(context, uuid) ?: false
}
