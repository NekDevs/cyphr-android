package org.cyphr.app.crypto

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PayloadDecryptorTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        CryptoFeatureFlag.enable()
        context = ApplicationProvider.getApplicationContext()
        context.filesDir.deleteRecursively()
    }

    @After
    fun tearDown() {
        CryptoFeatureFlag.disable()
        context.filesDir.deleteRecursively()
    }

    @Test
    fun returnsNoProfileKeysWhenNoProfilesExist() {
        val outcome = PayloadDecryptor.decryptAcrossProfiles(context, "CY:invalid:PHR")
        assertEquals(PayloadDecryptOutcome.NoProfileKeys, outcome)
    }

    @Test
    fun decryptsActiveProfileAndRejectsReplay() {
        val aliceKeyset = ProfileKeyManager.generateProfileKeys(context)!!
        ProfileKeyManager.saveProfileKeys(context, "alice", aliceKeyset)
        ProfileKeyManager.saveProfileMetadata(context, "alice", "Alice")
        val alicePub = ProfileKeyManager.getPublicKey(aliceKeyset)!!

        val bobKeyset = ProfileKeyManager.generateProfileKeys(context)!!
        val bobPub = ProfileKeyManager.getPublicKey(bobKeyset)!!
        ContactKeyStore.saveContactWithFullMetadata(
            context = context,
            profileUuid = "alice",
            contactUuid = "bob-contact",
            displayName = "Bob",
            publicKeyBytes = bobPub,
            algorithmTag = ExchangeBlob.ALGORITHM_TAG,
            keyEpoch = 1,
            fingerprint = ExchangeBlob.fingerprint(bobPub),
            verificationStatus = "verified"
        )

        val payload = PayloadEncoder.encodePayload(
            plaintextMessage = "hello alice".toByteArray(),
            senderKeyEpoch = 1,
            recipientPublicKeyBytes = alicePub,
            senderPublicKeyBytes = bobPub,
            replayCounter = 1
        )!!

        val first = PayloadDecryptor.decryptAcrossProfiles(context, payload, activeProfileUuid = "alice")
        assertTrue(first is PayloadDecryptOutcome.Success)
        val success = first as PayloadDecryptOutcome.Success
        assertEquals("hello alice", success.decoded.messageText.decodeToString())
        assertEquals("alice", success.profileUuid)
        assertTrue(success.usedActiveProfile)
        assertEquals("Bob", success.senderCheck.senderName)
        assertEquals("bob-contact", success.senderCheck.senderContactUuid)

        val replay = PayloadDecryptor.decryptAcrossProfiles(context, payload, activeProfileUuid = "alice")
        assertEquals(PayloadDecryptOutcome.ReplayRejected, replay)
    }

    @Test
    fun fallsBackToPreviousKeysetAfterRotation() {
        val oldKeyset = ProfileKeyManager.generateProfileKeys(context)!!
        ProfileKeyManager.saveProfileKeys(context, "alice", oldKeyset)
        ProfileKeyManager.saveProfileMetadata(context, "alice", "Alice")
        val oldPub = ProfileKeyManager.getPublicKey(oldKeyset)!!

        val payload = PayloadEncoder.encodePayload(
            plaintextMessage = "before rotation".toByteArray(),
            senderKeyEpoch = 1,
            recipientPublicKeyBytes = oldPub,
            senderPublicKeyBytes = null,
            replayCounter = 0
        )!!

        assertNotNull(ProfileKeyManager.rotateProfileKeys(context, "alice"))

        val outcome = PayloadDecryptor.decryptAcrossProfiles(context, payload, activeProfileUuid = "alice")
        assertTrue(outcome is PayloadDecryptOutcome.Success)
        assertEquals(
            "before rotation",
            (outcome as PayloadDecryptOutcome.Success).decoded.messageText.decodeToString()
        )
    }

    @Test
    fun fallsBackToSecondaryProfileWhenActiveDoesNotMatch() {
        val primaryKeyset = ProfileKeyManager.generateProfileKeys(context)!!
        ProfileKeyManager.saveProfileKeys(context, "primary", primaryKeyset)
        ProfileKeyManager.saveProfileMetadata(context, "primary", "Primary")

        val secondaryKeyset = ProfileKeyManager.generateProfileKeys(context)!!
        ProfileKeyManager.saveProfileKeys(context, "secondary", secondaryKeyset)
        ProfileKeyManager.saveProfileMetadata(context, "secondary", "Work")
        val secondaryPub = ProfileKeyManager.getPublicKey(secondaryKeyset)!!

        val payload = PayloadEncoder.encodePayload(
            plaintextMessage = "for work".toByteArray(),
            senderKeyEpoch = 1,
            recipientPublicKeyBytes = secondaryPub,
            senderPublicKeyBytes = null,
            replayCounter = 0
        )!!

        val outcome = PayloadDecryptor.decryptAcrossProfiles(context, payload, activeProfileUuid = "primary")
        assertTrue(outcome is PayloadDecryptOutcome.Success)
        val success = outcome as PayloadDecryptOutcome.Success
        assertEquals("secondary", success.profileUuid)
        assertEquals("Work", success.profileDisplayName)
        assertFalse(success.usedActiveProfile)
    }

    @Test
    fun renameContactUpdatesDisplayNameAndPreservesKey() {
        val bobKeyset = ProfileKeyManager.generateProfileKeys(context)!!
        val bobPub = ProfileKeyManager.getPublicKey(bobKeyset)!!
        ContactKeyStore.saveContactWithFullMetadata(
            context = context,
            profileUuid = "alice",
            contactUuid = "bob-contact",
            displayName = "Bob",
            publicKeyBytes = bobPub,
            algorithmTag = ExchangeBlob.ALGORITHM_TAG,
            keyEpoch = 1,
            fingerprint = ExchangeBlob.fingerprint(bobPub),
            verificationStatus = "verified"
        )

        assertTrue(ContactKeyStore.renameContact(context, "alice", "bob-contact", "  Bobby  "))
        assertFalse(ContactKeyStore.renameContact(context, "alice", "bob-contact", "   "))
        val updated = ContactKeyStore.getContact(context, "alice", "bob-contact")!!
        assertEquals("Bobby", updated.displayName)
        assertEquals("verified", updated.status)
    }
}
