package org.cyphr.app.crypto

import android.content.Context
import android.util.Log
import androidx.security.crypto.EncryptedFile
import androidx.security.crypto.MasterKey
import java.io.File

class EncryptedStoreException(message: String, cause: Throwable?) : Exception(message, cause)

object EncryptedStore {

    @Volatile
    private var cachedMasterKey: MasterKey? = null

    private fun masterKey(context: Context): MasterKey =
        cachedMasterKey ?: synchronized(this) {
            cachedMasterKey ?: MasterKey.Builder(context.applicationContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
                .also { cachedMasterKey = it }
        }

    fun hasFileOrBackup(file: File): Boolean =
        file.exists() || File(file.parentFile, file.name + ".bak").exists()

    @Synchronized
    @Throws(EncryptedStoreException::class)
    fun writeBytes(context: Context, file: File, data: ByteArray) {
        file.parentFile?.mkdirs()
        val bak = File(file.parentFile, file.name + ".bak")
        try {
            if (file.exists() && !file.renameTo(bak)) {
                throw EncryptedStoreException("Failed to back up ${file.name} before write", null)
            }
            val encryptedFile = EncryptedFile.Builder(
                context, file, masterKey(context),
                EncryptedFile.FileEncryptionScheme.AES256_GCM_HKDF_4KB
            ).build()
            encryptedFile.openFileOutput().use { it.write(data) }
            bak.delete()
        } catch (e: Exception) {
            if (!file.exists() && bak.exists()) bak.renameTo(file)
            else bak.delete()
            throw if (e is EncryptedStoreException) e else EncryptedStoreException(
                "Failed to write encrypted file ${file.name}: ${e.message}", e
            )
        }
    }

    @Synchronized
    fun readBytes(context: Context, file: File): ByteArray? {
        return try {
            if (!file.exists()) {
                val bak = File(file.parentFile, file.name + ".bak")
                if (bak.exists() && !bak.renameTo(file)) return null
                if (!file.exists()) return null
            }
            val encryptedFile = EncryptedFile.Builder(
                context, file, masterKey(context),
                EncryptedFile.FileEncryptionScheme.AES256_GCM_HKDF_4KB
            ).build()
            encryptedFile.openFileInput().use { it.readBytes() }
        } catch (e: Exception) {
            Log.w("CyphrStore", "readBytes failed for ${file.name}: ${e.message}")
            null
        }
    }

    @Throws(EncryptedStoreException::class)
    fun writeText(context: Context, file: File, text: String) {
        writeBytes(context, file, text.toByteArray())
    }

    fun readText(context: Context, file: File): String? {
        return readBytes(context, file)?.decodeToString()
    }
}
