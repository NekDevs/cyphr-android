package org.cyphr.app.crypto

import android.content.Context
import android.util.Log
import org.cyphr.app.crypto.EncryptedStoreException
import org.json.JSONObject
import java.io.File

data class SendReceiveCounters(
    val sendCounter: Int,
    val receiveCounter: Int
)

object ReplayProtectionStore {

    private sealed interface CountersState {
        data class Loaded(val counters: SendReceiveCounters) : CountersState
        data object Absent : CountersState
        data object Corrupt : CountersState
    }

    @Synchronized
    fun loadCounters(context: Context, profileUuid: String, contactUuid: String): SendReceiveCounters {
        return when (val state = loadState(context, profileUuid, contactUuid)) {
            is CountersState.Loaded -> state.counters
            CountersState.Absent -> SendReceiveCounters(0, -1)
            CountersState.Corrupt -> SendReceiveCounters(0, Int.MAX_VALUE)
        }
    }

    @Synchronized
    fun saveCounters(context: Context, profileUuid: String, contactUuid: String, counters: SendReceiveCounters) {
        try {
            saveCountersChecked(context, profileUuid, contactUuid, counters)
        } catch (e: EncryptedStoreException) {
            Log.w("CyphrReplay", "saveCounters failed: ${e.message}")
        }
    }

    @Synchronized
    fun acceptReceivedCounter(context: Context, profileUuid: String, contactUuid: String, counter: Int): Boolean {
        if (!CryptoFeatureFlag.isEnabled) return false
        if (counter < 0) return false
        val current = loadCounters(context, profileUuid, contactUuid)
        if (counter <= current.receiveCounter) return false
        return try {
            saveCountersChecked(context, profileUuid, contactUuid, current.copy(receiveCounter = counter))
            true
        } catch (_: EncryptedStoreException) {
            false
        }
    }

    /**
     * Allocates the next send counter. The persisted [SendReceiveCounters.sendCounter] is
     * always the *next* value to use; this function returns the value that was current
     * before persisting (i.e. the counter the caller should embed in the outgoing message).
     * The first call therefore returns 0 while storing 1.
     */
    @Synchronized
    fun allocateSendCounter(context: Context, profileUuid: String, contactUuid: String): Int {
        val current = when (val state = loadState(context, profileUuid, contactUuid)) {
            is CountersState.Loaded -> state.counters
            CountersState.Absent -> SendReceiveCounters(0, -1)
            CountersState.Corrupt -> throw IllegalStateException(
                "Counters unreadable for contact $contactUuid. Rejecting send until state is recovered."
            )
        }
        if (current.sendCounter >= Int.MAX_VALUE - 1) {
            throw IllegalStateException(
                "Send counter overflow for contact $contactUuid. Key rotation required."
            )
        }
        val next = current.sendCounter + 1
        saveCountersChecked(context, profileUuid, contactUuid, current.copy(sendCounter = next))
        return current.sendCounter
    }

    @Throws(EncryptedStoreException::class)
    private fun saveCountersChecked(context: Context, profileUuid: String, contactUuid: String, counters: SendReceiveCounters) {
        if (!CryptoFeatureFlag.isEnabled) return
        val file = countersFile(context, profileUuid, contactUuid)
        val json = JSONObject().apply {
            put("sendCounter", counters.sendCounter)
            put("receiveCounter", counters.receiveCounter)
        }
        EncryptedStore.writeText(context, file, json.toString())
    }

    private fun loadState(context: Context, profileUuid: String, contactUuid: String): CountersState {
        if (!CryptoFeatureFlag.isEnabled) return CountersState.Loaded(SendReceiveCounters(0, -1))
        val file = countersFile(context, profileUuid, contactUuid)
        if (!EncryptedStore.hasFileOrBackup(file)) return CountersState.Absent
        val text = EncryptedStore.readText(context, file)
            ?: return CountersState.Corrupt
        return try {
            val json = JSONObject(text)
            CountersState.Loaded(
                SendReceiveCounters(
                    sendCounter = json.optInt("sendCounter", 0),
                    receiveCounter = json.optInt("receiveCounter", -1)
                )
            )
        } catch (_: Exception) {
            Log.w("CyphrReplay", "loadCounters JSON parse failed")
            CountersState.Corrupt
        }
    }

    private fun baseDir(context: Context, profileUuid: String, contactUuid: String): File =
        File(context.filesDir, "cyphr/profiles/$profileUuid/contacts/$contactUuid")

    private fun countersFile(context: Context, profileUuid: String, contactUuid: String): File =
        File(baseDir(context, profileUuid, contactUuid), "counters.json")
}
