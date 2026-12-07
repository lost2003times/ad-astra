package com.adastra.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.adastra.app.Tab
import com.adastra.app.data.AppData
import com.adastra.app.data.Plan
import com.adastra.app.data.PlanTask
import com.adastra.app.data.PlanWeek
import com.adastra.app.data.Repository
import com.adastra.app.data.WeekStatus
import com.adastra.app.data.appToday
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val dayMonth = DateTimeFormatter.ofPattern("d MMM")
private val weekdayDayMonth = DateTimeFormatter.ofPattern("EEE d MMM")
private val clock = DateTimeFormatter.ofPattern("h:mm a")

private val Gold = Color(0xFFF4E3B0)
private val GoldDeep = Color(0xFFE2C77F)
private val GoldLine = Color(0xFFC9A85A)
private val Ember = Color(0xFFD4463C)          // seal red that reads on black (text, rings)
private val SeaDot = Color(0xFF211D18)
private val Ghost = Color(0xFF2A2520)
private val Harbour = Color(0xFF3E474D)

/**
 * The AppSec plan as islands. Each week is an island: every task you finish raises its share of
 * dots, from the middle out. Tick every task and a star rises over it.
 * Finish a phase's 13 islands for a small crown; all 52 for the big one. Hours are logged by the
 * work button but stay hidden until the week closes on Sunday at 11 PM.
 */
