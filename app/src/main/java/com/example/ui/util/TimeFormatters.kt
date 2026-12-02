package com.example.ui.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object TimeFormatters {
    private val hmFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val hmsFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
    private val dateFormatter = DateTimeFormatter.ofPattern("dd/MM")

    fun formatMessageTimestamp(epochSeconds: Long, showSeconds: Boolean): String {
        if (epochSeconds <= 0L) return ""
        val dt = Instant.ofEpochSecond(epochSeconds).atZone(ZoneId.systemDefault()).toLocalDateTime()
        return if (showSeconds) dt.format(hmsFormatter) else dt.format(hmFormatter)
    }

    fun formatContactListTime(epochSeconds: Long): String {
        if (epochSeconds <= 0L) return ""
        val zone = ZoneId.systemDefault()
        val dt = Instant.ofEpochSecond(epochSeconds).atZone(zone)
        val today = LocalDate.now(zone)
        return when (dt.toLocalDate()) {
            today -> dt.format(hmFormatter)
            today.minusDays(1) -> "Ontem"
            else -> dt.format(dateFormatter)
        }
    }

    fun formatLastSeen(epochSeconds: Long): String {
        if (epochSeconds <= 0L) return "offline"
        val zone = ZoneId.systemDefault()
        val dt = Instant.ofEpochSecond(epochSeconds).atZone(zone)
        val today = LocalDate.now(zone)
        val timePart = dt.format(hmFormatter)
        return when (dt.toLocalDate()) {
            today -> "visto hoje às $timePart"
            today.minusDays(1) -> "visto ontem às $timePart"
            else -> "visto em ${dt.format(dateFormatter)} $timePart"
        }
    }
}
