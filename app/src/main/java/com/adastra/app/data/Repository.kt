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

    /**
     * Daily step counts from Health Connect: keeps each day's count, and ticks [habitId] once on
     * every day that reached [goal] (a day untick by hand stays unticked). Returns days newly ticked.
     */
    fun applySteps(steps: Map<LocalDate, Int>, habitId: String?, goal: Int): Int {
        var filled = 0
        update { d ->
            var days = d.days
            var marked = d.walkFilled
            for ((date, n) in steps) {
                val key = date.toString()
                val e = days[key] ?: DayEntry(key)
                var ne = if (e.steps != n) e.copy(steps = n) else e
                if (habitId != null && n >= goal && key !in marked) {
                    if (habitId !in ne.done) filled++
                    ne = ne.copy(done = ne.done + habitId)
                    marked = marked + key
                }
                if (ne != e || key in days) days = days + (key to ne)
            }
            d.copy(days = days, walkFilled = marked)
        }
        return filled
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

    /** Logs a nap of [minutes] on [date] (0 clears it) and ticks or unticks the Nap habit. */
    fun setNap(date: LocalDate, minutes: Int) = update { d ->
        val key = date.toString()
        val e = d.days[key] ?: DayEntry(key)
        val habit = d.habits.firstOrNull { !it.archived && isNap(it) }
        val done = when {
            habit == null -> e.done
            minutes > 0 -> e.done + habit.id
            else -> e.done - habit.id
        }
        d.copy(days = d.days + (key to e.copy(nap = if (minutes > 0) minutes / 60f else null, done = done)))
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


    /** The Plan tab's work button: on now, off later, like the sleep tracker. */
    fun startWork(quieted: Boolean) = update {
        if (it.workingSince != null || it.workBreak != null || it.workPausedAt != null) it
        else System.currentTimeMillis().let { now -> it.copy(workingSince = now, workStretchFrom = now, workQuieted = quieted) }
    }

    fun setWorkQuieted(quieted: Boolean) = update { it.copy(workQuieted = quieted) }

    /**
     * Logs the stretch of work since [AppData.workingSince] as study on the day it started (ticking the
     * Study habit). Under a minute is dropped as a mistap; a forgotten button is capped at 16 hours.
     */
    private fun closeWork(d: AppData, now: Long): Pair<AppData, Int> {
        val from = d.workingSince ?: return d to 0
        val minutes = ((now - from) / 60_000).toInt().coerceIn(0, 16 * 60)
        val s = if (minutes >= 1) Session(UUID.randomUUID().toString(), KIND_STUDY, appDayOf(from).toString(), from, minutes) else null
        val out = d.copy(
            workingSince = null,
            sessions = if (s != null) d.sessions + s else d.sessions,
            focusRuns = if (s != null) (d.focusRuns + FocusRun(from, now)).takeLast(500) else d.focusRuns,
        )
        return withHourTick(out, s) to (if (s != null) minutes else 0)
    }

    /** Ends work (on a break or not). Returns the minutes logged by this last stretch. */
    fun stopWork(): Int {
        var logged = 0
        update { d ->
            closeWork(d, System.currentTimeMillis()).let { (out, m) ->
                logged = m
                out.copy(workBreak = null, workQuieted = false, workPausedAt = null, workStretchFrom = null)
            }
        }
        return logged
    }

    /** Pauses work for a break of [minutes]: the work so far is logged, and work picks up again when it ends. */
    fun startWorkBreak(minutes: Int, lunch: Boolean): WorkBreak? {
        if (_data.value.workingSince == null) return null
        val now = System.currentTimeMillis()
        val b = WorkBreak(now, now + minutes * 60_000L, lunch)
        update { d -> closeWork(d, now).first.copy(workBreak = b, workQuieted = false) }
        return b
    }

    /** Ends the break and starts work again. */
    fun endWorkBreak(quieted: Boolean) = update { d ->
        if (d.workBreak == null) d
        else System.currentTimeMillis().let { now -> d.copy(workBreak = null, workingSince = now, workStretchFrom = now, workQuieted = quieted) }
    }

    /** Instagram came on screen at [at]: the work up to then is logged, and the clock stops. */
    fun pauseWork(at: Long) = update { d ->
        val since = d.workingSince
        if (since == null || d.workBreak != null) d
        else closeWork(d, maxOf(at, since)).first.copy(workPausedAt = maxOf(at, since))
    }

    /** Instagram left the screen at [at]: the clock starts again. */
    fun resumeWork(at: Long) = update { d ->
        val paused = d.workPausedAt ?: return@update d
        d.copy(workPausedAt = null, workingSince = maxOf(at, paused))
    }

    // ---- focus & settings ----
    fun setFocus(weekStart: LocalDate, text: String) = update { it.copy(focus = it.focus + (weekStart.toString() to text)) }
    fun updateSettings(f: (Settings) -> Settings) = update { it.copy(settings = f(it.settings)) }
}