@Composable
fun PlanScreen(repo: Repository) {
    val data by repo.data.collectAsStateWithLifecycle()
    val today = appToday()
    val current = Plan.weekOf(today)
    var shown by remember { mutableIntStateOf(current) }
    var showRules by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf<String?>(null) }
    val week = Plan.week(shown)
    val isCurrent = shown == current
    val owed = remember(data, current) { Plan.owed(data, current) }
    val done = Plan.done(data, week)
    val total = week.tasks.size
    val shipped = Plan.status(data, week, current) == WeekStatus.SHIPPED
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val working = data.workingSince != null || data.workBreak != null || data.workPausedAt != null
    // Re-checked on every return to the app, so granting Do Not Disturb access in Settings takes effect at once.
    var dnd by remember { mutableStateOf(com.adastra.app.notify.Work.hasDndAccess(ctx)) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        dnd = com.adastra.app.notify.Work.hasDndAccess(ctx)
        com.adastra.app.notify.Work.refresh(ctx)
        onPauseOrDispose { }
    }
    LaunchedEffect(saved) { if (saved != null) { delay(4000); saved = null } }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 16.dp)) {
        item {
            Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Label("Island $shown of ${Plan.WEEKS} · Phase ${Plan.phaseNumber(shown)}")
                    Text(
                        when {
                            shipped -> "Island raised."
                            done == 0 -> "Open sea."
                            else -> "Land is rising."
                        },
                        color = Astra.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold,
                    )
                    Text(
                        if (week.n < current) "Closed ${week.end.format(weekdayDayMonth)}"
                        else "Due ${week.end.format(weekdayDayMonth)}, 11 PM",
                        color = Astra.Muted, fontSize = 13.sp,
                    )
                }
                if (isCurrent) WorkPill(working) {
                    if (!working) com.adastra.app.notify.Work.start(ctx)
                    else {
                        val wasOnBreak = data.workBreak != null
                        val m = com.adastra.app.notify.Work.stop(ctx)
                        saved = if (m > 0 || wasOnBreak) "Saved. Hours stay hidden until Sunday night." else null
                    }
                }
            }
        }
        item {
            if (isCurrent && working) WorkControls(data, dnd)
            else if (isCurrent && saved != null) Text(
                saved!!, color = Astra.Muted, fontSize = 13.sp,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp),
            )
        }
        item { IslandView(week, data.planDone, shipped) }
        item {
            Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { shown = (shown - 1).coerceAtLeast(1) }, enabled = shown > 1) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous island", tint = if (shown > 1) Astra.Text else Astra.Line)
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "${week.start.format(dayMonth)} – ${week.end.format(dayMonth)}",
                        color = Astra.Text, fontSize = 14.sp, style = Numbers,
                    )
                    if (!isCurrent) Text(
                        "Back to this week", color = Ember, fontSize = 13.sp,
                        modifier = Modifier.clickable { shown = current }.padding(top = 2.dp),
                    )
                }
                IconButton(onClick = { shown = (shown + 1).coerceAtMost(Plan.WEEKS) }, enabled = shown < Plan.WEEKS) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next island", tint = if (shown < Plan.WEEKS) Astra.Text else Astra.Line)
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(
                    coachLine(data, week, done, total, owed.size, today, current),
                    color = if (isCurrent && (owed.isNotEmpty() || (done == total && !shipped))) Ember else Astra.Muted,
                    fontSize = 14.sp, lineHeight = 20.sp,
                )
                if (isCurrent && owed.isNotEmpty()) OwedCard(owed, repo)
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Section(if (week.catchUp) "Catch-up week" else "Raise the island", trailing = "$done/$total") {
                    Hint(
                        if (week.catchUp) "No new topics. Clear what you owe, tidy up, then rest."
                        else "Every task you finish brings up its own piece of land.",
                        Modifier.padding(bottom = 4.dp),
                    )
                    week.tasks.forEach { t -> TaskRow(t.text, t.id in data.planDone) { repo.togglePlanTask(t.id) } }
                    if (shown <= 26) Hint(Plan.PYTHON, Modifier.padding(top = 8.dp))
                    if (shown <= 39) Hint(Plan.LABS, Modifier.padding(top = 6.dp))
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Section("Hours") { HoursBlock(data, week, current) }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Section("The year", trailing = "Island $current of ${Plan.WEEKS}") {
                    Archipelago(data, current, shown) { shown = it }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Section("When you say \"I can't\"") {
                    Plan.cant.chunked(2).forEach { pair ->
                        Row(Modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEach { (kind, rule) ->
                                Column(
                                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(Astra.Surface).padding(12.dp),
                                ) {
                                    Label(kind, color = Ember)
                                    Text(rule, color = Astra.Text, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp)) {
                HorizontalDivider(color = Astra.Line)
                Row(
                    Modifier.fillMaxWidth().clickable { showRules = !showRules }.padding(top = 18.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("The rules", color = Astra.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text(if (showRules) "Hide" else "Show all ${Plan.rules.size}", color = Astra.Muted, fontSize = 14.sp)
                }
                if (showRules) Plan.rules.forEachIndexed { i, r -> Point("${i + 1}. $r") }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

// ---------------------------------------------------------------- the week's island

/** A point of an island in design units (the island is drawn in a 390 × 360 box). */
private class Dot(val x: Float, val y: Float, val size: Float)

/** Small seeded generator (mulberry32), so an island always has the same shape. */
private fun seeded(seed: Int): () -> Float {
    var s = seed
    return {
        s += 0x6D2B79F5
        var t = (s xor (s ushr 15)) * (1 or s)
        t = (t + ((t xor (t ushr 7)) * (61 or t))) xor t
        ((t xor (t ushr 14)).toLong() and 0xFFFFFFFFL).toFloat() / 4294967296f
    }
}

/** Dots for an island, sorted from the middle out, so finished work grows the land outward. */
private fun islandDots(seed: Int, count: Int, cx: Float, cy: Float, radius: Float, gap: Float, big: Boolean): List<Dot> {
    val rnd = seeded(seed)
    val pts = ArrayList<Triple<Float, Float, Float>>()
    var tries = 0
    while (pts.size < count && tries < 8000) {
        tries++
        val a = rnd() * 2f * PI.toFloat()
        val edge = 1f + 0.2f * sin(3f * a + 1f) + 0.12f * sin(5f * a + 2f) + 0.08f * cos(2f * a)
        val r = sqrt(rnd()) * radius * edge
        val x = cx + cos(a) * r * 1.12f
        val y = cy + sin(a) * r * 0.82f
        if (pts.none { (px, py) -> (px - x) * (px - x) + (py - y) * (py - y) < gap * gap }) pts.add(Triple(x, y, r / (radius * edge)))
    }
    return pts.sortedBy { it.third }.map { (x, y, d) -> Dot(x, y, if (big) 9f - (d * 4f).roundToInt() else 3.5f) }
}

private const val DOTS_PER_TASK = 8

@Composable
private fun IslandView(week: PlanWeek, done: Set<String>, shipped: Boolean) {
    val dots = remember(week.n) {
        islandDots(week.n * 7919 + 2026, week.tasks.size * DOTS_PER_TASK, 195f, 178f, 118f, 15f, true)
    }
    val lit = week.tasks.count { it.id in done } * DOTS_PER_TASK
    val rise = remember(week.n) { Animatable(lit.toFloat()) }
    LaunchedEffect(week.n, lit) {
        val diff = abs(rise.value - lit)
        rise.animateTo(lit.toFloat(), tween((diff * 70f).roundToInt().coerceIn(250, 2600), easing = LinearEasing))
    }
    val star = remember(week.n) { Animatable(if (shipped) 1f else 0f) }
    LaunchedEffect(week.n, shipped) {
        if (shipped) { delay(500); star.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) } else star.snapTo(0f)
    }
    val twinkle by rememberInfiniteTransition(label = "twinkle").animateFloat(
        0.55f, 1f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "twinkle",
    )

    Box(Modifier.fillMaxWidth().padding(top = 12.dp).height(330.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val u = size.width / 390f
            val oy = (size.height - 360f * u) / 2f
            // The sea: a faint dot grid.
            var gy = 7f * u
            while (gy < size.height) {
                var gx = 7f * u
                while (gx < size.width) { drawCircle(SeaDot, 1.1f * u, Offset(gx, gy)); gx += 14f * u }
                gy += 14f * u
            }
            val r = rise.value
            dots.forEachIndexed { i, d ->
                val c = Offset(d.x * u, oy + d.y * u)
                val p = ((r - i) / 3f).coerceIn(0f, 1f)
                val rad = d.size / 2f * u
                if (p <= 0f) {
                    drawCircle(Ghost, rad, c)
                } else {
                    val scale = if (p < 0.6f) p / 0.6f * 1.5f else 1.5f - (p - 0.6f) / 0.4f * 0.5f
                    if (p < 1f) drawCircle(Astra.Ink, rad * (1f + 2.4f * p), c, alpha = (1f - p) * 0.5f, style = Stroke(1f * u))
                    if (shipped) drawCircle(Gold, rad * 2.2f, c, alpha = 0.12f)
                    drawCircle(if (shipped) Gold else Astra.Ink, rad * scale, c)
                }
            }
            val sp = star.value
            if (sp > 0f) drawStar(Offset(195f * u, oy + (40f + (1f - sp) * 40f) * u), 15f * u, Gold, sp * twinkle)
        }
        val seal by animateFloatAsState(if (shipped) 1f else 0f, tween(500, delayMillis = if (shipped) 900 else 0), label = "seal")
        if (seal > 0f) {
            Column(
                Modifier.align(Alignment.BottomEnd).padding(end = 22.dp, bottom = 16.dp).size(70.dp)
                    .graphicsLayer { rotationZ = -12f - (1f - seal) * 18f; scaleX = 2.2f - 1.2f * seal; scaleY = 2.2f - 1.2f * seal; alpha = seal }
                    .border(2.dp, Ember, RoundedCornerShape(35.dp)),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Text("RAISED", color = Ember, fontSize = 10.sp, letterSpacing = 2.sp, style = Numbers)
                Text("W${week.n}", color = Ember, fontSize = 18.sp, style = Score)
            }
        }
        val count = (rise.value.coerceAtLeast(0f)).roundToInt().coerceAtMost(dots.size)
        Text(
            "$count of ${dots.size} dots",
            color = Astra.Muted, fontSize = 12.sp, style = Numbers,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 12.dp),
        )
    }
}

private fun DrawScope.drawStar(center: Offset, radius: Float, color: Color, alpha: Float) {
    val path = Path()
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) radius else radius * 0.45f
        val a = -PI.toFloat() / 2f + i * PI.toFloat() / 5f
        val x = center.x + cos(a) * r
        val y = center.y + sin(a) * r
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawCircle(color, radius * 1.8f, center, alpha = 0.12f * alpha)
    drawPath(path, color, alpha = alpha.coerceIn(0f, 1f))
}

/**
 * Under the work button while it's on: the break buttons, or the running break with a way back.
 * The break you get grows with the time worked since the last one; lunch is always 30 min.
 */
@Composable
private fun WorkControls(data: AppData, dnd: Boolean) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val br = data.workBreak
    // Ticks once a minute so the earned break and the break's end stay current.
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(data.workingSince, br) { while (true) { now = System.currentTimeMillis(); delay(30_000) } }
    val at = { ms: Long -> java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault()).format(clock) }
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp)) {
        if (br != null) {
            Text(
                (if (br.lunch) "Lunch" else "Break") + " until ${at(br.end)}. The phone vibrates, then work picks up again.",
                color = Ember, fontSize = 13.sp,
            )
            Row(Modifier.padding(top = 8.dp)) {
                SmallChip("Back to work now") { com.adastra.app.notify.Work.endBreak(ctx, buzz = false) }
            }
        } else if (data.workPausedAt != null) {
            Text("Paused: Instagram is open. Close it and work picks up again.", color = Ember, fontSize = 13.sp)
        } else {
            val since = data.workStretchFrom ?: data.workingSince ?: return@Column
            val earned = com.adastra.app.notify.Work.breakLength((now - since) / 60_000)
            Text(
                if (dnd && data.workQuieted) "Working. Do Not Disturb is on." else "Working.",
                color = Ember, fontSize = 13.sp,
            )
            Row(Modifier.padding(top = 8.dp)) {
                SmallChip("Break · $earned min") { com.adastra.app.notify.Work.takeBreak(ctx, lunch = false) }
                Spacer(Modifier.width(8.dp))
                SmallChip("Lunch · ${com.adastra.app.notify.Work.LUNCH_MIN} min") { com.adastra.app.notify.Work.takeBreak(ctx, lunch = true) }
            }
        }
        if (!com.adastra.app.usage.PhoneUsage.hasAccess(ctx)) Text(
            "To pause work while Instagram is open, allow usage access: tap to open Settings.",
            color = Astra.Muted, fontSize = 13.sp,
            modifier = Modifier.padding(top = 8.dp).clickable { ctx.startActivity(com.adastra.app.usage.PhoneUsage.settingsIntent(ctx)) },
        )
        if (!dnd) Text(
            "Do Not Disturb needs your OK once: tap to allow Ad Astra in Settings.",
            color = Astra.Muted, fontSize = 13.sp,
            modifier = Modifier.padding(top = 8.dp).clickable { ctx.startActivity(com.adastra.app.notify.Work.dndSettingsIntent()) },
        )
    }
}

@Composable
private fun SmallChip(text: String, onClick: () -> Unit) {
    Box(
        Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).border(1.5.dp, Astra.Line, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = Astra.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, style = Numbers) }
}

/** The work button: tap when you start, tap when you stop. No clock. */
@Composable
private fun WorkPill(working: Boolean, onClick: () -> Unit) {
    val pulse by rememberInfiniteTransition(label = "work").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "work",
    )
    Row(
        Modifier.padding(top = 6.dp).height(44.dp).clip(RoundedCornerShape(22.dp))
            .then(if (working) Modifier.background(Astra.Signal) else Modifier.border(1.5.dp, Astra.Line, RoundedCornerShape(22.dp)))
            .clickable(onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(8.dp).graphicsLayer { if (working) { val s = 1f + 0.5f * pulse; scaleX = s; scaleY = s } }
                .clip(RoundedCornerShape(4.dp)).background(if (working) Astra.Text else Ember),
        )
        Spacer(Modifier.width(8.dp))
        Text(if (working) "Working" else "Start", color = Astra.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, style = Numbers)
    }
}

