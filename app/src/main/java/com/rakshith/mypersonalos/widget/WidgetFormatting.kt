package com.rakshith.mypersonalos.widget

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Pure formatting helpers shared by the home-screen widgets. */
object WidgetFormatting {
    fun dayHeading(date: LocalDate = LocalDate.now()): String {
        val formatted = date.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault()))
            .uppercase(Locale.getDefault())
        return "TODAY · $formatted"
    }

    fun tasksSummary(totalToday: Int, doneToday: Int, overdue: Int): String {
        val base = when {
            totalToday == 0 && overdue == 0 -> "Nothing scheduled today"
            totalToday == 0 -> "$overdue overdue task${if (overdue == 1) "" else "s"}"
            totalToday == doneToday -> "All $totalToday done today"
            else -> "$doneToday of $totalToday done today"
        }
        return if (totalToday > 0 && overdue > 0) "$base · $overdue overdue" else base
    }

    /** Display names for the seven Forge workout phases, Monday..Sunday. */
    fun workoutTitle(dayIndex: Int): String = when (dayIndex) {
        1 -> "Push Day"
        2 -> "Pull Day"
        3 -> "Leg Day"
        4 -> "Upper Body Day"
        5 -> "Shoulders & Arms Day"
        6 -> "Core & Conditioning Day"
        7 -> "Rest Day"
        else -> "Workout Day"
    }

    fun weekdayName(date: LocalDate = LocalDate.now(), locale: Locale = Locale.getDefault()): String =
        date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
}
