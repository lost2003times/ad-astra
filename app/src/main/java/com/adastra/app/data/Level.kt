package com.adastra.app.data

import java.time.LocalDate

/**
 * The level system. Everything you log earns XP, worked out from your whole history (so nothing can
 * drift out of step): study and shift time, habits, steps, days without a zero, good sleep and notes.
 */
data class Rank(val letter: String, val title: String, val from: Int)

data class StatLine(val key: String, val name: String, val value: Int, val about: String)

data class LevelState(
    val level: Int,
    val totalXp: Int,
    val intoLevel: Int,          // XP earned inside this level
    val levelSize: Int,          // XP this level needs
    val rank: Rank,
    val nextRank: Rank?,
    val todayXp: Int,
    val todayLines: List<Pair<String, Int>>,
    val stats: List<StatLine>,
    val banked: Boolean = false,  // this week's study XP is waiting until its hours unlock
)

object Level {
    val ranks = listOf(
        Rank("E", "Apprentice", 1),
        Rank("D", "Initiate", 10),
        Rank("C", "Adept", 20),
        Rank("B", "Veteran", 35),
        Rank("A", "Elite", 50),
        Rank("S", "Ascendant", 75),
    )

    /** XP needed to go from [level] to the next one. */
    fun size(level: Int) = 200 + 50 * (level - 1)

    fun rankOf(level: Int) = ranks.last { level >= it.from }

    private val bodyWords = listOf("exercise", "gym", "workout", "run", "walk", "sport", "lift", "train", "yoga", "swim", "cardio", "push")

    private fun isBody(h: Habit) = bodyWords.any { h.name.lowercase().contains(it) }

        // Caps, so one mistyped or forgotten-timer day can't run away with the level.
    const val STUDY_CAP = 12 * 60          // minutes of study that count in a day
    const val WORK_CAP = 16 * 60           // study and shift together, in a day
    const val STEP_CAP = 15_000            // steps that count in a day (benefit levels off past ~10k)
    const val STEPS_PER_XP = 200
    const val STEP_FLOOR = 1_000           // below this a day is just moving about the house

    private fun parse(s: String): LocalDate? = runCatching { LocalDate.parse(s) }.getOrNull()

    /** Study minutes on [date] that count, after the daily caps. */
    private fun countedStudy(d: AppData, date: LocalDate) = dayMinutes(d, KIND_STUDY, date).coerceIn(0, STUDY_CAP)

    private fun countedShift(d: AppData, date: LocalDate) =
        dayMinutes(d, KIND_SHIFT, date).coerceIn(0, WORK_CAP - countedStudy(d, date))

    /**
     * XP for one day, line by line. Study on a day whose hours are still hidden is left out here
     * (it would give the hidden time away) and counted once the week unlocks.
     */
    fun dayXp(d: AppData, date: LocalDate, hiddenFrom: LocalDate? = Plan.hiddenFrom()): List<Pair<String, Int>> {
        val e = d.days[date.toString()]
        val lines = mutableListOf<Pair<String, Int>>()
        val study = countedStudy(d, date)
        val shift = countedShift(d, date)
        if (study > 0 && !Plan.isHidden(date, hiddenFrom)) lines += "Study ${fmtDuration(study / 60f)}" to study
        if (shift > 0) lines += "Shift ${fmtDuration(shift / 60f)}" to shift / 2
        if (e != null) {
            // Hour habits (Study, Shift) earn through their time instead, so they aren't counted twice.
            val ticks = e.done.count { id -> d.habits.firstOrNull { it.id == id }?.let { hourKind(it) == null } ?: true }
            if (ticks > 0) lines += "$ticks ${if (ticks == 1) "habit" else "habits"}" to ticks * 20
            if (e.done.isNotEmpty()) lines += "Not a zero" to 25
            else if (e.rest) lines += "Rest day" to 10
            e.totalSleep?.let { s ->
                when {
                    s in 7f..9.5f -> lines += "Slept ${fmtHours(s)} h" to 30
                    s in 6f..11f -> lines += "Slept ${fmtHours(s)} h" to 15
                }
            }
            e.steps?.let { n ->
                if (n >= STEP_FLOOR) lines += "Walked ${"%,d".format(n)} steps" to n.coerceAtMost(STEP_CAP) / STEPS_PER_XP
            }
            if (e.note.isNotBlank()) lines += "Memorable note" to 10
        }
        return lines
    }

    fun state(d: AppData, today: LocalDate = appToday()): LevelState {
        val hidden = Plan.hiddenFrom()
        val first = (listOfNotNull(d.since?.let(::parse)) + d.days.keys.mapNotNull(::parse) +
            d.sessions.mapNotNull { parse(it.date) }).filter { !it.isAfter(today) }.minOrNull() ?: today
        var total = 0
        var todayLines = emptyList<Pair<String, Int>>()
        var banked = false
        var day = first
        while (!day.isAfter(today)) {
            val lines = dayXp(d, day, hidden)
            total += lines.sumOf { it.second }
            if (day == today) todayLines = lines
            if (Plan.isHidden(day, hidden) && countedStudy(d, day) > 0) banked = true
            day = day.plusDays(1)
        }
        var level = 1
        var left = total
        while (left >= size(level)) { left -= size(level); level++ }
        val rank = rankOf(level)

        // Stats grow from what you've built up over time (hidden study waits, like its XP).
        val seen = Plan.withoutHiddenStudy(d)
        val studyH = seen.sessions.filter { it.kind == KIND_STUDY }.sumOf { it.minutes } / 60f
        val shiftH = d.sessions.filter { it.kind == KIND_SHIFT }.sumOf { it.minutes } / 60f
        val bodyIds = d.habits.filter(::isBody).map { it.id }.toSet()
        val past = d.days.filterKeys { k -> parse(k)?.let { !it.isAfter(today) } ?: false }.values
        val bodyTicks = past.sumOf { e -> e.done.count { it in bodyIds } }
        val steps = past.sumOf { (it.steps ?: 0).toLong() }
        val nonZero = past.count { it.isStep }
        val goodNights = past.count { (it.totalSleep ?: 0f) in 7f..11f }
        val stats = listOf(
            StatLine("MIND", "Mind", 10 + (studyH / 10).toInt(), "+1 for every 10 h of study"),
            StatLine("BODY", "Body", 10 + bodyTicks / 3 + (steps / 100_000).toInt(), "+1 for every 3 workouts and every 100,000 steps"),
            StatLine("WILL", "Will", 10 + nonZero / 3, "+1 for every 3 days without a zero"),
            StatLine("REST", "Rest", 10 + goodNights / 3, "+1 for every 3 nights of 7 h+"),
            StatLine("WORK", "Work", 10 + (shiftH / 10).toInt(), "+1 for every 10 h of shifts"),
        )
        return LevelState(
            level, total, left, size(level), rank, ranks.firstOrNull { it.from > level },
            todayLines.sumOf { it.second }, todayLines, stats, banked,
        )
    }
}
