package com.adastra.app.data

import java.time.LocalDate

/**
 * The level system. Everything you log earns XP, worked out from your whole history (so nothing can
 * drift out of step): study and shift time, habits, days without a zero, good sleep and notes.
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

    /** XP for one day, line by line. */
    fun dayXp(d: AppData, date: LocalDate): List<Pair<String, Int>> {
        val key = date.toString()
        val e = d.days[key]
        val lines = mutableListOf<Pair<String, Int>>()
        val study = dayMinutes(d, KIND_STUDY, date)
        val shift = dayMinutes(d, KIND_SHIFT, date)
        if (study > 0) lines += "Study ${fmtDuration(study / 60f)}" to study
        if (shift > 0) lines += "Shift ${fmtDuration(shift / 60f)}" to shift / 2
        if (e != null) {
            val ticks = e.done.count { id -> d.habits.firstOrNull { it.id == id }?.let { hourKind(it) == null } ?: true }
            if (ticks > 0) lines += "$ticks ${if (ticks == 1) "habit" else "habits"}" to ticks * 20
            if (e.done.isNotEmpty()) lines += "Not a zero" to 25
            else if (e.rest) lines += "Rest day" to 10
            e.totalSleep?.let { s ->
                when {
                    s in 7f..9.5f -> lines += "Slept ${fmtHours(s)} h" to 30
                    s >= 6f -> lines += "Slept ${fmtHours(s)} h" to 15
                }
            }
            if (e.note.isNotBlank()) lines += "Memorable note" to 10
        }
        return lines
    }

    fun state(d: AppData, today: LocalDate = appToday()): LevelState {
        val first = (listOfNotNull(d.since?.let { LocalDate.parse(it) }) +
            d.days.keys.map { LocalDate.parse(it) } + d.sessions.map { LocalDate.parse(it.date) }).minOrNull() ?: today
        var total = 0
        var todayLines = emptyList<Pair<String, Int>>()
        var day = first
        while (!day.isAfter(today)) {
            val lines = dayXp(d, day)
            total += lines.sumOf { it.second }
            if (day == today) todayLines = lines
            day = day.plusDays(1)
        }
        var level = 1
        var left = total
        while (left >= size(level)) { left -= size(level); level++ }
        val rank = rankOf(level)

        // Stats grow from what you've built up over time.
        val studyH = d.sessions.filter { it.kind == KIND_STUDY }.sumOf { it.minutes } / 60f
        val shiftH = d.sessions.filter { it.kind == KIND_SHIFT }.sumOf { it.minutes } / 60f
        val bodyIds = d.habits.filter(::isBody).map { it.id }.toSet()
        val bodyTicks = d.days.values.sumOf { e -> e.done.count { it in bodyIds } }
        val nonZero = d.days.values.count { it.isStep }
        val goodNights = d.days.values.count { (it.totalSleep ?: 0f) >= 7f }
        val stats = listOf(
            StatLine("MIND", "Mind", 10 + (studyH / 10).toInt(), "+1 for every 10 h of study"),
            StatLine("BODY", "Body", 10 + bodyTicks / 3, "+1 for every 3 workouts"),
            StatLine("WILL", "Will", 10 + nonZero / 3, "+1 for every 3 days without a zero"),
            StatLine("REST", "Rest", 10 + goodNights / 3, "+1 for every 3 nights of 7 h+"),
            StatLine("WORK", "Work", 10 + (shiftH / 10).toInt(), "+1 for every 10 h of shifts"),
        )
        return LevelState(
            level, total, left, size(level), rank, ranks.firstOrNull { it.from > level },
            todayLines.sumOf { it.second }, todayLines, stats,
        )
    }
}
