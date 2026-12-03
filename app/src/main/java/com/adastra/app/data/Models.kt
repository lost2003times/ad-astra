package com.adastra.app.data

import kotlinx.serialization.Serializable

@Serializable
data class Habit(
    val id: String,
    val name: String,
    val emoji: String = "✦",
    val archived: Boolean = false,
)

@Serializable
data class DayEntry(
    val date: String,                 // yyyy-MM-dd
    val done: Set<String> = emptySet(),
    val rest: Boolean = false,        // intentional rest counts as a step
    val sleep: Float? = null,         // hours slept the night before
    val note: String = "",            // one line about the day
    val bed: Long? = null,            // sleep tracker: went to bed (epoch millis)
    val wake: Long? = null,           // sleep tracker: woke up
    val drinks: List<Drink> = emptyList(),
) {
    /** "Never a zero": any habit ticked, or a conscious rest day. */
    val isStep: Boolean get() = done.isNotEmpty() || rest
}

/** A caffeinated drink: [kind] is a key from the drink list, [mg] what it was logged as. */
@Serializable
data class Drink(val id: String, val kind: String, val size: String, val ml: Int, val mg: Int, val at: Long)

@Serializable
data class Word(
    val id: String,
    val text: String,
    val fromDate: String? = null,     // set when saved from a journal line
)

@Serializable
data class Settings(
    val name: String = "",
    val reminderOn: Boolean = true,
    val reminderHour: Int = 21,
    val reminderMinute: Int = 30,
    val newsOn: Boolean = true,
    val newsHour: Int = 8,
    val newsMinute: Int = 0,
)

/** A block of logged time: "study" or "shift". */
@Serializable
data class Session(
    val id: String,
    val kind: String,
    val date: String,                 // app day (4 AM rollover) the session started on
    val start: Long,                  // epoch millis
    val minutes: Int,
    val manual: Boolean = false,      // typed in rather than timed
)

/** A study focus block in progress. [end] is when it runs out; [prevFilter] is the Do Not Disturb state to restore. */
@Serializable
data class RunningTimer(
    val kind: String,
    val start: Long,
    val end: Long? = null,
    val prevFilter: Int = 0,
    val planned: Int = 0,          // minutes the study block was set for (sets the break lengths)
    val breaks: Int = 0,           // breaks taken in this block so far
    val studyLeft: Long? = null,   // on a break taken mid-block: study time still to go, in ms
    val lunch: Boolean = false,    // the break is a lunch break
)

/** A finished focus block, used to see phone use while studying. */
@Serializable
data class FocusRun(val start: Long, val end: Long)

@Serializable
data class Goals(
    val studyYear: Int = 1000,
    val studyWeek: Int = 20,
    val shiftWeek: Int = 20,
    val yearStart: String? = null,    // day the 1000-hour year began
)

@Serializable
data class AppData(
    val habits: List<Habit> = emptyList(),
    val days: Map<String, DayEntry> = emptyMap(),
    val words: List<Word> = emptyList(),
    val settings: Settings = Settings(),
    val focus: Map<String, String> = emptyMap(),   // week start (Monday) -> focus text
    val since: String? = null,                     // first day of using the app
    val sessions: List<Session> = emptyList(),
    val timer: RunningTimer? = null,
    val focusRuns: List<FocusRun> = emptyList(),
    val goals: Goals = Goals(),
    val sleepingSince: Long? = null,               // set while the sleep tracker is running
    val seenLevel: Int = 0,                        // last level shown, for the level-up screen
    val planDone: Set<String> = emptySet(),        // AppSec plan task ids ticked ("w3.1")
    val planProof: Map<String, String> = emptyMap(), // plan week ("w3") -> proof link
    val workingSince: Long? = null,                // set while the Plan tab's work button is on
)

object Defaults {
    fun data(): AppData = AppData(
        habits = listOf(
            Habit("study", "Study", "📚"),
            Habit("reading", "Reading", "📖"),
            Habit("exercise", "Exercise", "💪"),
            Habit("water", "Water", "💧"),
            Habit("food", "Eat well", "🥗"),
        ),
        words = listOf(
            "Ad astra per aspera: to the stars through difficulties.",
            "One step a day is never a zero.",
            "Small steps add up.",
            "A rest day is part of the plan.",
        ).mapIndexed { i, t -> Word("seed$i", t) },
    )
}