// ---------------------------------------------------------------- words

/** One plain sentence about where the week stands. */
private fun coachLine(d: AppData, week: PlanWeek, done: Int, total: Int, owedCount: Int, today: LocalDate, current: Int): String {
    val left = total - done
    if (week.n > current) return "Opens ${week.start.format(weekdayDayMonth)}. Getting ahead is allowed."
    if (week.n < current) return when {
        left == 0 -> "Raised. A star stands over it."
        else -> "$left still owed from this week. It doesn't disappear."
    }
    val daysLeft = ChronoUnit.DAYS.between(today, week.end).toInt()
    // Burn-out guard: if last week ran well past 20 h (pro rata for the long first week), say so first.
    val last = if (week.n > 1) Plan.week(week.n - 1) else null
    if (last != null && week.n == current) {
        val days = ChronoUnit.DAYS.between(last.start, last.end).toInt() + 1
        val hours = Plan.minutes(d, last) / 60f
        if (hours > 25f * days / 7f) return "Last week ran to ${hours.toInt()} h. Keep this one near 20 and take the rest day."
    }
    return when {
        owedCount > 0 -> "You owe $owedCount from earlier weeks. Clear those first."
        left == 0 && week.catchUp -> "Caught up. Rest now: it's part of the plan."
        left == 0 -> "Island raised. Stop here, guilt-free."
        daysLeft <= 0 -> "Due tonight at 11 PM. $left left."
        week.catchUp -> "Catch-up week: nothing new. Clear what's open, then rest."
        else -> "$left left · due ${week.end.format(weekdayDayMonth)}, 11 PM · $daysLeft ${if (daysLeft == 1) "day" else "days"}"
    }
}

