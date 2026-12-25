package com.personal.bytepeek.util

import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (ln(bytes.toDouble()) / ln(1024.0)).toInt().coerceIn(0, units.lastIndex)
    val value = bytes / 1024.0.pow(digitGroups.toDouble())
    return when {
        digitGroups == 0 -> "$bytes B"
        value >= 100.0 -> String.format(Locale.US, "%.0f %s", value, units[digitGroups])
        value >= 10.0 -> String.format(Locale.US, "%.1f %s", value, units[digitGroups])
        else -> String.format(Locale.US, "%.2f %s", value, units[digitGroups])
    }
}

fun formatPercent(part: Long, total: Long): String {
    if (total <= 0L) return "0%"
    val pct = (part.toDouble() / total.toDouble()) * 100.0
    return when {
        pct < 0.1 -> "<0.1%"
        pct < 10.0 -> String.format(Locale.US, "%.1f%%", pct)
        else -> String.format(Locale.US, "%.0f%%", pct)
    }
}
