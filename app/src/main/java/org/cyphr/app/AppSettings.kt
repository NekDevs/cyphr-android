package org.cyphr.app

import android.content.Context
import android.util.Log
import org.cyphr.app.crypto.EncryptedStore
import org.cyphr.app.crypto.EncryptedStoreException
import org.json.JSONObject
import java.io.File

object AppSettings {

    private const val FILE_NAME = "settings.json"

    @Volatile
    private var cachedDir: File? = null

    @Volatile
    private var cachedSettings: JSONObject? = null

    @Synchronized
    fun preload(context: Context) {
        loadSettings(context)
    }

    @Synchronized
    fun isLoaded(context: Context): Boolean =
        cachedSettings != null && cachedDir == settingsFile(context).parentFile

    private fun settingsFile(context: Context): File =
        File(context.filesDir, FILE_NAME)

    @Synchronized
    private fun loadSettings(context: Context): JSONObject {
        val file = settingsFile(context)
        if (cachedSettings != null && cachedDir == file.parentFile) {
            return cachedSettings!!
        }
        val json = try {
            EncryptedStore.readText(context, file)?.let { JSONObject(it) }
        } catch (e: Exception) {
            Log.w("AppSettings", "settings parse failed: ${e.message}")
            null
        } ?: JSONObject()
        cachedDir = file.parentFile
        cachedSettings = json
        return json
    }

    @Synchronized
    private fun updateSettings(context: Context, mutate: (JSONObject) -> Unit) {
        val json = loadSettings(context)
        mutate(json)
        try {
            EncryptedStore.writeText(context, settingsFile(context), json.toString())
        } catch (e: EncryptedStoreException) {
            Log.w("AppSettings", "settings write failed: ${e.message}")
        }
    }

    fun isBiometricUnlockEnabled(context: Context): Boolean =
        loadSettings(context).optBoolean("biometricUnlock", false)

    fun setBiometricUnlockEnabled(context: Context, enabled: Boolean) {
        updateSettings(context) { it.put("biometricUnlock", enabled) }
    }

    fun isOnboardingCompleted(context: Context): Boolean =
        loadSettings(context).optBoolean("onboardingCompleted", false)

    fun setOnboardingCompleted(context: Context, completed: Boolean) {
        updateSettings(context) { it.put("onboardingCompleted", completed) }
    }

    @Synchronized
    fun getSelectedContactUuid(context: Context): String? =
        loadSettings(context).optString("selectedContactUuid", "").ifBlank { null }

    fun setSelectedContactUuid(context: Context, uuid: String?, name: String?) {
        updateSettings(context) { json ->
            if (uuid != null) json.put("selectedContactUuid", uuid)
            else json.remove("selectedContactUuid")
            if (name != null) json.put("selectedContactName", name)
            else json.remove("selectedContactName")
        }
    }

    @Synchronized
    fun getSelectedContactName(context: Context): String? =
        loadSettings(context).optString("selectedContactName", "").ifBlank { null }

    fun isEncryptionTileActive(context: Context): Boolean =
        loadSettings(context).optBoolean("encryptionTileActive", false)

    fun setEncryptionTileActive(context: Context, active: Boolean) {
        updateSettings(context) { it.put("encryptionTileActive", active) }
    }

    fun isEncryptModeEnabled(context: Context): Boolean =
        loadSettings(context).optBoolean("encryptModeEnabled", true)

    fun setEncryptModeEnabled(context: Context, enabled: Boolean) {
        updateSettings(context) { it.put("encryptModeEnabled", enabled) }
    }

    @Synchronized
    fun getKeyboardLanguageCode(context: Context): String? =
        loadSettings(context).optString("keyboardLanguageCode", "").ifBlank { null }

    fun setKeyboardLanguageCode(context: Context, code: String?) {
        updateSettings(context) { json ->
            if (code != null) json.put("keyboardLanguageCode", code)
            else json.remove("keyboardLanguageCode")
        }
    }
}
