package com.adastra.app.ui

import androidx.compose.foundation.layout.Arrangement
import kotlinx.coroutines.launch
import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.filled.Delete
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.adastra.app.data.Habit
import com.adastra.app.data.Repository
import com.adastra.app.notify.NewsAlarm
import com.adastra.app.notify.Reminder
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun SettingsScreen(repo: Repository) {
    val data by repo.data.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val s = data.settings
    var name by remember { mutableStateOf(s.name) }
    var editing by remember { mutableStateOf<Habit?>(null) }
    var adding by remember { mutableStateOf(false) }
    var hiding by remember { mutableStateOf<Habit?>(null) }
    var deleting by remember { mutableStateOf<Habit?>(null) }
    var history by remember { mutableStateOf<Habit?>(null) }
    val active = data.habits.filter { !it.archived }
    val archived = data.habits.filter { it.archived }
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun reschedule() = Reminder.schedule(ctx, repo.data.value.settings)
    var exportNote by remember { mutableStateOf<String?>(null) }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        ctx.contentResolver.takePersistableUriPermission(
            uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
        repo.updateSettings { it.copy(progressUri = uri.toString()) }
        val ok = com.adastra.app.notify.ProgressExport.write(ctx, repo.data.value)
        exportNote = if (ok) "Written. It updates by itself from now on." else "Couldn't write to that file. Try choosing it again."
    }

    // Walking: Health Connect access, and a sync that ticks Exercise on days with enough steps.
    val walkScope = androidx.compose.runtime.rememberCoroutineScope()
    var walkOn by remember { mutableStateOf<Boolean?>(null) }
    var walkNote by remember { mutableStateOf<String?>(null) }
    var walkBg by remember { mutableStateOf(true) }
    fun walkSync() = walkScope.launch {
        walkNote = "Reading steps…"
        val n = com.adastra.app.health.Walking.sync(ctx, repo)
        walkOn = n != null
        walkNote = when (n) {
            null -> null
            0 -> "Up to date. Nothing new to tick."
            1 -> "Ticked Exercise on 1 day."
            else -> "Ticked Exercise on $n days."
        }
    }
    val askWalk = rememberLauncherForActivityResult(
        androidx.health.connect.client.PermissionController.createRequestPermissionResultContract(),
    ) { granted ->
        walkScope.launch { walkBg = com.adastra.app.health.Walking.background(ctx) }
        if (granted.isNotEmpty()) walkSync() else walkScope.launch { walkOn = com.adastra.app.health.Walking.connected(ctx) }
    }
    androidx.compose.runtime.LaunchedEffect(walkOn) {
        walkOn = com.adastra.app.health.Walking.connected(ctx)
        walkBg = com.adastra.app.health.Walking.background(ctx)
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)) {
        item { ScreenTitle("Setup", null) }
        item {
            Section("Name") {
                OutlinedTextField(
                    value = name,
                    onValueChange = { v -> name = v; repo.updateSettings { it.copy(name = v.trim()) } },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                )
            }
        }
        item {
            Section("Evening reminder") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Hint("If nothing is logged by this time, you get one of your own lines as a reminder.", Modifier.weight(1f))
                    Switch(
                        checked = s.reminderOn,
                        onCheckedChange = { on ->
                            repo.updateSettings { it.copy(reminderOn = on) }
                            reschedule()
                            if (on && Build.VERSION.SDK_INT >= 33) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = Astra.Ink, uncheckedTrackColor = Astra.Bg),
                    )
                }
                if (s.reminderOn) {
                    val time = LocalTime.of(s.reminderHour, s.reminderMinute).format(DateTimeFormatter.ofPattern("h:mm a"))
                    TextButton(onClick = {
                        TimePickerDialog(ctx, { _, h, m ->
                            repo.updateSettings { it.copy(reminderHour = h, reminderMinute = m) }
                            reschedule()
                        }, s.reminderHour, s.reminderMinute, false).show()
                    }) { Text("Remind me at $time", color = Astra.Ink, fontSize = 15.sp) }
                }
            }
        }
        item {
            Section("Morning security news") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Hint("Each morning the app gathers the top cyber security stories and notifies you with the biggest one.", Modifier.weight(1f))
                    Switch(
                        checked = s.newsOn,
                        onCheckedChange = { on ->
                            repo.updateSettings { it.copy(newsOn = on) }
                            NewsAlarm.schedule(ctx, repo.data.value.settings)
                            if (on && Build.VERSION.SDK_INT >= 33) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = Astra.Ink, uncheckedTrackColor = Astra.Bg),
                    )
                }
                if (s.newsOn) {
                    val time = LocalTime.of(s.newsHour, s.newsMinute).format(DateTimeFormatter.ofPattern("h:mm a"))
                    TextButton(onClick = {
                        TimePickerDialog(ctx, { _, h, m ->
                            repo.updateSettings { it.copy(newsHour = h, newsMinute = m) }
                            NewsAlarm.schedule(ctx, repo.data.value.settings)
                        }, s.newsHour, s.newsMinute, false).show()
                    }) { Text("Deliver at $time", color = Astra.Ink, fontSize = 15.sp) }
                }
            }
        }
        item {
            Section("Walking") {
                val hasHc = remember { com.adastra.app.health.Walking.available(ctx) }
                val goal = s.walkGoal
                if (!hasHc) {
                    Hint("Health Connect isn't set up on this phone, so steps can't be read yet.")
                } else {
                    Hint(
                        if (walkOn == true) "Steps come from Health Connect. Exercise is ticked by itself on any day you walk ${"%,d".format(goal)} steps or more."
                        else "Read your daily steps from Health Connect (Samsung Health shares there, and your Fitbit will too) and tick Exercise on days you walked enough.",
                    )
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (g in listOf(6000, 8000, 10000, 12000)) {
                            GlassChip("${g / 1000}k", goal == g) {
                                repo.updateSettings { it.copy(walkGoal = g) }
                                if (walkOn == true) walkSync()
                            }
                        }
                    }
                    Row(Modifier.padding(top = 12.dp)) {
                        if (walkOn == true && !walkBg) GlassButton("Let it sync while closed", Modifier.weight(1f), primary = true) {
                            askWalk.launch(com.adastra.app.health.Walking.PERMISSIONS)
                        }
                        else if (walkOn == true) GlassButton("Sync steps now", Modifier.weight(1f)) { walkSync() }
                        else GlassButton("Connect Health Connect", Modifier.weight(1f), primary = true) {
                            askWalk.launch(com.adastra.app.health.Walking.PERMISSIONS)
                        }
                    }
                    walkNote?.let { Hint(it, Modifier.padding(top = 8.dp)) }
                }
            }
        }
        item {
            Section("Habits", trailing = "${active.size}") {
                Hint("Tap a habit to see every day you ticked it. Hide keeps its history; delete removes it for good.")
                TextButton(onClick = { adding = true }) { Text("Add a habit", color = Astra.Ink, fontSize = 15.sp) }
                active.forEachIndexed { i, h ->
            HorizontalDivider(color = Astra.Line.copy(alpha = 0.6f))
            Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(h.name, color = Astra.Text, fontSize = 16.sp, modifier = Modifier.weight(1f).clickable { history = h })
                IconButton(onClick = { repo.moveHabit(h.id, -1) }, enabled = i > 0) {
                    Icon(Icons.Filled.KeyboardArrowUp, "Move up", tint = if (i > 0) Astra.Muted else Astra.Line)
                }
                IconButton(onClick = { repo.moveHabit(h.id, 1) }, enabled = i < active.lastIndex) {
                    Icon(Icons.Filled.KeyboardArrowDown, "Move down", tint = if (i < active.lastIndex) Astra.Muted else Astra.Line)
                }
                IconButton(onClick = { editing = h }) { Icon(Icons.Filled.Edit, "Rename", tint = Astra.Muted) }
                IconButton(onClick = { hiding = h }) { Icon(Icons.Filled.Close, "Hide", tint = Astra.Muted) }
                IconButton(onClick = { deleting = h }) { Icon(Icons.Filled.Delete, "Delete", tint = Astra.Muted) }
            }
                }
            }
        }
        if (archived.isNotEmpty()) item {
            Section("Hidden habits") {
            archived.forEach { h ->
                Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(h.name, color = Astra.Muted, fontSize = 15.sp, modifier = Modifier.weight(1f).clickable { history = h })
                    TextButton(onClick = { repo.setArchived(h.id, false) }) { Text("Restore", color = Astra.Ink) }
                    IconButton(onClick = { deleting = h }) { Icon(Icons.Filled.Delete, "Delete", tint = Astra.Muted) }
                }
            }
            }
        }
        item {
            Section("Progress file") {
                Hint(
                    "A summary of your plan ticks and hours, kept in a file in your Google Drive (in the picker: ☰, then Drive) so your goals can be " +
                        "updated from the PC without plugging the phone in. The open week's study stays hidden in it.",
                )
                val on = s.progressUri != null
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (on) "Choose another file" else "Choose a file",
                        color = Astra.Signal, fontSize = 15.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        modifier = Modifier.clickable { pickFile.launch("ad-astra-progress.md") }.padding(vertical = 6.dp),
                    )
                    if (on) {
                        Spacer(Modifier.padding(start = 20.dp))
                        Text(
                            "Write now", color = Astra.Text, fontSize = 15.sp,
                            modifier = Modifier.clickable {
                                exportNote = if (com.adastra.app.notify.ProgressExport.write(ctx, repo.data.value)) "Written." else "Couldn't write. Choose the file again."
                            }.padding(vertical = 6.dp),
                        )
                        Spacer(Modifier.padding(start = 20.dp))
                        Text(
                            "Stop", color = Astra.Muted, fontSize = 15.sp,
                            modifier = Modifier.clickable {
                                repo.updateSettings { it.copy(progressUri = null) }
                                exportNote = "Stopped. The file stays where it is."
                            }.padding(vertical = 6.dp),
                        )
                    }
                }
                exportNote?.let { Hint(it, Modifier.padding(top = 4.dp)) }
                // Only a Drive file reaches the PC. Anything else (Downloads, phone storage) stays on the phone.
                if (on && s.progressUri?.contains("com.google.android.apps.docs") != true) Text(
                    "This file is on the phone only, so the PC can't read it. Tap Choose another file, then in the picker tap ☰ and pick Drive.",
                    color = Astra.Signal, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        item {
            Section("About") {
                Text("Ad astra per aspera: to the stars through difficulties.", color = Astra.Text, fontFamily = Serif, fontSize = 16.sp)
                Hint("Your data is stored only on this phone, apart from the progress file if you turn it on.", Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (adding || editing != null) {
        val h = editing
        var habitName by remember(h) { mutableStateOf(h?.name ?: "") }
        AlertDialog(
            onDismissRequest = { adding = false; editing = null },
            title = { Text(if (h == null) "Add a habit" else "Rename habit") },
            text = {
                OutlinedTextField(habitName, { habitName = it }, label = { Text("Name") }, colors = fieldColors(), shape = FieldShape, singleLine = true)
            },
            confirmButton = {
                TextButton(enabled = habitName.isNotBlank(), onClick = {
                    if (h == null) repo.addHabit(habitName.trim(), "") else repo.editHabit(h.id, habitName.trim(), h.emoji)
                    adding = false; editing = null
                }) { Text(if (h == null) "Add" else "Save") }
            },
            dismissButton = { TextButton(onClick = { adding = false; editing = null }) { Text("Cancel") } },
        )
    }

    history?.let { h -> HabitHistory(repo, h) { history = null } }

    deleting?.let { h ->
        val ticks = data.days.values.count { h.id in it.done }
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete ${h.name}?") },
            text = { Text("This removes the habit and its $ticks ${if (ticks == 1) "tick" else "ticks"} from every day. It can't be undone. To keep the history, hide it instead.") },
            confirmButton = { TextButton(onClick = { repo.deleteHabit(h.id); deleting = null }) { Text("Delete", color = Astra.Signal) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Keep") } },
        )
    }

    hiding?.let { h ->
        AlertDialog(
            onDismissRequest = { hiding = null },
            title = { Text("Hide ${h.name}?") },
            text = { Text("It disappears from Today and the grid. Its history is kept, and you can restore it here.") },
            confirmButton = { TextButton(onClick = { repo.setArchived(h.id, true); hiding = null }) { Text("Hide") } },
            dismissButton = { TextButton(onClick = { hiding = null }) { Text("Keep") } },
        )
    }
}

