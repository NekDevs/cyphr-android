package org.cyphr.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.cyphr.app.crypto.CryptoFeatureFlag
import org.cyphr.app.crypto.ExchangeBlob
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CryptoViewModelTest {

    private lateinit var context: Context
    private lateinit var viewModel: CryptoViewModel

    @Before
    fun setUp() {
        CryptoFeatureFlag.enable()
        context = ApplicationProvider.getApplicationContext()
        viewModel = CryptoViewModel()
    }

    @After
    fun tearDown() {
        CryptoFeatureFlag.disable()
    }

    @Test
    fun initializeLoadsDefaultProfile() {
        viewModel.initialize(context)
        assertEquals(CryptoState.DEFAULT_PROFILE_UUID, viewModel.activeProfileUuid)
        assertNotNull(viewModel.profileKeysetBytes)
        assertNotNull(viewModel.profilePublicKeyBytes)
        assertNull(viewModel.initializationError)
    }

    @Test
    fun initializeDoesNotChangeStateIfAlreadyInitialized() {
        viewModel.initialize(context)
        val firstKeyset = viewModel.profileKeysetBytes
        viewModel.initialize(context)
        assertArrayEquals(firstKeyset, viewModel.profileKeysetBytes)
    }

    @Test
    fun listProfilesReturnsDefaultAfterInitialize() {
        viewModel.initialize(context)
        val profiles = viewModel.listProfiles()
        assertTrue(profiles.isNotEmpty())
        assertTrue(profiles.any { it.uuid == CryptoState.DEFAULT_PROFILE_UUID })
    }

    @Test
    fun createProfileReturnsNewProfileInfo() {
        viewModel.initialize(context)
        val created = viewModel.createProfile(context, "test-create-uuid", "Test Profile")
        assertNotNull(created)
        assertEquals("test-create-uuid", created!!.uuid)
        assertEquals("Test Profile", created.displayName)
        assertEquals("test-create-uuid", viewModel.activeProfileUuid)
    }

    @Test
    fun switchProfileChangesActiveProfile() {
        viewModel.initialize(context)
        viewModel.createProfile(context, "switch-target", "Target")
        val switched = viewModel.switchProfile(context, CryptoState.DEFAULT_PROFILE_UUID)
        assertTrue(switched)
        assertEquals(CryptoState.DEFAULT_PROFILE_UUID, viewModel.activeProfileUuid)
    }

    @Test
    fun switchProfileReturnsFalseForNonexistentProfile() {
        viewModel.initialize(context)
        assertFalse(viewModel.switchProfile(context, "nonexistent-uuid"))
    }

    @Test
    fun getMyFingerprintReturnsNonNullAfterInitialize() {
        viewModel.initialize(context)
        assertNotNull(viewModel.getMyFingerprint())
    }

    @Test
    fun getMyShortFingerprintReturnsNonNullAfterInitialize() {
        viewModel.initialize(context)
        assertNotNull(viewModel.getMyShortFingerprint())
    }

    @Test
    fun getMyExchangeBlobReturnsNonNullAfterInitialize() {
        viewModel.initialize(context)
        val blob = viewModel.getMyExchangeBlob()
        assertNotNull(blob)
        assertTrue(blob!!.isNotEmpty())
    }

    @Test
    fun rotateKeysProducesNewKeyset() {
        viewModel.initialize(context)
        val original = viewModel.profileKeysetBytes
        val rotated = viewModel.rotateKeys(context)
        assertTrue(rotated)
        assertNotNull(viewModel.profileKeysetBytes)
        assertNotSame(original, viewModel.profileKeysetBytes)
    }

    @Test
    fun renameProfileUpdatesDisplayName() {
        viewModel.initialize(context)
        val renamed = viewModel.renameProfile(context, CryptoState.DEFAULT_PROFILE_UUID, "New Name")
        assertTrue(renamed)
        val profiles = viewModel.listProfiles()
        val updated = profiles.find { it.uuid == CryptoState.DEFAULT_PROFILE_UUID }
        assertNotNull(updated)
        assertEquals("New Name", updated!!.displayName)
    }

    @Test
    fun rotateKeysUpdatesCachedEpochInExchangeBlob() {
        viewModel.initialize(context)
        val beforeBlob = ExchangeBlob.parse(viewModel.getMyExchangeBlob()!!)!!
        assertTrue(viewModel.rotateKeys(context))
        val afterBlob = ExchangeBlob.parse(viewModel.getMyExchangeBlob()!!)!!
        assertEquals(beforeBlob.keyEpoch + 1, afterBlob.keyEpoch)
    }

    @Test
    fun switchProfileClearsSelectedContact() {
        viewModel.initialize(context)
        viewModel.createProfile(context, "profile-2", "Second")
        AppSettings.setSelectedContactUuid(context, "contact-1", "Alice")
        assertTrue(viewModel.switchProfile(context, CryptoState.DEFAULT_PROFILE_UUID))
        assertNull(AppSettings.getSelectedContactUuid(context))
    }

    @Test
    fun initializeFailsClosedWhenExistingKeysetIsUnreadable() {
        val keyFile = java.io.File(context.filesDir, "cyphr/profiles/${CryptoState.DEFAULT_PROFILE_UUID}/keyset.bin")
        keyFile.parentFile?.mkdirs()
        val corruptBytes = ByteArray(64) { 0x5A.toByte() }
        keyFile.writeBytes(corruptBytes)

        viewModel.initialize(context)
        assertTrue(viewModel.initializationState is InitializationState.Error)
        assertNull(viewModel.profileKeysetBytes)
        assertArrayEquals(corruptBytes, keyFile.readBytes())
    }
}