@Composable
private fun OwedCard(owed: List<Pair<PlanWeek, PlanTask>>, repo: Repository) {
    Card(Modifier.padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label("Owed from earlier islands", Modifier.weight(1f), color = Ember)
            Text("${owed.size}", color = Ember, fontSize = 18.sp, style = Score)
        }
        Hint("Nothing disappears, and this week doesn't shrink to make room.", Modifier.padding(top = 4.dp, bottom = 4.dp))
        owed.take(8).forEach { (w, t) -> TaskRow(t.text, false, "Island ${w.n}") { repo.togglePlanTask(t.id) } }
        if (owed.size > 8) Hint("+ ${owed.size - 8} more. Tap a red-ringed island in The year.", Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun TaskRow(text: String, on: Boolean, tag: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(Modifier.padding(top = 1.dp)) { CheckSquare(on) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            if (tag != null) Label(tag, color = Ember)
            Text(
                text, color = if (on) Astra.Muted else Astra.Text, fontSize = 15.sp, lineHeight = 21.sp,
                textDecoration = if (on) TextDecoration.LineThrough else null,
            )
        }
    }
}

// ---------------------------------------------------------------- hours

private fun fmtMinutes(m: Int): String = if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m"

/** A week's hours stay locked until it closes, Sunday 11 PM. */
private fun unlocked(w: PlanWeek): Boolean = !LocalDateTime.now().isBefore(w.end.atTime(23, 0))

@Composable
private fun HoursBlock(d: AppData, week: PlanWeek, current: Int) {
    if (week.n > current) { Hint("This island hasn't opened yet."); return }
    if (!unlocked(week)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Astra.Surface).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Lock, null, tint = Astra.Muted, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            Text(
                "This week's hours unlock on ${week.end.format(weekdayDayMonth)} at 11 PM. Keep working.",
                color = Astra.Text, fontSize = 14.sp, lineHeight = 19.sp,
            )
        }
        val last = if (week.n > 1) Plan.week(week.n - 1) else null
        if (last != null) WeekHours(d, last, Modifier.padding(top = 18.dp))
    } else WeekHours(d, week, Modifier)
}

