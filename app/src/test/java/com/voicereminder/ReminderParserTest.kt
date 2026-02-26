package com.voicereminder

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Unit tests for ReminderParser.
 *
 * These tests document the supported dictation patterns and verify
 * that each spoken phrase is correctly interpreted as a reminder with
 * the right label and trigger time.
 */
class ReminderParserTest {

    // ---------------------------------------------------------------
    // Helper: assert a parsed reminder has the expected label and that
    // its trigger time is approximately `expectedMinutesFromNow` in
    // the future (within a 1-minute tolerance for test execution time).
    // ---------------------------------------------------------------
    private fun assertRelativeReminder(
        input: String,
        expectedLabel: String,
        expectedMinutesFromNow: Int
    ) {
        val result = ReminderParser.parse(input)
        assertNotNull("Expected a parsed result for: \"$input\"", result)
        result!!
        assertEquals("Label for: \"$input\"", expectedLabel, result.label)

        val now = Calendar.getInstance()
        val diffMs = result.triggerTime.timeInMillis - now.timeInMillis
        val diffMinutes = diffMs / 60_000.0
        val tolerance = 1.0 // 1 minute tolerance for test execution time
        assertEquals(
            "Trigger time (minutes from now) for: \"$input\"",
            expectedMinutesFromNow.toDouble(),
            diffMinutes,
            tolerance
        )
    }

    private fun assertAbsoluteReminder(
        input: String,
        expectedLabel: String,
        expectedHour: Int,
        expectedMinute: Int
    ) {
        val result = ReminderParser.parse(input)
        assertNotNull("Expected a parsed result for: \"$input\"", result)
        result!!
        assertEquals("Label for: \"$input\"", expectedLabel, result.label)
        assertEquals(
            "Hour for: \"$input\"",
            expectedHour,
            result.triggerTime.get(Calendar.HOUR_OF_DAY)
        )
        assertEquals(
            "Minute for: \"$input\"",
            expectedMinute,
            result.triggerTime.get(Calendar.MINUTE)
        )
    }

    // ---------------------------------------------------------------
    // Relative time: "in <duration> to <label>"
    // ---------------------------------------------------------------

    @Test
    fun `in 30 minutes to wash the cat`() {
        assertRelativeReminder(
            "in 30 minutes to wash the cat",
            "Wash the cat", 30
        )
    }

    @Test
    fun `remind me in 30 minutes to wash the cat`() {
        assertRelativeReminder(
            "remind me in 30 minutes to wash the cat",
            "Wash the cat", 30
        )
    }

    @Test
    fun `in 1 hour to call mom`() {
        assertRelativeReminder(
            "in 1 hour to call mom",
            "Call mom", 60
        )
    }

    @Test
    fun `in an hour to call mom`() {
        assertRelativeReminder(
            "in an hour to call mom",
            "Call mom", 60
        )
    }

    @Test
    fun `in 2 hours and 30 minutes to check the oven`() {
        assertRelativeReminder(
            "in 2 hours and 30 minutes to check the oven",
            "Check the oven", 150
        )
    }

    @Test
    fun `in an hour and a half to take a break`() {
        assertRelativeReminder(
            "in an hour and a half to take a break",
            "Take a break", 90
        )
    }

    @Test
    fun `in 2 and a half hours to pick up groceries`() {
        assertRelativeReminder(
            "in 2 and a half hours to pick up groceries",
            "Pick up groceries", 150
        )
    }

    @Test
    fun `in a half hour to stretch`() {
        assertRelativeReminder(
            "in a half hour to stretch",
            "Stretch", 30
        )
    }

    @Test
    fun `in 5 minutes to flip the pancakes`() {
        assertRelativeReminder(
            "in 5 minutes to flip the pancakes",
            "Flip the pancakes", 5
        )
    }

    @Test
    fun `in 45 minutes to take the clothes out of the dryer`() {
        assertRelativeReminder(
            "in 45 minutes to take the clothes out of the dryer",
            "Take the clothes out of the dryer", 45
        )
    }

    // ---------------------------------------------------------------
    // Relative time with "that" and "about" connectors
    // ---------------------------------------------------------------

    @Test
    fun `remind me in 10 minutes that the pizza is ready`() {
        assertRelativeReminder(
            "remind me in 10 minutes that the pizza is ready",
            "The pizza is ready", 10
        )
    }

    @Test
    fun `in 1 hour about the meeting`() {
        assertRelativeReminder(
            "in 1 hour about the meeting",
            "The meeting", 60
        )
    }

    // ---------------------------------------------------------------
    // Absolute time: "at <time> to <label>"
    // ---------------------------------------------------------------

