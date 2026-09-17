package org.cyphr.app.crypto

import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

object CyphrConstants {
    val ISO_8601: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssX", Locale.US).withZone(ZoneOffset.UTC)
    val HPKE_CONTEXT_INFO: ByteArray = "cyphr-c3-v1".toByteArray()
}
