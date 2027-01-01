package com.adastra.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LevelTest {
    private val day = LocalDate.of(2026, 12, 10)
    private val habits = listOf(
        Habit("exercise", "Exercise"), Habit("reading", "Reading"),
        Habit("study", "Study"), Habit("shift", "Shift"),
    )

    private fun data(
        entry: DayEntry? = null, study: Int = 0, shift: Int = 0, extraDays: Map<String, DayEntry> = emptyMap(),
    ): AppData {
        val sessions = buildList {
            if (study > 0) add(Session("s", KIND_STUDY, day.toString(), 0, study))
            if (shift > 0) add(Session("w", KIND_SHIFT, day.toString(), 0, shift))
        }
        val days = (entry?.let { mapOf(day.toString() to it) } ?: emptyMap()) + extraDays
        return AppData(habits = habits, days = days, sessions = sessions)
    }

    private fun xp(d: AppData, hidden: LocalDate? = null) = Level.dayXp(d, day, hidden).sumOf { it.second }

    @Test fun stepsEarnOnePer200UpToCap() {
        assertEquals(40 + 25 + 20, xp(data(DayEntry(day.toString(), done = setOf("exercise"), steps = 8_000))))
        assertEquals(75, xp(data(DayEntry(day.toString(), steps = 40_000))))
        assertEquals(0, xp(data(DayEntry(day.toString(), steps = 999))))
        assertEquals(5, xp(data(DayEntry(day.toString(), steps = 1_000))))
    }

    @Test fun studyIsCappedPerDay() {
        assertEquals(Level.STUDY_CAP, xp(data(study = 24 * 60)))
    }

    @Test fun studyAndShiftTogetherAreCapped() {
        // 12 h study + 14 h shift: only 4 h of the shift fits under the 16 h day.
        assertEquals(12 * 60 + (4 * 60) / 2, xp(data(study = 12 * 60, shift = 14 * 60)))
    }

    @Test fun hourHabitsAreNotCountedTwice() {
        val d = data(DayEntry(day.toString(), done = setOf("study", "shift")), study = 60)
        // 60 for the hour of study, 25 for the day, nothing for the two hour-habit ticks.
        assertEquals(60 + 25, xp(d))
    }

    @Test fun hiddenStudyIsLeftOutAndNotShown() {
        val d = data(study = 90)
        assertEquals(0, xp(d, hidden = day))
        assertFalse(Level.dayXp(d, day, day).any { it.first.startsWith("Study") })
        assertEquals(90, xp(d, hidden = day.plusDays(1)))
    }

    @Test fun sleepBands() {
        fun s(h: Float) = xp(data(DayEntry(day.toString(), sleep = h)))
        assertEquals(30, s(8f)); assertEquals(30, s(7f)); assertEquals(30, s(9.5f))
        assertEquals(15, s(6.5f)); assertEquals(15, s(10f))
        assertEquals(0, s(5f)); assertEquals(0, s(13f))
    }

    @Test fun restOnlyWhenNothingDone() {
        assertEquals(10, xp(data(DayEntry(day.toString(), rest = true))))
        assertEquals(20 + 25, xp(data(DayEntry(day.toString(), done = setOf("reading"), rest = true))))
    }

    @Test fun badKeysAndFutureDaysDontBreakOrCount() {
        val future = day.plusDays(5).toString()
        val d = data(
            DayEntry(day.toString(), done = setOf("reading")),
            extraDays = mapOf("not-a-date" to DayEntry("not-a-date", done = setOf("reading")), future to DayEntry(future, done = setOf("reading"), steps = 20_000)),
        )
        val s = Level.state(d, today = day)
        assertEquals(45, s.totalXp)
        assertEquals(s.totalXp, s.todayXp)
    }

    @Test fun levelsAddUp() {
        val d = data(DayEntry(day.toString(), done = setOf("reading")), study = Level.STUDY_CAP)
        val s = Level.state(d, today = day)
        var left = s.totalXp; var lvl = 1
        while (left >= Level.size(lvl)) { left -= Level.size(lvl); lvl++ }
        assertEquals(lvl, s.level); assertEquals(left, s.intoLevel)
        assertTrue(s.intoLevel < s.levelSize)
    }
}