    @Test
    fun `at 4 30 PM to pick up groceries`() {
        assertAbsoluteReminder(
            "at 4:30 PM to pick up groceries",
            "Pick up groceries", 16, 30
        )
    }

    @Test
    fun `remind me at 3 PM to call the dentist`() {
        assertAbsoluteReminder(
            "remind me at 3 PM to call the dentist",
            "Call the dentist", 15, 0
        )
    }

    @Test
    fun `at 8 AM to take medicine`() {
        assertAbsoluteReminder(
            "at 8 AM to take medicine",
            "Take medicine", 8, 0
        )
    }

    @Test
    fun `at 12 PM to eat lunch`() {
        assertAbsoluteReminder(
            "at 12 PM to eat lunch",
            "Eat lunch", 12, 0
        )
    }

    @Test
    fun `at 12 AM to go to sleep`() {
        assertAbsoluteReminder(
            "at 12 AM to go to sleep",
            "Go to sleep", 0, 0
        )
    }

    @Test
    fun `at 9 30 AM to join the standup`() {
        assertAbsoluteReminder(
            "at 9:30 AM to join the standup",
            "Join the standup", 9, 30
        )
    }

    // ---------------------------------------------------------------
    // Bare duration: "<number> <unit> <label>" (no "in" prefix)
    // ---------------------------------------------------------------

    @Test
    fun `30 minutes wash the cat`() {
        assertRelativeReminder(
            "30 minutes wash the cat",
            "Wash the cat", 30
        )
    }

    @Test
    fun `1 hour take out trash`() {
        assertRelativeReminder(
            "1 hour take out trash",
            "Take out trash", 60
        )
    }

    @Test
    fun `15 minutes to check the mail`() {
        assertRelativeReminder(
            "15 minutes to check the mail",
            "Check the mail", 15
        )
    }

    @Test
    fun `2 hours to water the plants`() {
        assertRelativeReminder(
            "2 hours to water the plants",
            "Water the plants", 120
        )
    }

    // ---------------------------------------------------------------
    // Label cleaning: trailing punctuation removed, first char upper
    // ---------------------------------------------------------------

    @Test
    fun `label trailing period is removed`() {
        val result = ReminderParser.parse("in 5 minutes to do the thing.")
        assertNotNull(result)
        assertEquals("Do the thing", result!!.label)
    }

    @Test
    fun `label trailing comma is removed`() {
        val result = ReminderParser.parse("in 5 minutes to do the thing,")
        assertNotNull(result)
        assertEquals("Do the thing", result!!.label)
    }

    @Test
    fun `label first character is capitalized`() {
        val result = ReminderParser.parse("in 10 minutes to feed the dog")
        assertNotNull(result)
        assertEquals("Feed the dog", result!!.label)
    }

    // ---------------------------------------------------------------
    // Unrecognized input returns null
    // ---------------------------------------------------------------

    @Test
    fun `gibberish returns null`() {
        assertNull(ReminderParser.parse("hello world"))
    }

    @Test
    fun `empty string returns null`() {
        assertNull(ReminderParser.parse(""))
    }

    @Test
    fun `just a time with no label returns null`() {
        assertNull(ReminderParser.parse("in 30 minutes"))
    }

    // ---------------------------------------------------------------
    // All reminders produce a triggerTime (no more useTimer flag)
    // ---------------------------------------------------------------

    @Test
    fun `relative reminder has triggerTime set`() {
        val result = ReminderParser.parse("in 30 minutes to test")
        assertNotNull(result)
        assertNotNull("triggerTime should be set", result!!.triggerTime)
    }

    @Test
    fun `absolute reminder has triggerTime set`() {
        val result = ReminderParser.parse("at 3 PM to test")
        assertNotNull(result)
        assertNotNull("triggerTime should be set", result!!.triggerTime)
    }

    @Test
    fun `bare duration reminder has triggerTime set`() {
        val result = ReminderParser.parse("10 minutes to test")
        assertNotNull(result)
        assertNotNull("triggerTime should be set", result!!.triggerTime)
    }

    @Test
    fun `all reminder types produce same data shape - label and triggerTime only`() {
        // ParsedReminder only has label and triggerTime (no useTimer, timerSeconds, etc.)
        // All reminders are dispatched as alarms (ACTION_SET_ALARM), not timers.
        val relative = ReminderParser.parse("in 5 minutes to test")!!
        val absolute = ReminderParser.parse("at 3 PM to test")!!
        val bare = ReminderParser.parse("10 minutes to test")!!

        // All three produce a label and a triggerTime - same shape, same dispatch path
        for (result in listOf(relative, absolute, bare)) {
            assertNotNull(result.label)
            assertNotNull(result.triggerTime)
        }
    }
}
