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
class CounterPersistenceTest {

    private lateinit var context: Context
    private val profileUuid = "test-profile-uuid"
    private val contactUuid = "test-contact-uuid"

    @Before
    fun setUp() {
        CryptoFeatureFlag.enable()
        context = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        CryptoFeatureFlag.disable()
        context.filesDir.deleteRecursively()
    }

    @Test
    fun countersAbsentByDefault() {
        val counters = ReplayProtectionStore.loadCounters(context, profileUuid, contactUuid)
        assertEquals(0, counters.sendCounter)
        assertEquals(-1, counters.receiveCounter)
    }

    @Test
    fun saveAndLoadCountersRoundTrip() {
        ReplayProtectionStore.saveCounters(context, profileUuid, contactUuid, SendReceiveCounters(5, 3))
        val counters = ReplayProtectionStore.loadCounters(context, profileUuid, contactUuid)
        assertEquals(5, counters.sendCounter)
        assertEquals(3, counters.receiveCounter)
    }

    @Test
    fun saveIncrementsSendCounter() {
        for (i in 1..5) {
            val current = ReplayProtectionStore.loadCounters(context, profileUuid, contactUuid)
            ReplayProtectionStore.saveCounters(context, profileUuid, contactUuid, current.copy(sendCounter = current.sendCounter + 1))
        }
        val counters = ReplayProtectionStore.loadCounters(context, profileUuid, contactUuid)
        assertEquals(5, counters.sendCounter)
    }

    @Test
    fun receiveCounterRejectsReplay() {
        fun receive(counter: Int): Boolean {
            val current = ReplayProtectionStore.loadCounters(context, profileUuid, contactUuid)
            if (counter <= current.receiveCounter) return false
            ReplayProtectionStore.saveCounters(context, profileUuid, contactUuid, current.copy(receiveCounter = counter))
            return true
        }

        assertTrue(receive(1))
        assertFalse(receive(1))
        assertTrue(receive(5))
        assertFalse(receive(3))
        assertFalse(receive(5))
        assertTrue(receive(6))
    }

    @Test
    fun acceptReceivedCounterRejectsReplayAndUpdatesStoredValue() {
        assertTrue(ReplayProtectionStore.acceptReceivedCounter(context, profileUuid, contactUuid, 1))
        assertFalse(ReplayProtectionStore.acceptReceivedCounter(context, profileUuid, contactUuid, 1))
        assertTrue(ReplayProtectionStore.acceptReceivedCounter(context, profileUuid, contactUuid, 5))
        assertFalse(ReplayProtectionStore.acceptReceivedCounter(context, profileUuid, contactUuid, 3))
        val counters = ReplayProtectionStore.loadCounters(context, profileUuid, contactUuid)
        assertEquals(5, counters.receiveCounter)
    }

    @Test
    fun acceptReceivedCounterRejectsNegativeCounter() {
        assertFalse(ReplayProtectionStore.acceptReceivedCounter(context, profileUuid, contactUuid, -1))
    }

    @Test
    fun countersAreIndependentPerContact() {
        val otherContactUuid = "other-contact-uuid"
        ReplayProtectionStore.saveCounters(context, profileUuid, contactUuid, SendReceiveCounters(7, 2))
        ReplayProtectionStore.saveCounters(context, profileUuid, otherContactUuid, SendReceiveCounters(3, 9))

        val first = ReplayProtectionStore.loadCounters(context, profileUuid, contactUuid)
        assertEquals(7, first.sendCounter)
        assertEquals(2, first.receiveCounter)

        val second = ReplayProtectionStore.loadCounters(context, profileUuid, otherContactUuid)
        assertEquals(3, second.sendCounter)
        assertEquals(9, second.receiveCounter)
    }

    @Test
    fun loadCountersRecoversFromBackupFileAfterMidWriteCrash() {
        ReplayProtectionStore.saveCounters(context, profileUuid, contactUuid, SendReceiveCounters(12, 8))
        val countersFile = java.io.File(
            context.filesDir,
            "cyphr/profiles/$profileUuid/contacts/$contactUuid/counters.json"
        )
        val backupFile = java.io.File(countersFile.parentFile, "counters.json.bak")
        assertTrue(countersFile.renameTo(backupFile))
        assertFalse(countersFile.exists())

        val loaded = ReplayProtectionStore.loadCounters(context, profileUuid, contactUuid)
        assertEquals(12, loaded.sendCounter)
        assertEquals(8, loaded.receiveCounter)
        assertFalse(ReplayProtectionStore.acceptReceivedCounter(context, profileUuid, contactUuid, 8))
    }
}
