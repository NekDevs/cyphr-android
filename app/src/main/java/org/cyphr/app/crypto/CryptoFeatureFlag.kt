package org.cyphr.app.crypto

import com.google.crypto.tink.hybrid.HybridConfig

object CryptoFeatureFlag {
    @Volatile
    var isEnabled: Boolean = true
        private set

    init {
        HybridConfig.register()
    }

    fun enable() { isEnabled = true }
    fun disable() { isEnabled = false }
}