@Composable
private fun WeekHours(d: AppData, w: PlanWeek, modifier: Modifier) {
    val days = Plan.dayMinutes(d, w)
    val total = days.sumOf { it.second }
    val prev = if (w.n > 1) Plan.minutes(d, Plan.week(w.n - 1)) else null
    val sessions = Plan.sessions(d, w)
    Column(modifier) {
        Label("Island ${w.n} · closed ${w.end.format(weekdayDayMonth)}")
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 4.dp)) {
            Text("${total / 60}", color = Astra.Text, fontSize = 52.sp, lineHeight = 52.sp, style = Score)
            Text("h ", color = Astra.Muted, fontSize = 24.sp, style = Numbers, modifier = Modifier.padding(bottom = 4.dp))
            Text("${total % 60}", color = Astra.Text, fontSize = 52.sp, lineHeight = 52.sp, style = Score)
            Text("m", color = Astra.Muted, fontSize = 24.sp, style = Numbers, modifier = Modifier.padding(bottom = 4.dp))
        }
        Text(
            "worked, across $sessions ${if (sessions == 1) "session" else "sessions"}",
            color = Astra.Text, fontSize = 15.sp,
        )
        if (prev != null) {
            val diff = total - prev
            Text(
                when {
                    diff > 0 -> "${fmtMinutes(diff)} more than island ${w.n - 1}"
                    diff < 0 -> "${fmtMinutes(-diff)} less than island ${w.n - 1}"
                    else -> "Same as island ${w.n - 1}"
                },
                color = Astra.Muted, fontSize = 14.sp,
            )
        }
        val top = max(days.maxOf { it.second }, 60)
        Row(
            Modifier.fillMaxWidth().padding(top = 14.dp).height(120.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom,
        ) {
            days.forEach { (day, m) ->
                val shiftDay = day.dayOfWeek.value in 4..6
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (m == 0) "0" else "%.1f".format(m / 60f), color = Astra.Muted, fontSize = 10.sp, style = Numbers)
                    Spacer(Modifier.height(4.dp))
                    Box(
                        Modifier.fillMaxWidth().height((88f * m / top).coerceAtLeast(2f).dp)
                            .clip(BrushShape).background(if (shiftDay) Astra.Muted else Astra.Ink),
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            days.forEach { (day, _) ->
                Text(
                    day.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, java.util.Locale.getDefault()),
                    color = Astra.Muted, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                )
            }
        }
        Hint("Hours per day. Grey bars are shift days.", Modifier.padding(top = 6.dp))
    }
}

