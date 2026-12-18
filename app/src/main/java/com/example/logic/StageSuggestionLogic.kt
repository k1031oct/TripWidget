package com.example.logic

import com.example.data.TripStage
import java.util.Calendar
import java.util.Locale

data class StageSuggestion(
    val stage: TripStage,
    val reason: String,
    val evaluatedHour: Int,
    val formattedClock: String,
)

/**
 * Simple deterministic time-of-day stage suggestion foundation.
 * Manual user selection always overrides this suggestion when saved.
 */
object StageSuggestionLogic {

    fun suggestForCurrentTime(): StageSuggestion {
        val now = Calendar.getInstance()
        val hour = now.get(Calendar.HOUR_OF_DAY)
        val minute = now.get(Calendar.MINUTE)
        return suggestForTime(hourOfDay = hour, minute = minute)
    }

    fun suggestForTime(hourOfDay: Int, minute: Int = 0): StageSuggestion {
        val normalizedHour = hourOfDay.coerceIn(0, 23)
        val normalizedMinute = minute.coerceIn(0, 59)
        val clock = String.format(Locale.US, "%02d:%02d", normalizedHour, normalizedMinute)

        val (stage, windowLabel) = when (normalizedHour) {
            in 0..5 -> TripStage.PRE_TRIP to "00:00〜05:59"
            in 6..11 -> TripStage.AIRPORT to "06:00〜11:59"
            in 12..14 -> TripStage.POST_ARRIVAL to "12:00〜14:59"
            in 15..17 -> TripStage.PRE_MEETING to "15:00〜17:59"
            else -> TripStage.RETURN_TRIP to "18:00〜23:59"
        }

        return StageSuggestion(
            stage = stage,
            reason = "現在時刻 $clock ($windowLabel) に基づく提案: ${stage.label}",
            evaluatedHour = normalizedHour,
            formattedClock = clock,
        )
    }

    fun resolveActiveStage(
        manualOverride: TripStage?,
        suggestion: StageSuggestion = suggestForCurrentTime(),
    ): TripStage = manualOverride ?: suggestion.stage
}
