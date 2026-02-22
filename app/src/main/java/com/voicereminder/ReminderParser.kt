package com.voicereminder

import java.util.Calendar
import java.util.regex.Pattern

data class ParsedReminder(
    val label: String,
    val triggerTime: Calendar,
    val useTimer: Boolean,
    val timerSeconds: Int = 0,
    val timerDescription: String = ""
)

object ReminderParser {

    fun parse(input: String): ParsedReminder? {
        val text = input.lowercase().trim()

        // Try relative time first ("in 30 minutes", "in an hour", "in 1 hour and 30 minutes")
        parseRelativeTime(text)?.let { return it }

        // Try absolute time ("at 4:30 PM", "at 4 PM", "at 16:30")
        parseAbsoluteTime(text)?.let { return it }

        // Try bare duration without "in" ("30 minutes wash the cat")
        parseBareDuration(text)?.let { return it }

        return null
    }

    private fun parseRelativeTime(text: String): ParsedReminder? {
        // Match patterns like "in 30 minutes", "in 1 hour", "in an hour and a half",
        // "in 2 hours and 30 minutes", "in 1 and a half hours"
        val relativePattern = Pattern.compile(
            """(?:remind\s+me\s+)?in\s+(.+?)(?:\s+to\s+|\s+that\s+|\s+about\s+)(.+)"""
        )
        val matcher = relativePattern.matcher(text)
        if (!matcher.find()) return null

        val timePhrase = matcher.group(1) ?: return null
        val label = cleanLabel(matcher.group(2) ?: "Reminder")

        val totalMinutes = parseDurationPhrase(timePhrase) ?: return null
        if (totalMinutes <= 0) return null

        val cal = Calendar.getInstance().apply {
            add(Calendar.MINUTE, totalMinutes)
        }

        // Use timer for durations under 24 hours
        val totalSeconds = totalMinutes * 60
        val desc = formatDuration(totalMinutes)

        return ParsedReminder(
            label = label,
            triggerTime = cal,
            useTimer = true,
            timerSeconds = totalSeconds,
            timerDescription = desc
        )
    }

    private fun parseAbsoluteTime(text: String): ParsedReminder? {
        // "at 4:30 PM to wash the cat", "at 16:30 wash the cat", "at 4 PM to wash the cat"
        val absolutePattern = Pattern.compile(
            """(?:remind\s+me\s+)?at\s+(\d{1,2})(?::(\d{2}))?\s*(am|pm|a\.m\.|p\.m\.)?(?:\s+to\s+|\s+that\s+|\s+about\s+|\s+)(.+)"""
        )
        val matcher = absolutePattern.matcher(text)
        if (!matcher.find()) return null

        var hour = matcher.group(1)?.toIntOrNull() ?: return null
        val minute = matcher.group(2)?.toIntOrNull() ?: 0
        val ampm = matcher.group(3)?.replace(".", "")
        val label = cleanLabel(matcher.group(4) ?: "Reminder")

        when (ampm) {
            "pm" -> if (hour != 12) hour += 12
            "am" -> if (hour == 12) hour = 0
        }

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            // If the time is already past, assume tomorrow
            if (before(Calendar.getInstance())) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        return ParsedReminder(label = label, triggerTime = cal, useTimer = false)
    }

    private fun parseBareDuration(text: String): ParsedReminder? {
        // "30 minutes wash the cat", "1 hour take out trash"
        val barePattern = Pattern.compile(
            """(?:remind\s+me\s+)?(\d+)\s+(minutes?|mins?|hours?|hrs?|seconds?|secs?)(?:\s+to\s+|\s+that\s+|\s+about\s+|\s+)(.+)"""
        )
        val matcher = barePattern.matcher(text)
        if (!matcher.find()) return null

        val amount = matcher.group(1)?.toIntOrNull() ?: return null
        val unit = matcher.group(2) ?: return null
        val label = cleanLabel(matcher.group(3) ?: "Reminder")

        val totalMinutes = when {
            unit.startsWith("hour") || unit.startsWith("hr") -> amount * 60
            unit.startsWith("min") -> amount
            unit.startsWith("sec") -> 1 // round up to 1 minute
            else -> return null
        }

        val cal = Calendar.getInstance().apply {
            add(Calendar.MINUTE, totalMinutes)
        }

        return ParsedReminder(
            label = label,
            triggerTime = cal,
            useTimer = true,
            timerSeconds = if (unit.startsWith("sec")) amount else totalMinutes * 60,
            timerDescription = formatDuration(totalMinutes)
        )
    }

    /**
     * Parse natural language duration phrases into total minutes.
     * Handles: "30 minutes", "an hour", "1 hour and 30 minutes",
     * "a half hour", "an hour and a half", "2 and a half hours", etc.
     */
    private fun parseDurationPhrase(phrase: String): Int? {
        var total = 0
        val p = phrase.trim()

        // "a half hour" / "half an hour"
        if (p == "a half hour" || p == "half an hour" || p == "half hour") return 30

        // "an hour and a half" / "a hour and a half"
        if (p.matches(Regex("""a?n?\s*hour\s+and\s+a\s+half"""))) return 90

        // "X and a half hours"
        val halfHoursPattern = Regex("""(\d+)\s+and\s+a\s+half\s+hours?""")
        halfHoursPattern.find(p)?.let {
            return it.groupValues[1].toInt() * 60 + 30
        }

        // Compound: "2 hours and 30 minutes", "1 hour 30 minutes"
        val hoursPattern = Regex("""(\d+)\s+hours?|an?\s+hour""")
        val minutesPattern = Regex("""(\d+)\s+(?:minutes?|mins?)""")
        val secondsPattern = Regex("""(\d+)\s+(?:seconds?|secs?)""")

        var found = false

        hoursPattern.find(p)?.let { match ->
            total += (match.groupValues[1].toIntOrNull() ?: 1) * 60
            found = true
        }

        minutesPattern.find(p)?.let { match ->
            total += match.groupValues[1].toInt()
            found = true
        }

        secondsPattern.find(p)?.let { match ->
            total += 1 // round up
            found = true
        }

        if (found) return total

        // Simple number + unit: "30 minutes"
        val simplePattern = Regex("""(\d+)\s+(minutes?|mins?|hours?|hrs?|seconds?|secs?)""")
        simplePattern.find(p)?.let { match ->
            val amount = match.groupValues[1].toInt()
            return when {
                match.groupValues[2].startsWith("hour") || match.groupValues[2].startsWith("hr") -> amount * 60
                match.groupValues[2].startsWith("min") -> amount
                match.groupValues[2].startsWith("sec") -> 1
                else -> null
            }
        }

        return null
    }

    private fun formatDuration(minutes: Int): String {
        val hours = minutes / 60
        val mins = minutes % 60
        return when {
            hours > 0 && mins > 0 -> "$hours hour${if (hours > 1) "s" else ""} and $mins minute${if (mins > 1) "s" else ""}"
            hours > 0 -> "$hours hour${if (hours > 1) "s" else ""}"
            else -> "$mins minute${if (mins > 1) "s" else ""}"
        }
    }

    private fun cleanLabel(raw: String): String {
        return raw
            .trim()
            .removeSuffix(".")
            .removeSuffix(",")
            .replaceFirstChar { it.uppercase() }
    }
}