// ---------------------------------------------------------------- the year

private class MiniIsland(val week: Int, val cx: Float, val cy: Float, val dots: List<Dot>)

private fun chain(phase: Int, weeks: IntRange): List<MiniIsland> = weeks.mapIndexed { i, w ->
    val cx = 26f + i * 24.5f
    val cy = 62f + 30f * sin(i * 0.95f + phase * 1.7f) * (if (i % 2 == 1) 1f else 0.6f)
    MiniIsland(w, cx, cy, islandDots(w * 9973 + 17, 10, cx, cy, 10f, 5f, false))
}

@Composable
private fun Archipelago(d: AppData, current: Int, shown: Int, onPick: (Int) -> Unit) {
    val chains = remember { Plan.phases.mapIndexed { pi, p -> chain(pi, p.weeks) } }
    val pulse by rememberInfiniteTransition(label = "now").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "now",
    )
    val crowns = Plan.phases.map { Plan.crowned(d, it) }
    if (crowns.all { it }) CrownBurst()
    Plan.phases.forEachIndexed { pi, p ->
        Row(Modifier.padding(top = if (pi == 0) 0.dp else 18.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${pi + 1}", color = Ember, fontSize = 15.sp, style = Score)
            Spacer(Modifier.width(8.dp))
            Text(p.name, color = Astra.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (crowns[pi]) {
                MiniCrown()
                Spacer(Modifier.width(6.dp))
                Text("GATE PASSED", color = GoldLine, fontSize = 11.sp, letterSpacing = 1.sp, style = Numbers)
            } else Text(p.dates, color = Astra.Muted, fontSize = 12.sp, style = Numbers)
        }
        val islands = chains[pi]
        Canvas(
            Modifier.fillMaxWidth().height(124.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF0E0D0B))
                .then(if (crowns[pi]) Modifier.border(1.dp, GoldLine.copy(alpha = 0.35f), RoundedCornerShape(12.dp)) else Modifier)
                .pointerInput(pi) {
                    detectTapGestures { tap ->
                        val u = size.width / 350f
                        val hit = islands.minByOrNull { val dx = it.cx * u - tap.x; val dy = it.cy * u - tap.y; dx * dx + dy * dy }
                        if (hit != null) onPick(hit.week)
                    }
                },
        ) {
            val u = size.width / 350f
            var gy = 6f * u
            while (gy < size.height) {
                var gx = 6f * u
                while (gx < size.width) { drawCircle(SeaDot, 0.9f * u, Offset(gx, gy)); gx += 12f * u }
                gy += 12f * u
            }
            islands.forEach { isl ->
                val w = Plan.week(isl.week)
                val share = if (w.tasks.isEmpty()) 0f else Plan.done(d, w).toFloat() / w.tasks.size
                val status = Plan.status(d, w, current)
                val lit = (share * isl.dots.size).roundToInt()
                val harbour = w.catchUp && share == 0f
                isl.dots.forEachIndexed { i, dot ->
                    val on = i < lit
                    val color = when {
                        on && status == WeekStatus.SHIPPED -> Gold
                        on -> Astra.Ink
                        harbour -> Harbour
                        else -> Ghost
                    }
                    drawCircle(color, (if (on) 2f else 1.6f) * u, Offset(dot.x * u, dot.y * u))
                }
                val c = Offset(isl.cx * u, isl.cy * u)
                if (status == WeekStatus.SHIPPED) drawStar(Offset(c.x, c.y - 21f * u), 5f * u, Gold, 1f)
                when {
                    isl.week == shown && isl.week != current -> drawCircle(Astra.Text, 15f * u, c, style = Stroke(1.5f * u))
                    isl.week == current -> drawCircle(Astra.Ink, 15f * u * (1f + 0.12f * pulse), c, alpha = 0.9f - 0.5f * pulse, style = Stroke(1.5f * u))
                    status == WeekStatus.OWED -> drawCircle(Ember, 15f * u, c, style = Stroke(1.5f * u))
                }
            }
        }
        Text("Gate: ${p.gate}", color = Astra.Muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 6.dp))
    }
    Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Legend(Gold, false, "Raised")
        Legend(Ember, true, "Owed")
        Legend(Astra.Ink, true, "This week")
        Legend(Harbour, false, "Catch-up")
    }
    Hint("Tap an island to open its week. Raise all 13 in a chain for a crown.", Modifier.padding(top = 8.dp))
}

