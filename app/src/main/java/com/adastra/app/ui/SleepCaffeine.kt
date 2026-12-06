package com.adastra.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adastra.app.data.AppData
import com.adastra.app.data.Caffeine
import com.adastra.app.data.DayEntry
import com.adastra.app.data.DrinkType
import com.adastra.app.data.Repository
import com.adastra.app.data.appToday
import com.adastra.app.data.fmtDuration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val zone get() = ZoneId.systemDefault()
private val clock = DateTimeFormatter.ofPattern("h:mm a")
private fun hm(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).format(clock)

// ---------------------------------------------------------------- sleep

/** Sleep: press when you go to bed, press again when you wake; the night is logged on its own. */
@Composable
fun SleepCard(repo: Repository, data: AppData, date: LocalDate, entry: DayEntry) {
    var fixing by remember { mutableStateOf(false) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val isToday = date == appToday()
    val since = data.sleepingSince
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(since) { while (since != null) { now = System.currentTimeMillis(); kotlinx.coroutines.delay(30_000) } }

    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label(if (since != null && isToday) "Asleep" else "Sleep", Modifier.weight(1f))
            val nap = entry.nap
            if (entry.sleep != null || nap != null) Text(
                listOfNotNull(entry.sleep?.let { fmtDuration(it) }, nap?.let { "${fmtDuration(it)} nap" }).joinToString(" + "),
                color = Astra.Text, fontSize = 15.sp, style = Numbers,
            )
        }
        if (isToday && since != null) {
            Text("Since ${hm(since)}", color = Astra.Text, fontSize = 26.sp, style = Score, modifier = Modifier.padding(top = 6.dp))
            Text("${fmtDuration((now - since) / 3_600_000f)} so far", color = Astra.Muted, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            BigButton("☀  I'm awake", Astra.Text, Astra.Bg) { com.adastra.app.notify.SleepNotice.wake(ctx) }
            Text(
                "Cancel", color = Astra.Muted, fontSize = 13.sp,
                modifier = Modifier.padding(top = 8.dp).clickable { repo.cancelSleep() },
            )
        } else {
            if (entry.bed != null && entry.wake != null) {
                Text(
                    "${hm(entry.bed)}  →  ${hm(entry.wake)}", color = Astra.Muted, fontSize = 14.sp, style = Numbers,
                    modifier = Modifier.padding(top = 4.dp),
                )
            } else if (entry.sleep == null) {
                Hint(if (isToday) "Press when you go to bed and again when you wake up. The night logs itself." else "Not logged.", Modifier.padding(top = 4.dp))
            }
            if (isToday) {
                Spacer(Modifier.height(12.dp))
                val left = Caffeine.inBody(data, System.currentTimeMillis()).roundToInt()
                BigButton("☾  Going to sleep", Astra.Empty, Astra.Text) { repo.goToSleep() }
                if (left >= 40) Hint("About $left mg of caffeine is still in your system.", Modifier.padding(top = 6.dp))
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Text(
                    if (entry.sleep == null) "Enter times" else "Fix times", color = Astra.Muted, fontSize = 13.sp,
                    modifier = Modifier.clickable { fixing = true },
                )
                if (entry.sleep != null) Text("Clear", color = Astra.Muted, fontSize = 13.sp, modifier = Modifier.clickable { repo.clearNight(date) })
            }
        }
    }
    if (fixing) NightDialog(date, entry, onDismiss = { fixing = false }) { bed, wake -> repo.setNight(date, bed, wake); fixing = false }
}

@Composable
private fun BigButton(text: String, bg: Color, fg: Color, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(12.dp)).background(bg).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = fg, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
}

