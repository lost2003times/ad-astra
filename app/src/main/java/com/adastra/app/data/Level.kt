package com.adastra.app.data

import java.time.LocalDate

/**
 * The level system. Everything you log earns XP, worked out from your whole history (so nothing can
 * drift out of step): study and shift time, habits, days without a zero, good sleep, and daily quests.
 */
data class Rank(val letter: String, val title: String, val from: Int)

data class Quest(val name: String, val done: Boolean, val progress: String, val xp: Int)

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
    val quests: List<Quest>,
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

    const val QUEST_BONUS = 100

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
            e.sleep?.let { s ->
                when {
                    s in 7f..9.5f -> lines += "Slept ${fmtHours(s)} h" to 30
                    s >= 6f -> lines += "Slept ${fmtHours(s)} h" to 15
                }
            }
            if (e.note.isNotBlank()) lines += "Memorable note" to 10
        }
        val q = quests(d, date)
        if (q.isNotEmpty() && q.all { it.done }) lines += "All daily quests" to QUEST_BONUS
        return lines
    }

    /** Today's quests. Study and habits scale with your goals; sleep and caffeine keep you in shape. */
    fun quests(d: AppData, date: LocalDate): List<Quest> {
        val e = d.days[date.toString()]
        val habits = d.habits.filter { !it.archived && hourKind(it) == null }
        val studyGoal = ((d.goals.studyWeek * 60 / 7 + 29) / 30 * 30).coerceAtLeast(30)     // rounded up to ½ h
        val study = dayMinutes(d, KIND_STUDY, date)
        val habitGoal = ((habits.size + 1) / 2).coerceAtLeast(1)                          // half of them
        val ticks = e?.done?.count { id -> habits.any { it.id == id } } ?: 0
        val sleep = e?.sleep
        val mg = e?.drinks?.sumOf { it.mg } ?: 0
        return listOf(
            Quest("Study ${fmtDuration(studyGoal / 60f)}", study >= studyGoal, "${fmtDuration(study / 60f)} / ${fmtDuration(studyGoal / 60f)}", 0),
            Quest("Tick $habitGoal habits", ticks >= habitGoal, "$ticks / $habitGoal", 0),
            Quest("Sleep 7 h or more", (sleep ?: 0f) >= 7f, sleep?.let { "${fmtHours(it)} h" } ?: "not logged", 0),
            Quest("Caffeine under ${Caffeine.DAILY_LIMIT} mg", mg <= Caffeine.DAILY_LIMIT && e != null && e.isStep, "$mg mg", 0),
            Quest("Write something memorable", !e?.note.isNullOrBlank(), if (e?.note.isNullOrBlank()) "not yet" else "done", 0),
        )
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
        val goodNights = d.days.values.count { (it.sleep ?: 0f) >= 7f }
        val stats = listOf(
            StatLine("MIND", "Mind", 10 + (studyH / 10).toInt(), "+1 for every 10 h of study"),
            StatLine("BODY", "Body", 10 + bodyTicks / 3, "+1 for every 3 workouts"),
            StatLine("WILL", "Will", 10 + nonZero / 3, "+1 for every 3 days without a zero"),
            StatLine("REST", "Rest", 10 + goodNights / 3, "+1 for every 3 nights of 7 h+"),
            StatLine("WORK", "Work", 10 + (shiftH / 10).toInt(), "+1 for every 10 h of shifts"),
        )
        return LevelState(
            level, total, left, size(level), rank, ranks.firstOrNull { it.from > level },
            todayLines.sumOf { it.second }, todayLines, quests(d, today), stats,
        )
    }
}
