package com.adastra.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.adastra.app.data.AppData
import com.adastra.app.data.Level
import com.adastra.app.data.LevelState
import com.adastra.app.data.Rank
import com.adastra.app.data.Repository
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private fun rankColor(r: Rank) = when (r.letter) {
    "S" -> Astra.Signal; "A" -> Astra.Signal; "B" -> Astra.Ink; "C" -> Astra.Ink; "D" -> Astra.Muted; else -> Astra.Rest
}

@Composable
fun RankSeal(rank: Rank, size: Dp, tilt: Float = -6f) {
    Box(
        Modifier.size(size).rotate(tilt).clip(RoundedCornerShape(size / 6)).background(rankColor(rank)),
        contentAlignment = Alignment.Center,
    ) { Text(rank.letter, color = Astra.Bg, fontSize = (size.value * 0.5f).sp, lineHeight = (size.value * 0.55f).sp, style = Score) }
}

/** The level strip on Today: rank, level, XP to the next level. Tap for the full status. */
@Composable
fun LevelBar(data: AppData) {
    val s = remember(data) { Level.state(data) }
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(12.dp)).background(Astra.Surface)
            .clickable { open = true }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RankSeal(s.rank, 42.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("LV ${s.level}", color = Astra.Text, fontSize = 18.sp, style = Score)
                Text("  ${s.rank.title}", color = Astra.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                if (s.todayXp > 0) Text("+${s.todayXp} XP today", color = Astra.Signal, fontSize = 12.sp, style = Numbers)
            }
            BrushBar(s.intoLevel / s.levelSize.toFloat(), Astra.Signal, Modifier.padding(top = 6.dp), height = 7.dp)
            Text(
                "${s.intoLevel} / ${s.levelSize} XP · quests ${s.quests.count { it.done }}/${s.quests.size}",
                color = Astra.Muted, fontSize = 11.sp, style = Numbers, modifier = Modifier.padding(top = 3.dp),
            )
        }
    }
    if (open) StatusDialog(s) { open = false }
}

