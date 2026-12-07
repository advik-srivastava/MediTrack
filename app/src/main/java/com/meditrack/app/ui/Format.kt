package com.meditrack.app.ui

import android.content.Context
import android.text.format.DateFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

fun is24Hour(context: Context): Boolean = DateFormat.is24HourFormat(context)

fun formatTime(context: Context, minuteOfDay: Int): String = formatTime(minuteOfDay, is24Hour(context))

fun formatTime(minuteOfDay: Int, use24h: Boolean): String {
    val t = LocalTime.of((minuteOfDay / 60) % 24, minuteOfDay % 60)
    val pattern = if (use24h) "HH:mm" else "h:mm a"
    return t.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
}

fun formatDuration(minutes: Int): String = when {
    minutes < 1 -> "now"
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> "${minutes / 60} h"
    else -> "${minutes / 60} h ${minutes % 60} min"
}

fun relativeDayLabel(date: LocalDate, today: LocalDate = LocalDate.now()): String =
    when (ChronoUnit.DAYS.between(date, today)) {
        0L -> "Today"
        1L -> "Yesterday"
        in 2..6 -> date.format(DateTimeFormatter.ofPattern("EEEE", Locale.getDefault()))
        else -> date.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault()))
    }

fun longDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))

fun shortDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))