/** Bed and wake times for a night that ended on [date]. A bedtime after noon is the evening before. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NightDialog(date: LocalDate, entry: DayEntry, onDismiss: () -> Unit, onSave: (Long, Long) -> Unit) {
    val bed0 = entry.bed?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalTime() } ?: LocalTime.of(23, 0)
    val wake0 = entry.wake?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalTime() } ?: LocalTime.of(7, 0)
    var bed by remember { mutableStateOf(bed0) }
    var wake by remember { mutableStateOf(wake0) }
    var picking by remember { mutableIntStateOf(0) }     // 0 none, 1 bed, 2 wake

    fun bedMs() = (if (bed.hour >= 12) date.minusDays(1) else date).atTime(bed).atZone(zone).toInstant().toEpochMilli()
    fun wakeMs() = date.atTime(wake).atZone(zone).toInstant().toEpochMilli()
    val hours = (wakeMs() - bedMs()) / 3_600_000f

    if (picking != 0) {
        val st = rememberTimePickerState((if (picking == 1) bed else wake).hour, (if (picking == 1) bed else wake).minute, false)
        AlertDialog(
            onDismissRequest = { picking = 0 },
            containerColor = Astra.Surface,
            title = { Text(if (picking == 1) "Went to bed" else "Woke up", color = Astra.Text) },
            text = {
                TimePicker(
                    st,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = Astra.Empty, selectorColor = Astra.Signal, clockDialSelectedContentColor = Astra.Text,
                        clockDialUnselectedContentColor = Astra.Muted, timeSelectorSelectedContainerColor = Astra.Signal,
                        timeSelectorUnselectedContainerColor = Astra.Empty, timeSelectorSelectedContentColor = Astra.Text,
                        timeSelectorUnselectedContentColor = Astra.Muted, periodSelectorSelectedContainerColor = Astra.Signal,
                        periodSelectorUnselectedContainerColor = Astra.Empty, periodSelectorSelectedContentColor = Astra.Text,
                        periodSelectorUnselectedContentColor = Astra.Muted, periodSelectorBorderColor = Astra.Line,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val t = LocalTime.of(st.hour, st.minute)
                    if (picking == 1) bed = t else wake = t
                    picking = 0
                }) { Text("OK", color = Astra.Signal) }
            },
            dismissButton = { TextButton(onClick = { picking = 0 }) { Text("Cancel", color = Astra.Muted) } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Astra.Surface,
        title = { Text("The night before ${date.format(DateTimeFormatter.ofPattern("EEE d MMM"))}", color = Astra.Text) },
        text = {
            Column {
                TimeRow("Went to bed", bed) { picking = 1 }
                TimeRow("Woke up", wake) { picking = 2 }
                Text(
                    if (hours > 0f) "${fmtDuration(hours)} of sleep" else "Wake-up has to be after bedtime",
                    color = if (hours > 0f) Astra.Text else Astra.Signal, fontSize = 15.sp, modifier = Modifier.padding(top = 12.dp),
                )
            }
        },
        confirmButton = { TextButton(enabled = hours in 0.25f..20f, onClick = { onSave(bedMs(), wakeMs()) }) { Text("Save", color = Astra.Signal) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Astra.Muted) } },
    )
}

@Composable
private fun TimeRow(label: String, t: LocalTime, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Astra.Muted, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(t.format(clock), color = Astra.Text, fontSize = 20.sp, style = Score)
    }
}

// ---------------------------------------------------------------- caffeine

/** Parts of the day a drink can be logged in, with the hour each one counts as. */
private val PARTS = listOf("Morning" to 9, "Noon" to 13, "Evening" to 18, "Night" to 22)

private fun partOf(ms: Long): Int {
    val h = Instant.ofEpochMilli(ms).atZone(zone).hour
    return when { h < 4 -> 3; h < 12 -> 0; h < 17 -> 1; h < 21 -> 2; else -> 3 }
}

