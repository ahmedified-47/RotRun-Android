package com.ahmed.rotrun.logic

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

enum class RotRoutineRepeat(val wire: String, val title: String) {
    Daily("daily", "Every day"),
    Weekdays("weekdays", "Weekdays"),
    Custom("custom", "Custom days"),
    Once("once", "Once"),
    ;

    companion object {
        fun fromWire(raw: String?): RotRoutineRepeat = entries.firstOrNull { it.wire == raw } ?: Daily
    }
}

data class RotRoutine(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val message: String,
    val hour: Int,
    val minute: Int,
    val repeatKind: RotRoutineRepeat,
    /** Calendar weekday numbers, Sunday = 1. Used when repeat is Custom. */
    val weekdays: List<Int> = emptyList(),
    val onceDay: String? = null,
    val enabled: Boolean = true,
) {
    val timeLabel: String
        get() {
            val hour12 = when {
                hour == 0 -> 12
                hour > 12 -> hour - 12
                else -> hour
            }
            val suffix = if (hour >= 12) "PM" else "AM"
            return "%d:%02d %s".format(hour12, minute, suffix)
        }

    val scheduleLabel: String
        get() = when (repeatKind) {
            RotRoutineRepeat.Daily -> "Every day · $timeLabel"
            RotRoutineRepeat.Weekdays -> "Weekdays · $timeLabel"
            RotRoutineRepeat.Custom -> weekdays.sorted().joinToString(", ") { weekdayName(it) } + " · $timeLabel"
            RotRoutineRepeat.Once -> (onceDay ?: "Once") + " · $timeLabel"
        }

    companion object {
        fun weekdayName(weekday: Int): String {
            val names = listOf("", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
            return names.getOrElse(weekday) { "" }
        }
    }
}

/** Local Talk to Rot phrases that create a routine without calling the server. */
object RotRoutineChat {
    data class Draft(val hour: Int, val minute: Int, val repeatKind: RotRoutineRepeat, val onceDay: String?, val note: String)

    fun looksLikeRoutine(message: String): Boolean {
        val lower = message.trim().lowercase()
        return lower.contains("remind me") || lower.startsWith("routine") || lower.contains("every day at") || lower.contains("weekdays at")
    }

    fun parse(message: String, today: LocalDate = LocalDate.now()): Draft? {
        val trimmed = message.trim()
        if (!looksLikeRoutine(trimmed)) return null
        val time = parseTime(trimmed.lowercase()) ?: return null
        val lower = trimmed.lowercase()
        val repeat = when {
            lower.contains("weekday") -> RotRoutineRepeat.Weekdays
            lower.contains("once") || lower.contains("today") || lower.contains("tomorrow") -> RotRoutineRepeat.Once
            else -> RotRoutineRepeat.Daily
        }
        val onceDay = if (repeat == RotRoutineRepeat.Once) {
            (if (lower.contains("tomorrow")) today.plusDays(1) else today).toString()
        } else {
            null
        }
        return Draft(time.first, time.second, repeat, onceDay, noteText(trimmed) ?: "Check in with me.")
    }

    fun missingTimeReply(): String = "Tell me a time, like \"remind me at 8pm to put the phone down.\""

    fun rotLine(note: String): String {
        val trimmed = note.trim()
        if (trimmed.lowercase().startsWith("rot")) return trimmed
        return "Hey. $trimmed"
    }

    fun savedReply(routine: RotRoutine, notificationsOn: Boolean): String {
        val line = "Saved. I'll text you ${routine.scheduleLabel.lowercase()}: ${routine.message}"
        return if (notificationsOn) line
        else "Saved ${routine.scheduleLabel.lowercase()}, but notifications are off. Turn them on in Android Settings so I can actually text you."
    }

    private fun parseTime(lower: String): Pair<Int, Int>? {
        val match = Regex("""(\d{1,2})(?::(\d{2}))?\s*(am|pm)?""").find(lower) ?: return null
        var hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: 0
        val suffix = match.groupValues[3]
        if (suffix == "pm" && hour < 12) hour += 12
        if (suffix == "am" && hour == 12) hour = 0
        if (hour !in 0..23 || minute !in 0..59) return null
        // A bare number with no am/pm and no "at" is too easy to confuse with a count.
        if (suffix.isEmpty() && !lower.contains("at ")) return null
        return hour to minute
    }

    private fun noteText(message: String): String? {
        val lower = message.lowercase()
        val to = lower.indexOf(" to ")
        if (to >= 0) {
            val note = message.substring(to + 4).trim()
            return note.ifBlank { null }
        }
        val remind = lower.indexOf("remind me")
        if (remind >= 0) {
            var rest = message.substring(remind + "remind me".length)
            rest = rest.replace(Regex("""at\s+\d{1,2}(?::\d{2})?\s*(am|pm)?""", RegexOption.IGNORE_CASE), "")
            rest = rest.trim().trim('.', ',', '!', '?')
            return rest.ifBlank { null }
        }
        return null
    }
}

/** Next local fire time for one routine, or null when it should not fire again. */
object RotRoutineSchedule {
    fun nextTrigger(routine: RotRoutine, now: LocalDateTime, zone: ZoneId = ZoneId.systemDefault()): Long? {
        if (!routine.enabled) return null
        val time = LocalTime.of(routine.hour.coerceIn(0, 23), routine.minute.coerceIn(0, 59))
        val candidate = when (routine.repeatKind) {
            RotRoutineRepeat.Once -> {
                val day = routine.onceDay?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: now.toLocalDate()
                LocalDateTime.of(day, time).takeIf { it.isAfter(now) }
            }
            RotRoutineRepeat.Daily -> nextDaily(now, time)
            RotRoutineRepeat.Weekdays -> nextOnDays(now, time, setOf(2, 3, 4, 5, 6))
            RotRoutineRepeat.Custom -> nextOnDays(now, time, routine.weekdays.toSet())
        } ?: return null
        return candidate.atZone(zone).toInstant().toEpochMilli()
    }

    private fun nextDaily(now: LocalDateTime, time: LocalTime): LocalDateTime {
        val today = LocalDateTime.of(now.toLocalDate(), time)
        return if (today.isAfter(now)) today else today.plusDays(1)
    }

    private fun nextOnDays(now: LocalDateTime, time: LocalTime, days: Set<Int>): LocalDateTime? {
        if (days.isEmpty()) return null
        for (offset in 0..7) {
            val day = now.toLocalDate().plusDays(offset.toLong())
            val weekday = day.dayOfWeek.value % 7 + 1
            if (weekday !in days) continue
            val at = LocalDateTime.of(day, time)
            if (at.isAfter(now)) return at
        }
        return null
    }
}