@Composable
private fun Legend(color: Color, ring: Boolean, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(10.dp).clip(RoundedCornerShape(5.dp))
                .then(if (ring) Modifier.border(1.5.dp, color, RoundedCornerShape(5.dp)) else Modifier.background(color)),
        )
        Spacer(Modifier.width(5.dp))
        Text(label, color = Astra.Muted, fontSize = 11.sp)
    }
}

// ---------------------------------------------------------------- crowns

private class CrownDot(val x: Float, val y: Float, val kind: Int)   // 0 body, 1 band, 2 jewel, 3 tip

/** The crown as dots, in a 66 × 52 box: a staggered grid clipped to the crown's outline. */
private val crownDots: List<CrownDot> by lazy {
    val poly = listOf(5f to 40f, 9f to 12f, 22f to 26f, 33f to 6f, 44f to 26f, 57f to 12f, 61f to 40f)
    fun inside(x: Float, y: Float): Boolean {
        var c = false
        var j = poly.size - 1
        for (i in poly.indices) {
            val (xi, yi) = poly[i]; val (xj, yj) = poly[j]
            if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) c = !c
            j = i
        }
        return c
    }
    val jewels = listOf(Triple(33f, 30f, 4.2f), Triple(20f, 33f, 2.8f), Triple(46f, 33f, 2.8f))
    val out = ArrayList<CrownDot>()
    val step = 2.7f
    var y = 6f
    var row = 0
    while (y <= 48f) {
        var x = 5f
        while (x <= 61f) {
            val px = x + if (row % 2 == 1) step / 2f else 0f
            var kind = when {
                y >= 41f && px <= 61f -> 1
                inside(px, y) -> 0
                else -> -1
            }
            if (kind >= 0) {
                if (jewels.any { (jx, jy, jr) -> (px - jx) * (px - jx) + (y - jy) * (y - jy) <= jr * jr }) kind = 2
                out.add(CrownDot(px, y, kind))
            }
            x += step
        }
        y += step; row++
    }
    listOf(9f to 9.5f, 33f to 3.5f, 57f to 9.5f).forEach { (tx, ty) -> out.add(CrownDot(tx, ty, 3)) }
    out
}

private fun crownColor(kind: Int) = when (kind) { 2 -> Ember; 3 -> Color(0xFFFFF1C4); 1 -> GoldDeep; else -> Gold }

/** The small crown beside a finished phase. */
@Composable
private fun MiniCrown() {
    Canvas(Modifier.width(30.dp).height(24.dp)) {
        val u = size.width / 66f
        crownDots.forEachIndexed { i, c ->
            if (c.kind >= 2 || i % 4 == 0) drawCircle(crownColor(c.kind), (if (c.kind == 2) 1.6f else 1.1f) * u * 2.2f, Offset(c.x * u, c.y * u))
        }
    }
}

