package com.adastra.app.ui

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.focus.onFocusEvent

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Star
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.adastra.app.data.Level
import com.adastra.app.Tab

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.adastra.app.R
import com.adastra.app.data.AppData
import com.adastra.app.data.DayEntry
import com.adastra.app.data.DayState
import com.adastra.app.data.Habit
import com.adastra.app.data.Hours
import com.adastra.app.data.KIND_SHIFT
import com.adastra.app.data.Repository
import com.adastra.app.data.Stats
import com.adastra.app.data.Word
import com.adastra.app.data.appToday
import com.adastra.app.data.dayMinutes
import com.adastra.app.data.isNap
import com.adastra.app.data.fmtDuration
import com.adastra.app.data.fmtHours
import com.adastra.app.data.hourKind
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
fun TodayScreen(repo: Repository) {
    val data by repo.data.collectAsStateWithLifecycle()
    val today = appToday()
    val entry = data.days[today.toString()] ?: DayEntry(today.toString())
    val habits = data.habits.filter { !it.archived }
    val steps = entry.done.size
    val ySteps = Stats.steps(data, today.minusDays(1))
    val focus = data.focus[Stats.weekStart(today).toString()]
    val h = remember(data) { Hours.summary(data) }

    val level = remember(data) { Level.state(data) }
    val streak = Stats.currentStreak(data, today)
    var levelOpen by remember { mutableStateOf(false) }
    var logKind by remember { mutableStateOf<String?>(null) }
    var choosing by remember { mutableStateOf(false) }
    // Leaves room so the cards start just under the horizon of the background.
    val gap = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.47f - 262f).coerceAtLeast(24f).dp

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassCircle(Icons.Filled.Star, "Level and XP") { levelOpen = true }
                Spacer(Modifier.weight(1f))
                val (pill, dot) = when {
                    data.workBreak != null -> "On a break" to Astra.Signal
                    data.workPausedAt != null -> "Work paused" to Astra.Signal
                    data.workingSince != null -> "Working" to Astra.Signal
                    entry.isStep -> "Streak alive" to Color(0xFF7CE38B)
                    else -> "Log one square" to Astra.Signal
                }
                StatusPill(pill, dot)
                Spacer(Modifier.weight(1f))
                GlassCircle(Icons.Filled.Add, "Log hours") { choosing = true }
            }
        }
        item {
            Column(Modifier.padding(top = 24.dp)) {
                val who = data.settings.name.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""
                Text(today.format(DateTimeFormatter.ofPattern("EEEE d MMM")) + who, color = Astra.Muted, fontSize = 14.sp)
                BigNumber("$streak", if (streak == 1) "day" else "days")
                Text(
                    "Best ${Stats.bestStreak(data)} · " + stepMessage(entry, steps, Stats.steps(data, today.minusDays(1)), true),
                    color = if (entry.isStep) Astra.Muted else Astra.Signal, fontSize = 14.sp, lineHeight = 19.sp,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        item { Spacer(Modifier.height(gap)) }
        item { WeekCard(data, today, level, h) }
        if (!focus.isNullOrBlank()) item {
            Card {
                Label("This week's focus")
                Text(focus, color = Astra.Text, fontSize = 16.sp, lineHeight = 22.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        item { DayEditor(repo, today, entry, habits) }
        item { Card { Label("Words"); Quote(data.words, today) } }
        item { Spacer(Modifier.height(16.dp)) }
    }
    if (levelOpen) StatusDialog(level) { levelOpen = false }
    if (choosing) AlertDialog(
        onDismissRequest = { choosing = false },
        containerColor = Astra.Sheet,
        title = { Text("Log hours", color = Astra.Text) },
        text = { Text("Added to today.", color = Astra.Muted) },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { choosing = false; logKind = KIND_SHIFT }) { Text("Shift", color = Astra.Signal) }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = { choosing = false; logKind = com.adastra.app.data.KIND_STUDY }) { Text("Study", color = Astra.Ink) }
        },
    )
    logKind?.let { kind ->
        val logged = dayMinutes(data, kind, today)
        HoursSheet(if (kind == KIND_SHIFT) "Shift" else "Study", kind == KIND_SHIFT, today, 0, adding = true, onDismiss = { logKind = null }) { m ->
            repo.setDayHours(kind, today, logged + m); logKind = null
        }
    }
    LevelUpWatcher(repo, data)
}

/**
 * This week as a journey, like a flight card: Monday to Sunday with the island rising along the
 * line, then level, study and shift, then a stamp for every day that wasn't a zero. Tap for Plan.
 */
@Composable
private fun WeekCard(d: AppData, today: LocalDate, level: com.adastra.app.data.LevelState, h: com.adastra.app.data.HoursSummary) {
    val current = com.adastra.app.data.Plan.weekOf(today)
    val week = com.adastra.app.data.Plan.week(current)
    val done = com.adastra.app.data.Plan.done(d, week)
    val total = week.tasks.size
    val frac = if (total == 0) 0f else done.toFloat() / total
    val start = Stats.weekStart(today)
    val pager = LocalTabPager.current
    val scope = rememberCoroutineScope()
    Card(Modifier.clickable(enabled = pager != null) { scope.launch { pager?.animateScrollToPage(Tab.Plan.ordinal) } }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("MON", color = Astra.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    "\uD83C\uDFDD\uFE0F  Island $current of ${com.adastra.app.data.Plan.WEEKS}", color = Astra.Text.copy(alpha = 0.85f), fontSize = 12.sp,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.07f))
                        .border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
            Text("SUN", color = Astra.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        }
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 10.dp).height(24.dp), contentAlignment = Alignment.CenterStart) {
            BrushBar(frac, Astra.Signal)
            Sparkle(Astra.Signal, Modifier.offset(x = (maxWidth * frac.coerceIn(0f, 1f)) - 12.dp), size = 24.dp)
        }
        Row {
            Text("Started ${start.format(DateTimeFormatter.ofPattern("d MMM"))}", color = Astra.Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text(if (total > 0 && done == total) "Raised · $done of $total" else "$done of $total done", color = Astra.Muted, fontSize = 12.sp, style = Numbers)
        }
        androidx.compose.material3.HorizontalDivider(color = Astra.Line, modifier = Modifier.padding(vertical = 14.dp))
        Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
            Stat("Level", Modifier.weight(1f).padding(end = 12.dp), ::medal) {
                Text("${level.level}", color = Astra.Text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, style = Numbers)
                BrushBar(level.intoLevel / level.levelSize.toFloat(), Astra.Signal, Modifier.padding(top = 8.dp), height = 6.dp)
            }
            androidx.compose.material3.VerticalDivider(color = Astra.Line)
            Stat("Study", Modifier.weight(1f).padding(horizontal = 12.dp), ::eye) { Text("hidden", color = Astra.Muted, fontSize = 15.sp, modifier = Modifier.padding(top = 3.dp)) }
            androidx.compose.material3.VerticalDivider(color = Astra.Line)
            Stat("Shift", Modifier.weight(1f).padding(start = 12.dp), ::timer) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(fmtDuration(h.weekShift), color = if (h.weekShift >= h.weekShiftGoal) Astra.Signal else Astra.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, style = Numbers)
                }
                Text("of ${h.weekShiftGoal} h", color = Astra.Muted, fontSize = 11.sp)
            }
        }
        WeekSeals(d, today)
    }
}

