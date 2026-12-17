package org.cyphr.app.crypto

import android.content.Context
import android.util.Log

sealed interface PayloadDecryptOutcome {
    data class Success(
        val decoded: DecodedPayload,
        val profileUuid: String,
        val profileDisplayName: String?,
        val usedActiveProfile: Boolean,
        val senderCheck: SenderCheckResult
    ) : PayloadDecryptOutcome

    data object ReplayRejected : PayloadDecryptOutcome
    data object NoProfileKeys : PayloadDecryptOutcome
    data object Failed : PayloadDecryptOutcome
}

object PayloadDecryptor {

    private const val TAG = "CyphrDecryptor"

    fun decryptAcrossProfiles(
        context: Context,
        encodedPayload: String,
        activeProfileUuid: String? = ProfileKeyManager.loadActiveProfileUuid(context),
        activeKeysetBytes: ByteArray? = null
    ): PayloadDecryptOutcome {
        if (!CryptoFeatureFlag.isEnabled) return PayloadDecryptOutcome.Failed

        val allUuids = ProfileKeyManager.listAllProfileUuids(context)
        val orderedUuids = buildList {
            if (activeProfileUuid != null) add(activeProfileUuid)
            allUuids.filterTo(this) { it != activeProfileUuid }
        }

        var anyKeysFound = false

        for (uuid in orderedUuids) {
            val isActive = (uuid == activeProfileUuid)
            val keysets = mutableListOf<ByteArray>()
            try {
                val currentKeys = if (isActive && activeKeysetBytes != null) {
                    activeKeysetBytes
                } else {
                    ProfileKeyManager.loadProfileKeys(context, uuid)
                }
                if (currentKeys != null) keysets.add(currentKeys)

                val prevKeys = ProfileKeyManager.loadPreviousProfileKeys(context, uuid)
                if (prevKeys != null) keysets.add(prevKeys)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to load keys for profile $uuid: ${e::class.simpleName}")
                continue
            }

            for (keysetBytes in keysets) {
                anyKeysFound = true
                val decoded = try {
                    PayloadDecoder.decodePayload(
                        encodedPayload = encodedPayload,
                        recipientKeysetBytes = keysetBytes
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "Decode failed for profile $uuid: ${e::class.simpleName}")
                    null
                } ?: continue

                val senderCheck = ContactKeyStore.resolveAndCheckReplay(context, uuid, decoded)
                if (senderCheck.replayRejected) {
                    return PayloadDecryptOutcome.ReplayRejected
                }

                val profileDisplayName = ProfileKeyManager.loadProfileMetadata(context, uuid)
                    ?.optString("displayName", uuid)
                    ?: uuid

                return PayloadDecryptOutcome.Success(
                    decoded = decoded,
                    profileUuid = uuid,
                    profileDisplayName = profileDisplayName,
                    usedActiveProfile = isActive,
                    senderCheck = senderCheck
                )
            }
        }

        return if (!anyKeysFound) PayloadDecryptOutcome.NoProfileKeys else PayloadDecryptOutcome.Failed
    }
}