/** Today's caffeine: drinks with their time, the day's total against 400 mg, and what's left by bedtime. */
@Composable
fun CaffeineCard(repo: Repository, data: AppData, date: LocalDate, entry: DayEntry) {
    var adding by remember { mutableStateOf(false) }
    val total = entry.drinks.sumOf { it.mg }
    val isToday = date == appToday()
    Card {
        Row(verticalAlignment = Alignment.Bottom) {
            Label("Caffeine", Modifier.weight(1f))
            Text(
                "$total / ${Caffeine.DAILY_LIMIT} mg", style = Numbers, fontSize = 15.sp,
                color = if (total > Caffeine.DAILY_LIMIT) Astra.Signal else Astra.Text,
            )
        }
        BrushBar(total / Caffeine.DAILY_LIMIT.toFloat(), if (total > Caffeine.DAILY_LIMIT) Astra.Signal else Astra.Ink, Modifier.padding(top = 6.dp))
        entry.drinks.sortedBy { it.at }.forEach { d ->
            val t = Caffeine.type(d.kind)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(t?.icon ?: "☕", fontSize = 18.sp, modifier = Modifier.width(30.dp))
                Column(Modifier.weight(1f)) {
                    Text("${Caffeine.name(d.kind)} · ${d.size}", color = Astra.Text, fontSize = 14.sp)
                    Text(PARTS[partOf(d.at)].first, color = Astra.Muted, fontSize = 12.sp)
                }
                Text("${d.mg} mg", color = Astra.Text, fontSize = 14.sp, style = Numbers)
                Text("  ×", color = Astra.Muted, fontSize = 18.sp, modifier = Modifier.clickable { repo.removeDrink(date, d.id) }.padding(start = 6.dp))
            }
        }
        if (isToday) {
            val now = System.currentTimeMillis()
            val inBody = Caffeine.inBody(data, now).roundToInt()
            val bedMin = Caffeine.usualBedMinute(data)
            val bedAt = date.atStartOfDay(zone).toInstant().toEpochMilli() + bedMin * 60_000L
            val atBed = if (bedAt > now) Caffeine.inBody(data, bedAt).roundToInt() else null
            if (inBody > 0) Text(
                "In your system now: about $inBody mg" + (atBed?.let { " · at bedtime (${hm(bedAt)}): about $it mg" } ?: ""),
                color = if ((atBed ?: 0) >= 100) Astra.Signal else Astra.Muted, fontSize = 13.sp, lineHeight = 18.sp,
                modifier = Modifier.padding(top = 10.dp),
            )
            if ((atBed ?: 0) >= 100) Hint("Over 100 mg at bedtime usually means lighter, shorter sleep.", Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.height(12.dp))
        BigButton("+  Add a drink", Astra.Empty, Astra.Text) { adding = true }
    }
    if (adding) DrinkSheet(date, onDismiss = { adding = false }) { kind, size, ml, mg, at ->
        repo.addDrink(date, kind, size, ml, mg, at); adding = false
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DrinkSheet(date: LocalDate, onDismiss: () -> Unit, onAdd: (String, String, Int, Int, Long) -> Unit) {
    var type by remember { mutableStateOf<DrinkType?>(null) }
    var size by remember { mutableIntStateOf(0) }
    var adjust by remember { mutableIntStateOf(0) }
    var part by remember { mutableIntStateOf(partOf(System.currentTimeMillis())) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Astra.Surface,
    ) {
        Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding().verticalScroll(rememberScrollState())) {
            Label("What did you drink?")
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Caffeine.drinks.forEach { t ->
                    Pill2("${t.icon} ${t.name}", type == t) { type = t; size = if (t.key == "monster") 3 else 0; adjust = 0 }
                }
            }
            type?.let { t ->
                if (t.sizes.size > 1) {
                Spacer(Modifier.height(18.dp))
                Label(if (t.key == "monster" || t.key == "redbull") "Can size" else "Size")
                FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    t.sizes.forEachIndexed { i, s ->
                        Pill2(if (s.ml > 0 && !s.label.contains("ml")) "${s.label} · ${s.ml} ml" else s.label, size == i) { size = i; adjust = 0 }
                    }
                }
                }
                val s = t.sizes[size]
                val mg = (s.mg + adjust).coerceAtLeast(0)
                Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Round("−") { adjust -= 10 }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$mg mg", color = Astra.Text, fontSize = 40.sp, style = Score)
                        Text(
                            if (adjust != 0) "adjusted" else if (t.key == "milk_coffee") "a normal cup of milk coffee" else "typical for this size",
                            color = Astra.Muted, fontSize = 12.sp,
                        )
                    }
                    Round("+") { adjust += 10 }
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PARTS.forEachIndexed { i, (l, _) -> Pill2(l, part == i) { part = i } }
                }
                Spacer(Modifier.height(18.dp))
                val at = date.atTime(PARTS[part].second, 0).atZone(zone).toInstant().toEpochMilli()
                BigButton("Add $mg mg", Astra.Text, Astra.Bg) { onAdd(t.key, s.label, s.ml, mg, at) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Pill2(text: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(CircleShape).background(if (on) Astra.Text else Astra.Empty).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) { Text(text, color = if (on) Astra.Bg else Astra.Text, fontSize = 14.sp) }
}

@Composable
private fun Round(text: String, onClick: () -> Unit) {
    Box(
        Modifier.size(52.dp).clip(CircleShape).border(1.5.dp, Astra.Line, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = Astra.Text, fontSize = 24.sp) }
}