/** The year's end: dots rise and assemble into a crown, bottom first, then sparks. */
@Composable
private fun CrownBurst() {
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(3200, easing = LinearEasing)) }
    val shine by rememberInfiniteTransition(label = "shine").animateFloat(
        0.5f, 1f, infiniteRepeatable(tween(1500), RepeatMode.Reverse), label = "shine",
    )
    val starts = remember {
        val rnd = seeded(4242)
        crownDots.map { Triple((rnd() - 0.5f) * 300f, 160f + rnd() * 140f, rnd()) }
    }
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.fillMaxWidth().height(190.dp)) {
            val u = 2.4f * size.height / 190f
            val ox = size.width / 2f - 33f * u
            val oy = 24f * size.height / 190f
            val now = t.value * 3200f
            drawCircle(Gold, 100f * size.height / 190f * (now / 2200f).coerceIn(0f, 1f), Offset(size.width / 2f, oy + 26f * u), alpha = 0.10f)
            crownDots.forEachIndexed { i, c ->
                val (fx, fy, jitter) = starts[i]
                val delayMs = 200f + (48f - c.y) * 22f + jitter * 160f
                val p = ((now - delayMs) / 900f).coerceIn(0f, 1f)
                if (p <= 0f) return@forEachIndexed
                val e = 1f - (1f - p) * (1f - p) * (1f - p)
                val x = ox + c.x * u + fx * (1f - e) * size.height / 190f
                val y = oy + c.y * u + fy * (1f - e) * size.height / 190f
                val r = when (c.kind) { 3 -> 3f; 2 -> 2.5f; else -> 2f } * size.height / 190f
                val a = if (p >= 1f && i % 5 == 0) shine else (0.3f + 0.7f * p)
                if (c.kind >= 2) drawCircle(crownColor(c.kind), r * 2.4f, Offset(x, y), alpha = 0.2f * a)
                drawCircle(crownColor(c.kind), r, Offset(x, y), alpha = a)
            }
            val sp = ((now - 2100f) / 1100f).coerceIn(0f, 1f)
            if (sp in 0.001f..0.999f) for (s in 0 until 12) {
                val ang = s / 12f * 2f * PI.toFloat()
                val c = Offset(size.width / 2f + cos(ang) * 90f * sp, oy + 26f * u + sin(ang) * 70f * sp)
                drawCircle(listOf(Gold, Ember, Astra.Ink)[s % 3], 3f, c, alpha = 1f - sp)
            }
        }
        val words by animateFloatAsState(if (t.value > 0.7f) 1f else 0f, tween(600), label = "words")
        Column(Modifier.graphicsLayer { alpha = words }, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("52 islands raised.", color = Astra.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("Ad astra per aspera.", color = Astra.Muted, fontSize = 15.sp, fontStyle = FontStyle.Italic)
        }
    }
}

// ---------------------------------------------------------------- Today

/** A small card on Today: this week's island, its score and the coach's line. Tapping it opens Plan. */
@Composable
fun PlanGlance(data: AppData) {
    val today = appToday()
    val current = Plan.weekOf(today)
    val week = Plan.week(current)
    val done = Plan.done(data, week)
    val total = week.tasks.size
    val owed = Plan.owed(data, current).size
    val pager = LocalTabPager.current
    val scope = rememberCoroutineScope()
    val complete = total > 0 && done == total
    Card(Modifier.clickable(enabled = pager != null) { scope.launch { pager?.animateScrollToPage(Tab.Plan.ordinal) } }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label("Island $current of ${Plan.WEEKS}", Modifier.weight(1f))
            if (data.workBreak != null) Text("On a break  ", color = Ember, fontSize = 13.sp, style = Numbers)
            else if (data.workPausedAt != null) Text("Paused  ", color = Ember, fontSize = 13.sp, style = Numbers)
            else if (data.workingSince != null) Text("Working  ", color = Ember, fontSize = 13.sp, style = Numbers)
            Text("$done/$total", color = if (complete) Astra.Ink else Ember, fontSize = 18.sp, style = Score)
        }
        BrushBar(if (total == 0) 0f else done.toFloat() / total, if (complete) Astra.Ink else Astra.Signal, Modifier.padding(top = 8.dp))
        Text(
            coachLine(data, week, done, total, owed, today, current),
            color = if (owed > 0) Ember else Astra.Muted, fontSize = 13.sp, lineHeight = 18.sp,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
