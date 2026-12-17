package org.cyphr.app.ui

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

fun formatFingerprintGrid(fingerprint: String): String =
    fingerprint.chunked(4)
        .chunked(4)
        .joinToString("\n") { group -> group.joinToString(" ") }

private val localDateTimeFormatter: DateTimeFormatter by lazy {
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
}

fun formatLocalTimestamp(iso8601: String): String {
    if (iso8601.isBlank()) return ""
    return try {
        val instant = Instant.parse(iso8601)
        localDateTimeFormatter
            .withZone(ZoneId.systemDefault())
            .format(instant)
    } catch (_: Exception) {
        iso8601
    }
}
