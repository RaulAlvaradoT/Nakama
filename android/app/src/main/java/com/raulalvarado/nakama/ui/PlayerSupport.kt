package com.raulalvarado.nakama.ui

internal object PlayerSessionState {
    var active: Int = 0
    var previousOrientation: Int? = null
}

internal fun formatSeekDelta(deltaMs: Long): String {
    val sign = if (deltaMs >= 0) "+" else "-"
    val totalSeconds = kotlin.math.abs(deltaMs) / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return when {
        minutes == 0L -> "$sign${seconds} seg"
        seconds == 0L -> "$sign${minutes} min"
        else -> "$sign${minutes} min ${seconds} seg"
    }
}