@Composable
private fun Stat(label: String, modifier: Modifier, icon: androidx.compose.ui.graphics.drawscope.DrawScope.(Color) -> Unit, content: @Composable () -> Unit) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Astra.Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
            androidx.compose.foundation.Canvas(Modifier.size(17.dp)) { icon(Astra.Muted.copy(alpha = 0.85f)) }
        }
        Spacer(Modifier.height(3.dp))
        content()
    }
}

// Small line icons for the stat labels, drawn to fit a square.
private fun medal(s: androidx.compose.ui.graphics.drawscope.DrawScope, c: Color) = with(s) {
    val w = size.width
    val st = androidx.compose.ui.graphics.drawscope.Stroke(w * 0.1f)
    drawLine(c, Offset(w * 0.38f, w * 0.6f), Offset(w * 0.28f, w * 0.98f), w * 0.12f)
    drawLine(c, Offset(w * 0.62f, w * 0.6f), Offset(w * 0.72f, w * 0.98f), w * 0.12f)
    drawCircle(c, w * 0.3f, Offset(w * 0.5f, w * 0.4f))
    drawCircle(Color(0xFF1B2036), w * 0.13f, Offset(w * 0.5f, w * 0.4f))
    drawCircle(c, w * 0.3f, Offset(w * 0.5f, w * 0.4f), style = st)
}
private fun eye(s: androidx.compose.ui.graphics.drawscope.DrawScope, c: Color) = with(s) {
    val w = size.width
    val p = androidx.compose.ui.graphics.Path().apply {
        moveTo(w * 0.02f, w * 0.5f)
        quadraticTo(w * 0.5f, w * 0.0f, w * 0.98f, w * 0.5f)
        quadraticTo(w * 0.5f, w * 1.0f, w * 0.02f, w * 0.5f)
        close()
    }
    drawPath(p, c)
    drawCircle(Color(0xFF1B2036), w * 0.2f, Offset(w * 0.5f, w * 0.5f))
    drawCircle(c, w * 0.11f, Offset(w * 0.5f, w * 0.5f))
}
private fun timer(s: androidx.compose.ui.graphics.drawscope.DrawScope, c: Color) = with(s) {
    val w = size.width
    val o = Offset(w * 0.5f, w * 0.56f)
    drawArc(c, -60f, 320f, false, topLeft = Offset(w * 0.1f, w * 0.16f), size = androidx.compose.ui.geometry.Size(w * 0.8f, w * 0.8f),
        style = androidx.compose.ui.graphics.drawscope.Stroke(w * 0.1f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
    drawLine(c, o, Offset(w * 0.66f, w * 0.4f), w * 0.1f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    drawCircle(c, w * 0.07f, o)
}

/** This week as stamps: filled for every day that wasn't a zero, ringed for today. */
@Composable
private fun WeekSeals(d: AppData, today: LocalDate) {
    val start = Stats.weekStart(today)
    val week = Stats.week(d, start, today)
    val letters = listOf("M", "T", "W", "T", "F", "S", "S")
    Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        week.states.forEachIndexed { i, s ->
            val shape = RoundedCornerShape(12.dp)
            val base = Modifier.weight(1f).height(38.dp)
            val isToday = start.plusDays(i.toLong()) == today
            when (s) {
                DayState.STEP, DayState.REST -> Box(
                    // A done day glows: amber, lighter at the top, with a soft bloom.
                    (if (s == DayState.STEP) base.bloom(Astra.Signal.copy(alpha = 0.5f), radius = 9.dp, corner = 12.dp) else base).clip(shape)
                        .background(if (s == DayState.STEP) Brush.verticalGradient(listOf(Color(0xFFFFB866), Color(0xFFF08A34))) else androidx.compose.ui.graphics.SolidColor(Astra.Rest)),
                    contentAlignment = Alignment.Center,
                ) { Text(letters[i], color = onFill(if (s == DayState.STEP) Astra.Signal else Astra.Rest), fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                else -> Box(
                    base.clip(shape).background(Color.White.copy(alpha = 0.05f))
                        .border(if (isToday) 1.5.dp else 1.dp, if (isToday) Astra.Signal else Color.White.copy(alpha = 0.12f), shape),
                    contentAlignment = Alignment.Center,
                ) { Text(letters[i], color = if (isToday) Astra.Signal else Astra.Muted, fontSize = 12.sp) }
            }
        }
    }
}

@Composable
private fun ScoreLine(label: String, value: Float, goal: Int, color: Color) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(label, color = Astra.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text("${fmtDuration(value)} / $goal h", color = if (value >= goal) color else Astra.Muted, fontSize = 14.sp, style = Numbers)
    }
    BrushBar(value / goal, color, Modifier.padding(top = 6.dp))
}

private const val ROW_DAYS = 3          // earlier days shown faded above the day being filled in
private val CELL = 40.dp
private val DAY_COL = 58.dp
private val HEAD_H = 96.dp

/**
 * The editable part of a day, laid out like the notebook: habit names written sideways along the top,
 * the last few days faded above, and this day's row of squares to fill in. Used by Today and by an
 * unlocked past day.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun DayEditor(repo: Repository, date: LocalDate, entry: DayEntry, habits: List<Habit>) {
    val data by repo.data.collectAsStateWithLifecycle()
    var history by remember { mutableStateOf<Habit?>(null) }
    var asking by remember { mutableStateOf<Habit?>(null) }
    history?.let { h -> HabitHistory(repo, h) { history = null } }
    asking?.let { h ->
        if (isNap(h)) {
            HoursSheet(h.name, false, date, ((entry.nap ?: 0f) * 60).roundToInt(), onDismiss = { asking = null }) { m ->
                repo.setNap(date, m); asking = null
            }
            return@let
        }
        val kind = hourKind(h)!!
        val logged = dayMinutes(data, kind, date)
        // While this week's study is hidden, the sheet adds to the day instead of showing what's there.
        val hide = kind == com.adastra.app.data.KIND_STUDY && com.adastra.app.data.Plan.isHidden(date)
        HoursSheet(h.name, kind == KIND_SHIFT, date, if (hide) 0 else logged, adding = hide, onDismiss = { asking = null }) { m ->
            repo.setDayHours(kind, date, if (hide) logged + m else m); asking = null
        }
    }

    Column {
      Column(Modifier.fillMaxWidth().padding(top = 12.dp).glass().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label(if (date == appToday()) "Today's page" else "This day's page", Modifier.weight(1f))
            Text("${entry.done.size} of ${habits.size}", color = Astra.Muted, fontSize = 13.sp, style = Numbers)
        }
        if (habits.isEmpty()) Hint("Add habits in Setup.", Modifier.padding(top = 8.dp))
        else {
            BookStrip(data, date, habits, onHeading = { history = it }, onHold = { history = it }) { h ->
                if (hourKind(h) != null || isNap(h)) asking = h else repo.toggleHabit(date, h.id)
            }
            Hint("Tap a square to fill it. Study, Shift and Nap ask for hours. Hold a square or tap a heading to see its history.", Modifier.padding(top = 6.dp))
        }

        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassChip(if (entry.rest) "Rest day ✓" else "Rest day", entry.rest, Astra.Rest) { repo.setRest(date, !entry.rest) }
        }
        Hint("A planned recovery day counts as a step.", Modifier.padding(top = 4.dp))
      }

        SleepCard(repo, data, date, entry)
        CaffeineCard(repo, data, date, entry)
        NoteSection(repo, date, entry.note)
    }
}

/**
 * The notebook grid for one day: habit names sideways along the top, the last few days faded above,
 * and this day's row of squares. [onTap] null makes it read-only.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun BookStrip(
    data: AppData, date: LocalDate, habits: List<Habit>,
    onHeading: (Habit) -> Unit, onHold: (Habit) -> Unit, onTap: ((Habit) -> Unit)?,
) {
    val scroll = rememberScrollState()
    Column(Modifier.padding(top = 6.dp).handOffToPager().horizontalScroll(scroll)) {
        Row {
            Spacer(Modifier.width(DAY_COL))
            habits.forEach { h ->
                Box(Modifier.width(CELL).height(HEAD_H).clickable { onHeading(h) }, contentAlignment = Alignment.BottomCenter) {
                    Text(
                        h.name, color = Astra.Muted, fontSize = 13.sp, maxLines = 1, softWrap = false,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 6.dp).sideways(),
                    )
                }
            }
            Box(Modifier.width(CELL + 8.dp).height(HEAD_H), contentAlignment = Alignment.BottomCenter) {
                Text("Sleep", color = Astra.Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp).sideways())
            }
        }
        (ROW_DAYS downTo 0).forEach { back ->
            val day = date.minusDays(back.toLong())
            val e = data.days[day.toString()] ?: DayEntry(day.toString())
            val live = back == 0
            Row(
                Modifier.height(if (live) CELL + 8.dp else CELL).alpha(if (live) 1f else 0.45f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.width(DAY_COL)) {
                    Text(day.format(DateTimeFormatter.ofPattern("EEE")), color = if (live) Astra.Signal else Astra.Muted, fontSize = 12.sp)
                    Text("${day.dayOfMonth}", color = Astra.Text, fontSize = if (live) 18.sp else 14.sp, style = Score)
                }
                habits.forEach { h ->
                    val kind = hourKind(h)
                    val hours = kind?.takeUnless { it == com.adastra.app.data.KIND_STUDY && com.adastra.app.data.Plan.isHidden(day) }
                        ?.let { dayMinutes(data, it, day) / 60f } ?: (if (isNap(h)) e.nap ?: 0f else 0f)
                    BookCell(
                        on = h.id in e.done,
                        hours = if ((kind != null || isNap(h)) && hours > 0f) hours else null,
                        fill = if (kind == KIND_SHIFT) Astra.Signal else Astra.Ink,
                        rest = e.rest && e.done.isEmpty(),
                        big = live,
                        modifier = when {
                            !live -> Modifier
                            onTap == null -> Modifier.combinedClickable(onLongClick = { onHold(h) }, onClick = { onHold(h) })
                            else -> Modifier.combinedClickable(onLongClick = { onHold(h) }, onClick = { onTap(h) })
                        },
                    )
                }
                Box(Modifier.width(CELL + 8.dp), contentAlignment = Alignment.Center) {
                    Text(e.totalSleep?.let { fmtHours(it) } ?: "·", color = if (live) Astra.Text else Astra.Muted, fontSize = 14.sp, style = Numbers)
                }
            }
        }
    }
}

/** One square of the notebook grid. */
@Composable
private fun BookCell(on: Boolean, hours: Float?, fill: Color, rest: Boolean, big: Boolean, modifier: Modifier) {
    val size: Dp = if (big) 34.dp else 24.dp
    val shape = RoundedCornerShape(5.dp)
    Box(Modifier.width(CELL).fillMaxHeight().then(modifier), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(size).clip(shape).then(
                when {
                    on -> Modifier.background(fill)
                    rest -> Modifier.background(Astra.Rest.copy(alpha = 0.35f))
                    else -> Modifier.border(1.5.dp, Astra.Line, shape)
                }
            ),
            contentAlignment = Alignment.Center,
        ) {
            val ink = onFill(fill)
            when {
                hours != null -> Text(fmtNum(hours), color = ink, fontSize = if (big) 13.sp else 10.sp, style = Score)
                on -> Text("✓", color = ink, fontSize = if (big) 16.sp else 11.sp, style = Score)
            }
        }
    }
}

@Composable
private fun Chip(text: String, on: Boolean, color: Color, onClick: () -> Unit) {
    Box(
        Modifier.clip(CircleShape).background(if (on) color else Astra.Surface).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) { Text(text, color = Astra.Text, fontSize = 14.sp) }
}

/** The sheet that slides up for Study or Shift: one big number, presets, and Log. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HoursSheet(name: String, shift: Boolean, date: LocalDate, current: Int, adding: Boolean = false, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var minutes by remember { mutableIntStateOf(if (current > 0) current else 60) }
    val accent = if (shift) Astra.Signal else Astra.Ink
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Astra.Sheet,
    ) {
        BlurBehind()
        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 28.dp)) {
            Label("$name · " + if (date == appToday()) "today" else date.format(DateTimeFormatter.ofPattern("EEE d MMM")))
            Text(if (adding) "How many hours to add?" else "How many hours?", color = Astra.Text, fontSize = 22.sp, modifier = Modifier.padding(top = 4.dp))
            if (adding) Hint("This week's study stays hidden until Sunday night, so this adds to the day.", Modifier.padding(top = 2.dp))
            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                TimeDial(minutes, { minutes = it }, if (shift) Astra.Signal else Astra.Ink, size = 280.dp, caption = "1 turn = 1 hour")
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(if (current > 0) "Clear" else "Cancel", Modifier.weight(1f)) { if (current > 0) onSave(0) else onDismiss() }
                GlassButton("Log ${fmtLength(minutes)}", Modifier.weight(2f), primary = true, enabled = minutes > 0) { onSave(minutes) }
            }
        }
    }
}

private fun fmtNum(v: Float): String = when {
    v % 1f == 0f -> v.toInt().toString()
    (v * 2) % 1f == 0f -> "${v.toInt().takeIf { it > 0 } ?: ""}½"
    else -> String.format("%.1f", v)
}

private fun plural(n: Int) = if (n == 1) "habit" else "habits"

private fun stepMessage(e: DayEntry, steps: Int, ySteps: Int, isToday: Boolean): String = when {
    !e.isStep && isToday -> "Nothing logged yet today. One square, or a rest day, keeps the streak alive."
    !e.isStep -> "Nothing was logged on this day."
    steps == 0 -> "Rest day. It counts."
    steps > ySteps -> "$steps ${plural(steps)}, ${steps - ySteps} more than yesterday."
    steps == ySteps -> "$steps ${plural(steps)}, same as yesterday."
    else -> "$steps ${plural(steps)}. Not a zero."
}

/** One of your own lines, with a red rule beside it. */
@Composable
fun Quote(words: List<Word>, date: LocalDate) {
    if (words.isEmpty()) return
    var offset by remember(date) { mutableIntStateOf(0) }
    val w = words[Math.floorMod(date.toEpochDay() + offset, words.size.toLong()).toInt()]
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 22.dp, bottom = 6.dp)
            .height(IntrinsicSize.Min)
            .clickable { offset++ }
    ) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(Astra.Signal))
        Spacer(Modifier.width(14.dp))
        Text(w.text, color = Astra.Text, fontFamily = Serif, fontStyle = FontStyle.Italic, fontSize = 18.sp, lineHeight = 26.sp)
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun NoteSection(repo: Repository, date: LocalDate, note: String) {
    var text by remember(date) { mutableStateOf(note) }
    var saved by remember(date) { mutableStateOf(false) }
    val bring = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth().padding(top = 12.dp).glass().padding(16.dp).bringIntoViewRequester(bring)) {
        Label("Memorable today")
        OutlinedTextField(
            value = text,
            onValueChange = { text = it; saved = false; repo.setNote(date, it) },
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp).onFocusEvent { f ->
                // The keyboard takes a moment to slide up; scroll once it has.
                if (f.isFocused) scope.launch { kotlinx.coroutines.delay(350); bring.bringIntoView() }
            },
            placeholder = { Text("What from today is worth remembering?", color = Astra.Muted, fontStyle = FontStyle.Italic) },
            maxLines = 8,
            colors = fieldColors(), shape = FieldShape,
        )
        Row {
            Spacer(Modifier.weight(1f))
            TextButton(enabled = text.isNotBlank() && !saved, onClick = { repo.addWord(text.trim(), date.toString()); saved = true }) {
                Text(if (saved) "Saved to your words" else "Save to my words", color = if (saved) Astra.Muted else Astra.Signal)
            }
        }
    }
}
