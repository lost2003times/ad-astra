package com.adastra.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.adastra.app.Tab
import com.adastra.app.data.AppData
import com.adastra.app.data.Plan
import com.adastra.app.data.PlanWeek
import com.adastra.app.data.Repository
import com.adastra.app.data.WeekStatus
import com.adastra.app.data.appToday
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.launch

private val dayMonth = DateTimeFormatter.ofPattern("d MMM")
private val weekdayDayMonth = DateTimeFormatter.ofPattern("EEE d MMM")

/**
 * The AppSec year plan: this week's must-ship tasks, what's still owed from earlier weeks,
 * the proof link, and the whole year as 52 squares. No clock times and no reminders:
 * only a weekly deadline, Wednesday at 11 PM.
 */
@Composable
fun PlanScreen(repo: Repository) {
    val data by repo.data.collectAsStateWithLifecycle()
    val today = appToday()
    val current = Plan.weekOf(today)
    var shown by remember { mutableIntStateOf(current) }
    var showRules by remember { mutableStateOf(false) }
    val week = Plan.week(shown)
    val phase = Plan.phaseOf(shown)
    val isCurrent = shown == current
    val owed = remember(data, current) { Plan.owed(data, current) }
    val done = Plan.done(data, week)
    val total = week.tasks.size

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Label("AppSec · Phase ${Plan.phaseNumber(shown)} · ${phase.name}")
                    Text(
                        if (isCurrent) "This week" else "Week $shown",
                        color = Astra.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold,
                    )
                }
                IconButton(onClick = { shown = (shown - 1).coerceAtLeast(1) }, enabled = shown > 1) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous week", tint = if (shown > 1) Astra.Text else Astra.Line)
                }
                IconButton(onClick = { shown = (shown + 1).coerceAtMost(Plan.WEEKS) }, enabled = shown < Plan.WEEKS) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next week", tint = if (shown < Plan.WEEKS) Astra.Text else Astra.Line)
                }
            }
        }
        item {
            WeekHero(week, done, total, coachLine(data, week, done, total, owed.size, today, current))
            if (!isCurrent) {
                Text(
                    "Back to this week",
                    color = Astra.Signal, fontSize = 14.sp,
                    modifier = Modifier.padding(top = 10.dp).clickable { shown = current },
                )
            }
        }
        if (isCurrent && owed.isNotEmpty()) item { OwedCard(owed, repo) }
        item {
            Section(if (week.catchUp) "Catch-up week" else "Must ship by Wednesday 11 PM", trailing = "$done/$total") {
                if (week.catchUp) Hint("No new topics. Clear what you owe, tidy up, then rest.", Modifier.padding(bottom = 6.dp))
                week.tasks.forEach { t ->
                    TaskRow(t.text, t.id in data.planDone) { repo.togglePlanTask(t.id) }
                }
                if (shown <= 26) Hint(Plan.PYTHON, Modifier.padding(top = 8.dp))
            }
        }
        item {
            var link by remember(shown) { mutableStateOf(Plan.proof(data, shown)) }
            Section("Proof") {
                Hint("A repo, commit or write-up link for this week. No link, not done.", Modifier.padding(bottom = 8.dp))
                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it; repo.setPlanProof(shown, it) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("github.com/you/appsec-writeups", color = Astra.Muted) },
                    colors = fieldColors(),
                )
                if (done == total && link.isBlank()) {
                    Text(
                        "Everything's ticked, but there's no proof yet.",
                        color = Astra.Signal, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
        item {
            Section("The year", trailing = "Week $current of ${Plan.WEEKS}") {
                YearMap(data, current, shown) { shown = it }
            }
        }
        item {
            Section("When you say \"I can't\"") {
                Plan.cant.forEach { (kind, rule) ->
                    Column(Modifier.padding(vertical = 6.dp)) {
                        Label(kind, color = Astra.Signal)
                        Text(rule, color = Astra.Text, fontSize = 15.sp, lineHeight = 21.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                HorizontalDivider(color = Astra.Line)
                Row(
                    Modifier.fillMaxWidth().clickable { showRules = !showRules }.padding(top = 18.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("The rules", color = Astra.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text(if (showRules) "Hide" else "Show all 7", color = Astra.Muted, fontSize = 14.sp)
                }
                if (showRules) Plan.rules.forEachIndexed { i, r -> Point("${i + 1}. $r") }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

/** The week's score: tasks shipped out of the total, a brush bar, and one plain line from the coach. */
@Composable
private fun WeekHero(week: PlanWeek, done: Int, total: Int, line: Pair<String, Boolean>) {
    val frac by animateFloatAsState(if (total == 0) 0f else done.toFloat() / total, tween(500), label = "plan-week")
    val complete = total > 0 && done == total
    Column(Modifier.padding(top = 6.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("$done", color = if (complete) Astra.Ink else Astra.Signal, fontSize = 72.sp, lineHeight = 72.sp, style = Score)
            Text("/$total", color = Astra.Muted, fontSize = 28.sp, style = Numbers, modifier = Modifier.padding(bottom = 10.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.padding(bottom = 12.dp)) {
                Text(if (total == 1) "task shipped" else "tasks shipped", color = Astra.Text, fontSize = 17.sp)
                Text(
                    "${week.start.format(weekdayDayMonth)} to ${week.end.format(weekdayDayMonth)}",
                    color = Astra.Muted, fontSize = 13.sp,
                )
            }
        }
        BrushBar(frac, if (complete) Astra.Ink else Astra.Signal, Modifier.padding(top = 10.dp))
        Text(
            line.first,
            color = if (line.second) Astra.Signal else Astra.Muted,
            fontSize = 14.sp, lineHeight = 20.sp,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}

/** One plain sentence about where the week stands. The Boolean says whether it's a warning. */
private fun coachLine(
    d: AppData, week: PlanWeek, done: Int, total: Int, owedCount: Int, today: LocalDate, current: Int,
): Pair<String, Boolean> {
    val left = total - done
    val proof = Plan.proof(d, week.n).isNotBlank()
    if (week.n > current) return "Opens ${week.start.format(weekdayDayMonth)}. Getting ahead is allowed." to false
    if (week.n < current) return when {
        left == 0 && proof -> "Shipped, with proof." to false
        left == 0 -> "Ticked, but no proof was saved." to true
        else -> "$left still owed from this week. It doesn't disappear." to true
    }
    val daysLeft = ChronoUnit.DAYS.between(today, week.end).toInt()
    return when {
        owedCount > 0 -> "You owe $owedCount from earlier weeks. Clear those first." to true
        left == 0 && !proof -> "All ticked. Now add the proof link: no link, not done." to true
        left == 0 && week.catchUp -> "Caught up. Rest now: it's part of the plan." to false
        left == 0 -> "Week shipped. Stop here, guilt-free." to false
        daysLeft <= 0 -> "Due tonight at 11 PM. $left left." to true
        week.catchUp -> "Catch-up week: nothing new. Clear what's open, then rest." to false
        else -> "$left left · due Wed ${week.end.format(dayMonth)}, 11 PM · $daysLeft ${if (daysLeft == 1) "day" else "days"}" to false
    }
}

/** Rule 3 made visible: everything unticked from earlier weeks, on top of this week. */
@Composable
private fun OwedCard(owed: List<Pair<PlanWeek, com.adastra.app.data.PlanTask>>, repo: Repository) {
    Card(Modifier.padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label("Owed from earlier weeks", Modifier.weight(1f), color = Astra.Signal)
            Text("${owed.size}", color = Astra.Signal, fontSize = 18.sp, style = Score)
        }
        Hint("Nothing disappears, and this week doesn't shrink to make room.", Modifier.padding(top = 4.dp, bottom = 4.dp))
        owed.take(8).forEach { (w, t) ->
            TaskRow(t.text, false, "Week ${w.n}") { repo.togglePlanTask(t.id) }
        }
        if (owed.size > 8) Hint("+ ${owed.size - 8} more. Tap a red square in The year to see them.", Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun TaskRow(text: String, on: Boolean, tag: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 9.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(Modifier.padding(top = 1.dp)) { CheckSquare(on) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            if (tag != null) Label(tag, color = Astra.Signal)
            Text(
                text,
                color = if (on) Astra.Muted else Astra.Text,
                fontSize = 15.sp, lineHeight = 21.sp,
                textDecoration = if (on) TextDecoration.LineThrough else null,
            )
        }
    }
}

/** The year as the notebook would draw it: one row of 13 squares per phase, its gate underneath. */
@Composable
private fun YearMap(data: AppData, current: Int, shown: Int, onPick: (Int) -> Unit) {
    Plan.phases.forEachIndexed { pi, p ->
        val ws = Plan.weeks.filter { it.n in p.weeks }
        val pd = ws.sumOf { Plan.done(data, it) }
        val pt = ws.sumOf { it.tasks.size }
        Row(Modifier.padding(top = if (pi == 0) 0.dp else 18.dp, bottom = 8.dp), verticalAlignment = Alignment.Bottom) {
            Text("${pi + 1}", color = Astra.Signal, fontSize = 15.sp, style = Score)
            Spacer(Modifier.width(8.dp))
            Text(p.name, color = Astra.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text("$pd/$pt", color = Astra.Muted, fontSize = 12.sp, style = Numbers)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            ws.forEach { w ->
                WeekSquare(
                    w, Plan.status(data, w, current), now = w.n == current, picked = w.n == shown,
                    modifier = Modifier.weight(1f),
                ) { onPick(w.n) }
            }
        }
        Text(p.dates, color = Astra.Muted, fontSize = 12.sp, style = Numbers, modifier = Modifier.padding(top = 6.dp))
        Text("Gate: ${p.gate}", color = Astra.Muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 2.dp))
    }
    Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        LegendItem(Astra.Ink, null, "Shipped")
        LegendItem(Astra.Muted, null, "No proof")
        LegendItem(Astra.Empty, Astra.Signal, "Owed")
        LegendItem(Astra.Rest.copy(alpha = 0.45f), null, "Catch-up")
    }
}

@Composable
private fun WeekSquare(w: PlanWeek, s: WeekStatus, now: Boolean, picked: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(4.dp)
    val fill = when (s) {
        WeekStatus.SHIPPED -> Astra.Ink
        WeekStatus.TICKED -> Astra.Muted
        else -> if (w.catchUp) Astra.Rest.copy(alpha = 0.45f) else Astra.Empty
    }
    val edge: Color? = when {
        picked -> Astra.Text
        now -> Astra.Signal
        s == WeekStatus.OWED -> Astra.Signal
        else -> null
    }
    val number = when (s) {
        WeekStatus.SHIPPED, WeekStatus.TICKED -> Astra.Bg
        WeekStatus.OWED -> Astra.Signal
        else -> if (now) Astra.Text else Astra.Muted
    }
    Box(
        modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(fill)
            .then(if (edge != null) Modifier.border(if (picked || now) 2.dp else 1.5.dp, edge, shape) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text("${w.n}", color = number, fontSize = 9.sp, style = Numbers)
    }
}

@Composable
private fun LegendItem(fill: Color, edge: Color?, label: String) {
    val shape = RoundedCornerShape(3.dp)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(12.dp).clip(shape).background(fill)
                .then(if (edge != null) Modifier.border(1.5.dp, edge, shape) else Modifier)
        )
        Spacer(Modifier.width(5.dp))
        Text(label, color = Astra.Muted, fontSize = 11.sp)
    }
}

/** A small card on Today: this week's score and the coach's line. Tapping it opens the Plan tab. */
@Composable
fun PlanGlance(data: AppData) {
    val today = appToday()
    val current = Plan.weekOf(today)
    val week = Plan.week(current)
    val done = Plan.done(data, week)
    val total = week.tasks.size
    val owed = Plan.owed(data, current).size
    val line = coachLine(data, week, done, total, owed, today, current)
    val pager = LocalTabPager.current
    val scope = rememberCoroutineScope()
    Card(
        Modifier.clickable(enabled = pager != null) {
            scope.launch { pager?.animateScrollToPage(Tab.Plan.ordinal) }
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label("AppSec · week $current of ${Plan.WEEKS}", Modifier.weight(1f))
            Text("$done/$total", color = if (total > 0 && done == total) Astra.Ink else Astra.Signal, fontSize = 18.sp, style = Score)
        }
        BrushBar(if (total == 0) 0f else done.toFloat() / total, if (total > 0 && done == total) Astra.Ink else Astra.Signal, Modifier.padding(top = 8.dp))
        Text(
            line.first,
            color = if (line.second) Astra.Signal else Astra.Muted,
            fontSize = 13.sp, lineHeight = 18.sp,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
