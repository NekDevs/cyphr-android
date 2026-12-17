package org.cyphr.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

class UnlockViewModel : ViewModel() {
    var isUnlocked by mutableStateOf(false)
    var biometricEnabled by mutableStateOf(false)
    var lastClipboardPayload: String? = null
}
