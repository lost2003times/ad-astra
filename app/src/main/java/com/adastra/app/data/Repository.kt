package com.adastra.app.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.util.Collections
import java.util.UUID

/** All data lives in one small JSON file on the phone. */
class Repository(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeLock = Mutex()

    private val _data = MutableStateFlow(load())
    val data: StateFlow<AppData> = _data

    init {
        if (_data.value.since == null) update { it.copy(since = appToday().toString()) }
        // Shifts are logged from the habit list, so make sure there is a Shift habit.
        if (_data.value.habits.none { hourKind(it) == KIND_SHIFT })
            update { it.copy(habits = it.habits + Habit("shift", "Shift", "⏱")) }
        if (_data.value.goals.yearStart == null) update { it.copy(goals = it.goals.copy(yearStart = appToday().toString())) }
    }

    private fun load(): AppData = try {
        if (file.exists()) json.decodeFromString<AppData>(file.readText()) else Defaults.data()
    } catch (e: Exception) {
        // Keep the unreadable file aside instead of silently losing it.
        file.copyTo(File(file.parentFile, "${file.name}.corrupt-${System.currentTimeMillis()}"), overwrite = true)
        Defaults.data()
    }

    fun update(transform: (AppData) -> AppData) {
        _data.updateAndGet(transform)
        scope.launch {
            writeLock.withLock {
                val tmp = File(file.parentFile, "${file.name}.tmp")
                tmp.writeText(json.encodeToString(AppData.serializer(), _data.value))
                if (!tmp.renameTo(file)) {
                    file.writeText(tmp.readText()); tmp.delete()
                }
            }
        }
    }

    // ---- days ----
    private fun updateDay(date: LocalDate, f: (DayEntry) -> DayEntry) = update { d ->
        val key = date.toString()
        d.copy(days = d.days + (key to f(d.days[key] ?: DayEntry(key))))
    }

    fun toggleHabit(date: LocalDate, id: String) = updateDay(date) { e ->
        e.copy(done = if (id in e.done) e.done - id else e.done + id)
    }

    fun setRest(date: LocalDate, rest: Boolean) = updateDay(date) { it.copy(rest = rest) }
    fun setSleep(date: LocalDate, hours: Float?) = updateDay(date) { it.copy(sleep = hours) }
    fun setNote(date: LocalDate, note: String) = updateDay(date) { it.copy(note = note) }

    // ---- habits ----
    fun addHabit(name: String, emoji: String) = update {
        it.copy(habits = it.habits + Habit(UUID.randomUUID().toString(), name, emoji.ifBlank { "✦" }))
    }

    fun editHabit(id: String, name: String, emoji: String) = update { d ->
        d.copy(habits = d.habits.map { if (it.id == id) it.copy(name = name, emoji = emoji.ifBlank { "✦" }) else it })
    }

    fun setArchived(id: String, archived: Boolean) = update { d ->
        d.copy(habits = d.habits.map { if (it.id == id) it.copy(archived = archived) else it })
    }

    /** Removes the habit and every tick it had. Can't be undone. */
    fun deleteHabit(id: String) = update { d ->
        d.copy(
            habits = d.habits.filterNot { it.id == id },
            days = d.days.mapValues { (_, e) -> if (id in e.done) e.copy(done = e.done - id) else e },
        )
    }

    fun moveHabit(id: String, direction: Int) = update { d ->
        val active = d.habits.filter { !it.archived }.toMutableList()
        val i = active.indexOfFirst { it.id == id }
        val j = i + direction
        if (i < 0 || j !in active.indices) d
        else {
            Collections.swap(active, i, j)
            d.copy(habits = active + d.habits.filter { it.archived })
        }
    }

    // ---- words ----
    fun addWord(text: String, fromDate: String?) = update {
        if (text.isBlank() || it.words.any { w -> w.text == text }) it
        else it.copy(words = it.words + Word(UUID.randomUUID().toString(), text, fromDate))
    }

    fun deleteWord(id: String) = update { d -> d.copy(words = d.words.filterNot { it.id == id }) }

    // ---- hours ----
    fun startTimer(kind: String) {
        stopTimer()
        update { it.copy(timer = RunningTimer(kind, System.currentTimeMillis())) }
    }

    /** Ends the running timer and logs it. Returns the logged session, if any. */
    fun stopTimer(): Session? {
        val t = _data.value.timer ?: return null
        val minutes = ((System.currentTimeMillis() - t.start) / 60_000).toInt().coerceAtMost(16 * 60)
        val s = if (minutes >= 1) Session(UUID.randomUUID().toString(), t.kind, appDayOf(t.start).toString(), t.start, minutes) else null
        update { d -> withHourTick(d.copy(timer = null, sessions = if (s != null) d.sessions + s else d.sessions), s) }
        return s
    }

    fun discardTimer() = update { it.copy(timer = null) }

    /** Starts a focus block (study or break) that runs for [ms]. */
    fun startFocus(ms: Long, prevFilter: Int, kind: String, planned: Int, breaks: Int, studyLeft: Long?, lunch: Boolean = false): RunningTimer {
        val now = System.currentTimeMillis()
        val t = RunningTimer(kind, now, now + ms, prevFilter, planned, breaks, studyLeft, lunch)
        update { it.copy(timer = t) }
        return t
    }

    /**
     * Ends the focus block and logs the time it really ran, finished or not:
     * study goes into Study (and ticks the habit), a break is kept as a break.
     * Returns the minutes logged.
     */
    fun endFocus(): Int {
        val t = _data.value.timer ?: return 0
        val stop = minOf(System.currentTimeMillis(), t.end ?: Long.MAX_VALUE)
        val minutes = ((stop - t.start) / 60_000).toInt().coerceIn(0, 24 * 60)
        val s = if (minutes >= 1) Session(UUID.randomUUID().toString(), t.kind, appDayOf(t.start).toString(), t.start, minutes) else null
        update { d ->
            val study = s != null && t.kind == KIND_STUDY
            withHourTick(
                d.copy(
                    timer = null,
                    sessions = if (s != null) d.sessions + s else d.sessions,
                    focusRuns = if (study) (d.focusRuns + FocusRun(t.start, stop)).takeLast(500) else d.focusRuns,
                ),
                s,
            )
        }
        return minutes
    }

    fun addStudyMinutes(date: LocalDate, minutes: Int) =
        setDayHours(KIND_STUDY, date, dayMinutes(_data.value, KIND_STUDY, date) + minutes)

    fun addSession(kind: String, date: LocalDate, minutes: Int) {
        if (minutes <= 0) return
        val start = date.atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val s = Session(UUID.randomUUID().toString(), kind, date.toString(), start, minutes, manual = true)
        update { d -> withHourTick(d.copy(sessions = d.sessions + s), s) }
    }

    fun deleteSession(id: String) = update { d -> d.copy(sessions = d.sessions.filterNot { it.id == id }) }

    fun setGoals(f: (Goals) -> Goals) = update { it.copy(goals = f(it.goals)) }

    /**
     * Sets the day's total hours for study or shift, as typed on the habit list.
     * Timed sessions stay; the typed amount replaces earlier typed entries for that day.
     */
    fun setDayHours(kind: String, date: LocalDate, minutes: Int) = update { d ->
        val key = date.toString()
        val kept = d.sessions.filterNot { it.kind == kind && it.date == key && it.manual }
        val timed = kept.filter { it.kind == kind && it.date == key }.sumOf { it.minutes }
        val extra = minutes - timed
        val start = date.atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val sessions = if (extra > 0) kept + Session(UUID.randomUUID().toString(), kind, key, start, extra, manual = true) else kept
        val total = sessions.filter { it.kind == kind && it.date == key }.sumOf { it.minutes }
        val habit = d.habits.firstOrNull { !it.archived && hourKind(it) == kind }
        val e = d.days[key] ?: DayEntry(key)
        val days = if (habit == null) d.days
            else d.days + (key to e.copy(done = if (total > 0) e.done + habit.id else e.done - habit.id))
        d.copy(sessions = sessions, days = days)
    }

    /** Logged hours count as a step: tick the matching Study or Shift habit for that day. */
    private fun withHourTick(d: AppData, s: Session?): AppData {
        if (s == null) return d
        val habit = d.habits.firstOrNull { !it.archived && hourKind(it) == s.kind } ?: return d
        val e = d.days[s.date] ?: DayEntry(s.date)
        return d.copy(days = d.days + (s.date to e.copy(done = e.done + habit.id)))
    }

    // ---- sleep tracker ----
    fun goToSleep() = update { it.copy(sleepingSince = System.currentTimeMillis()) }

    fun cancelSleep() = update { it.copy(sleepingSince = null) }

    /**
     * Ends the night and logs it on the day you woke up. A second sleep the same day (a nap)
     * adds to that day's total. Under 15 minutes is treated as a mistap and dropped.
     * Returns the hours logged, or null.
     */
    fun wakeUp(): Float? {
        val from = _data.value.sleepingSince ?: return null
        val to = System.currentTimeMillis()
        val hours = (to - from) / 3_600_000f
        if (hours < 0.25f) { cancelSleep(); return null }
        val date = java.time.Instant.ofEpochMilli(to).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        update { d ->
            val key = date.toString()
            val e = d.days[key] ?: DayEntry(key)
            val tracked = e.wake != null && e.sleep != null
            val total = ((if (tracked) e.sleep!! else 0f) + hours).coerceAtMost(20f)
            d.copy(
                sleepingSince = null,
                days = d.days + (key to e.copy(sleep = total, bed = if (tracked) e.bed else from, wake = to)),
            )
        }
        return hours
    }

    /** Sets a night by its bed and wake times (to fix or fill in a night). */
    fun setNight(date: LocalDate, bed: Long, wake: Long) = updateDay(date) {
        it.copy(bed = bed, wake = wake, sleep = ((wake - bed) / 3_600_000f).coerceIn(0f, 20f))
    }

    fun clearNight(date: LocalDate) = updateDay(date) { it.copy(bed = null, wake = null, sleep = null) }

    // ---- caffeine ----
    fun addDrink(date: LocalDate, kind: String, size: String, ml: Int, mg: Int, at: Long = System.currentTimeMillis()) =
        updateDay(date) { it.copy(drinks = it.drinks + Drink(UUID.randomUUID().toString(), kind, size, ml, mg, at)) }

    fun removeDrink(date: LocalDate, id: String) = updateDay(date) { e -> e.copy(drinks = e.drinks.filterNot { it.id == id }) }

    fun setSeenLevel(level: Int) = update { it.copy(seenLevel = level) }

    // ---- AppSec plan ----
    fun togglePlanTask(id: String) = update { d ->
        d.copy(planDone = if (id in d.planDone) d.planDone - id else d.planDone + id)
    }

    fun setPlanProof(week: Int, link: String) = update { d -> d.copy(planProof = d.planProof + ("w$week" to link)) }

    /** The Plan tab's work button: on now, off later, like the sleep tracker. */
    fun startWork() = update { if (it.workingSince != null) it else it.copy(workingSince = System.currentTimeMillis()) }

    /**
     * Ends a work block and logs it as study on the day it started (ticking the Study habit).
     * Under a minute is dropped as a mistap; a forgotten button is capped at 16 hours. Returns the minutes logged.
     */
    fun stopWork(): Int {
        val from = _data.value.workingSince ?: return 0
        val minutes = ((System.currentTimeMillis() - from) / 60_000).toInt().coerceIn(0, 16 * 60)
        val s = if (minutes >= 1) Session(UUID.randomUUID().toString(), KIND_STUDY, appDayOf(from).toString(), from, minutes) else null
        update { d -> withHourTick(d.copy(workingSince = null, sessions = if (s != null) d.sessions + s else d.sessions), s) }
        return if (s != null) minutes else 0
    }

    // ---- focus & settings ----
    fun setFocus(weekStart: LocalDate, text: String) = update { it.copy(focus = it.focus + (weekStart.toString() to text)) }
    fun updateSettings(f: (Settings) -> Settings) = update { it.copy(settings = f(it.settings)) }
}