/** The full status page: level, rank ladder, stats, today's quests and where today's XP came from. */
@Composable
fun StatusDialog(s: LevelState, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxSize().background(Astra.Bg).statusBarsPadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label("Status", Modifier.weight(1f))
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Close", tint = Astra.Text) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                Column(Modifier.weight(1f)) {
                    Label("Level")
                    Text("${s.level}", color = Astra.Text, fontSize = 88.sp, lineHeight = 88.sp, style = Score)
                    Text("Rank ${s.rank.letter} · ${s.rank.title}", color = Astra.Text, fontSize = 16.sp, fontFamily = Serif)
                }
                RankSeal(s.rank, 104.dp)
            }
            BrushBar(s.intoLevel / s.levelSize.toFloat(), Astra.Signal, Modifier.padding(top = 14.dp), height = 10.dp)
            Row(Modifier.padding(top = 4.dp)) {
                Text("${s.intoLevel} / ${s.levelSize} XP", color = Astra.Muted, fontSize = 12.sp, style = Numbers, modifier = Modifier.weight(1f))
                Text("${s.totalXp} XP in all", color = Astra.Muted, fontSize = 12.sp, style = Numbers)
            }
            s.nextRank?.let { Hint("Rank ${it.letter} · ${it.title} at level ${it.from}.", Modifier.padding(top = 6.dp)) }

            Spacer(Modifier.height(22.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Label("Daily quests", Modifier.weight(1f))
                Text("all done: +${Level.QUEST_BONUS} XP", color = Astra.Signal, fontSize = 12.sp)
            }
            Card(Modifier.padding(top = 8.dp)) {
                s.quests.forEachIndexed { i, q ->
                    if (i > 0) HorizontalDivider(color = Astra.Line.copy(alpha = 0.5f))
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(22.dp).clip(RoundedCornerShape(4.dp))
                                .background(if (q.done) Astra.Signal else Color.Transparent)
                                .border(1.5.dp, if (q.done) Astra.Signal else Astra.Line, RoundedCornerShape(4.dp)),
                            contentAlignment = Alignment.Center,
                        ) { if (q.done) Text("✓", color = Astra.Bg, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                        Spacer(Modifier.width(12.dp))
                        Text(q.name, color = if (q.done) Astra.Muted else Astra.Text, fontSize = 15.sp, modifier = Modifier.weight(1f))
                        Text(q.progress, color = Astra.Muted, fontSize = 13.sp, style = Numbers)
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            Label("Stats")
            Card(Modifier.padding(top = 8.dp)) {
                s.stats.forEach { st ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(st.key, color = Astra.Text, fontSize = 14.sp, style = Score, modifier = Modifier.width(64.dp))
                        Column(Modifier.weight(1f)) {
                            BrushBar((st.value / 100f).coerceAtMost(1f), Astra.Ink, height = 7.dp)
                            Text(st.about, color = Astra.Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                        }
                        Text("${st.value}", color = Astra.Text, fontSize = 22.sp, style = Score, modifier = Modifier.padding(start = 14.dp))
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Label("Today's XP", Modifier.weight(1f))
                Text("+${s.todayXp}", color = Astra.Signal, fontSize = 14.sp, style = Numbers)
            }
            Card(Modifier.padding(top = 8.dp)) {
                if (s.todayLines.isEmpty()) Hint("Nothing yet. Every minute of study, every habit and a good night's sleep earns XP.")
                s.todayLines.forEach { (what, xp) ->
                    Row(Modifier.padding(vertical = 4.dp)) {
                        Text(what, color = Astra.Text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text("+$xp", color = Astra.Muted, fontSize = 14.sp, style = Numbers)
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            Label("How XP is earned")
            Card(Modifier.padding(top = 8.dp)) {
                listOf(
                    "1 min of study" to "1", "1 min of shift" to "½", "Each habit" to "20", "A day without a zero" to "25",
                    "Rest day" to "10", "Sleep 7 to 9½ h" to "30", "Memorable note" to "10", "All daily quests" to "${Level.QUEST_BONUS}",
                ).forEach { (a, b) ->
                    Row(Modifier.padding(vertical = 3.dp)) {
                        Text(a, color = Astra.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text("$b XP", color = Astra.Muted, fontSize = 13.sp, style = Numbers)
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            Label("Ranks")
            Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 24.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Level.ranks.forEach { r ->
                    val reached = s.level >= r.from
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.alpha(if (reached) 1f else 0.35f)) {
                        RankSeal(r, 40.dp, tilt = 0f)
                        Text("LV ${r.from}", color = Astra.Muted, fontSize = 10.sp, style = Numbers, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
    }
}

/** Shows the level-up screen when the level has gone up since it was last seen. */
@Composable
fun LevelUpWatcher(repo: Repository, data: AppData) {
    val s = remember(data) { Level.state(data) }
    if (s.level > data.seenLevel) {
        LevelUpScreen(from = data.seenLevel, s = s) { repo.setSeenLevel(s.level) }
    }
}

@Composable
private fun LevelUpScreen(from: Int, s: LevelState, onDone: () -> Unit) {
    val first = from == 0
    val rankUp = !first && Level.rankOf(from) != s.rank
    val burst = remember { Animatable(0f) }
    val title = remember { Animatable(0f) }
    val count = remember { Animatable(if (first) 1f else from.toFloat()) }
    val seal = remember { Animatable(0f) }
    val rest = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        burst.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        title.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        count.animateTo(s.level.toFloat(), tween((300 + (s.level - count.value.toInt()) * 25).coerceAtMost(1800), easing = FastOutSlowInEasing))
        seal.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 300f))
        rest.animateTo(1f, tween(500))
    }
    val inf = rememberInfiniteTransition(label = "lv")
    val spin by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(24_000, easing = LinearEasing)), label = "spin")
    val glow by inf.animateFloat(0.4f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "glow")

    Dialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false)) {
        Box(Modifier.fillMaxSize().background(Astra.Bg), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2, size.height * 0.42f)
                val b = burst.value
                // A ring bursting outwards, then a slow turning ring of marks.
                drawCircle(Astra.Signal.copy(alpha = (1 - b) * 0.8f), size.minDimension * 0.15f + b * size.minDimension * 0.55f, c, style = Stroke(10f * (1 - b) + 1f))
                val r = size.minDimension * 0.36f
                for (i in 0 until 72) {
                    val a = Math.toRadians(i * 5.0 + spin)
                    val len = if (i % 6 == 0) 22f else 9f
                    drawLine(
                        Astra.Line.copy(alpha = b), Offset(c.x + cos(a).toFloat() * r, c.y + sin(a).toFloat() * r),
                        Offset(c.x + cos(a).toFloat() * (r + len), c.y + sin(a).toFloat() * (r + len)), strokeWidth = 3f,
                    )
                }
                drawCircle(Astra.Signal.copy(alpha = 0.08f * glow * b), r * 0.95f, c)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 28.dp)) {
                Text(
                    if (first) "STATUS UNLOCKED" else if (rankUp) "RANK UP" else "LEVEL UP",
                    color = Astra.Signal, fontSize = 30.sp, style = Score,
                    letterSpacing = (4 + 20 * (1 - title.value)).sp,
                    modifier = Modifier.alpha(title.value),
                )
                Text(
                    "${count.value.roundToInt()}", color = Astra.Text, fontSize = 120.sp, lineHeight = 124.sp, style = Score,
                    modifier = Modifier.alpha(title.value).scale(0.8f + 0.2f * title.value),
                )
                Box(Modifier.scale(1.8f - 0.8f * seal.value).alpha(seal.value.coerceIn(0f, 1f))) { RankSeal(s.rank, 72.dp, tilt = -10f + 4f * seal.value) }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.alpha(rest.value)) {
                    Text("Rank ${s.rank.letter} · ${s.rank.title}", color = Astra.Text, fontSize = 18.sp, fontFamily = Serif, modifier = Modifier.padding(top = 14.dp))
                    Text(
                        if (first) "Every habit, hour and good night you've logged so far has been counted."
                        else "${s.levelSize - s.intoLevel} XP to level ${s.level + 1}.",
                        color = Astra.Muted, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 6.dp),
                    )
                    Spacer(Modifier.height(28.dp))
                    Box(
                        Modifier.width(200.dp).height(52.dp).clip(RoundedCornerShape(12.dp)).background(Astra.Text).clickable(onClick = onDone),
                        contentAlignment = Alignment.Center,
                    ) { Text("Continue", color = Astra.Bg, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
