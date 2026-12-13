package com.adastra.app.notify

import android.content.Context
import android.net.Uri
import com.adastra.app.AdAstraApp
import com.adastra.app.data.AppData
import com.adastra.app.data.KIND_SHIFT
import com.adastra.app.data.KIND_STUDY
import com.adastra.app.data.Plan
import com.adastra.app.data.appToday
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Writes a plain progress summary (plan ticks and hours) to a file the user picked once, usually in
 * Google Drive, so the goals file can be updated from the PC without plugging the phone in.
 * Only plan and hours data go in it. The open week's study stays hidden, as everywhere else.
 */
object ProgressExport {
    private val day = DateTimeFormatter.ofPattern("EEE d MMM")
    private val stamp = DateTimeFormatter.ofPattern("EEE d MMM yyyy, HH:mm")

    fun text(raw: AppData, now: LocalDateTime = LocalDateTime.now()): String {
        val d = Plan.withoutHiddenStudy(raw)
        val today = appToday()
        val current = Plan.weekOf(today)
        val hidden = Plan.hiddenFrom()
        val sb = StringBuilder()
        sb.appendLine("# Ad Astra progress")
        sb.appendLine()
        sb.appendLine("Written by the app: ${now.format(stamp)}")
        val cw = Plan.week(current)
        sb.appendLine("Current plan week: $current (${cw.start.format(day)} – ${cw.end.format(day)}), due ${cw.end.format(day)}, 11 PM")
        val mode = when {
            raw.workBreak != null -> "on a break"
            raw.workPausedAt != null -> "paused (Instagram)"
            raw.workingSince != null -> "working"
            else -> "off"
        }
        sb.appendLine("Work mode: $mode")
        if (hidden != null) sb.appendLine("Study since ${hidden.format(day)} is hidden until ${hidden.plusDays(6).format(day)}, 11 PM, so it's not in the hours below.")

        sb.appendLine()
        sb.appendLine("## Plan weeks")
        for (n in 1..minOf(current + 1, Plan.WEEKS)) {
            val w = Plan.week(n)
            sb.appendLine()
            sb.appendLine("### Week $n · ${w.start.format(day)} – ${w.end.format(day)} · ${Plan.done(raw, w)}/${w.tasks.size} done" +
                if (w.catchUp) " · catch-up week" else "")
            for (t in w.tasks) sb.appendLine("- [${if (t.id in raw.planDone) "x" else " "}] ${t.text} (${t.id})")
        }

        val owed = Plan.owed(raw, current)
        sb.appendLine()
        sb.appendLine("## Owed from earlier weeks (${owed.size})")
        if (owed.isEmpty()) sb.appendLine("Nothing owed.")
        for ((w, t) in owed) sb.appendLine("- Week ${w.n}: ${t.text}")

        sb.appendLine()
        sb.appendLine("## Hours by calendar week (Mon–Sun)")
        sb.appendLine()
        sb.appendLine("| Week of | Study | Shift | Study days |")
        sb.appendLine("|---|---|---|---|")
        var mon = Plan.START
        while (!mon.isAfter(today)) {
            val sun = mon.plusDays(6)
            val inWeek = d.sessions.filter { it.date >= mon.toString() && it.date <= sun.toString() }
            val study = inWeek.filter { it.kind == KIND_STUDY }
            val shift = inWeek.filter { it.kind == KIND_SHIFT }.sumOf { it.minutes }
            val open = hidden != null && !mon.isBefore(hidden)
            sb.appendLine(
                "| ${mon.format(day)} | ${if (open) "hidden" else h(study.sumOf { it.minutes })} | ${h(shift)} | " +
                    "${if (open) "hidden" else study.map { it.date }.distinct().size} |",
            )
            mon = mon.plusWeeks(1)
        }

        sb.appendLine()
        sb.appendLine("## Ticked task ids")
        sb.appendLine(raw.planDone.sorted().joinToString(", ").ifEmpty { "none" })
        return sb.toString()
    }

    private fun h(min: Int) = "%.1f h".format(min / 60f)

    /** Writes the summary to the chosen file. Returns false if there's no file or it can't be written. */
    fun write(ctx: Context, d: AppData = (ctx.applicationContext as AdAstraApp).repo.data.value): Boolean {
        val uri = d.settings.progressUri?.let(Uri::parse) ?: return false
        val bytes = text(d).toByteArray()
        return try {
            val out = try { ctx.contentResolver.openOutputStream(uri, "wt") } catch (_: Exception) { null }
                ?: ctx.contentResolver.openOutputStream(uri, "w")
            out?.use { it.write(bytes) } != null
        } catch (_: Exception) {
            false
        }
    }
}
