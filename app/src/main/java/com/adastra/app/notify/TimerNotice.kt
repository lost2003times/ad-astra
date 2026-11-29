package com.adastra.app.notify

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.adastra.app.AdAstraApp
import com.adastra.app.MainActivity
import com.adastra.app.R
import com.adastra.app.data.RunningTimer
import com.adastra.app.data.KIND_BREAK
import com.adastra.app.data.KIND_STUDY
import com.adastra.app.data.fmtDuration

/**
 * The study focus timer: for a set length the phone goes into Do Not Disturb, then sound comes back.
 * Whatever time actually ran is logged when it ends, finished or ended early.
 */
object Focus {
    const val ACTION_END = "com.adastra.app.FOCUS_END"     // the timer ran out
    const val ACTION_STOP = "com.adastra.app.FOCUS_STOP"   // ended early from the notification

    fun hasDndAccess(ctx: Context) = ctx.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted

    fun dndSettingsIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Starts a new study block, or a stand-alone break, of [minutes]. */
    fun start(ctx: Context, minutes: Int, kind: String = KIND_STUDY, lunch: Boolean = false) =
        begin(ctx, minutes * 60_000L, kind, planned = minutes, breaks = 0, studyLeft = null, lunch = lunch)

    const val LUNCH_MIN = 30

    /**
     * The break you've earned, from how long you've studied since the last one (or since starting):
     * under 45 min gets 5, under 2 h gets 10, 2 h or more gets 15.
     */
    fun breakLength(studiedMin: Long): Int = when {
        studiedMin < 45 -> 5
        studiedMin < 120 -> 10
        else -> 15
    }

    private fun plannedOf(t: RunningTimer): Int =
        t.planned.takeIf { it > 0 } ?: (((t.end ?: t.start) - t.start) / 60_000).toInt()

    /** The break the running study block would get now, in minutes. Each resume starts a new timer, so start is the last break. */
    fun nextBreak(t: RunningTimer, now: Long = System.currentTimeMillis()): Int =
        breakLength(((now - t.start) / 60_000).coerceAtLeast(0))

    /** Pauses the study block for a break; the study timer picks up where it left off afterwards. */
    fun takeBreak(ctx: Context, lunch: Boolean = false) {
        val app = ctx.applicationContext as AdAstraApp
        val t = app.repo.data.value.timer ?: return
        val stop = t.end ?: return
        if (t.kind != KIND_STUDY) return
        val left = (stop - System.currentTimeMillis()).coerceAtLeast(0)
        val mins = if (lunch) LUNCH_MIN else nextBreak(t)
        end(ctx, completed = false)              // logs the study so far, sound back on
        if (left < 60_000) return                // under a minute left: nothing to come back to
        begin(ctx, mins * 60_000L, KIND_BREAK, plannedOf(t), t.breaks + 1, studyLeft = left, lunch = lunch)
    }

    private fun begin(ctx: Context, ms: Long, kind: String, planned: Int, breaks: Int, studyLeft: Long?, lunch: Boolean = false) {
        val app = ctx.applicationContext as AdAstraApp
        if (app.repo.data.value.timer != null) end(ctx, completed = false, resume = false)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        var prev = 0
        // Only study goes quiet; a break keeps sound on.
        if (kind == KIND_STUDY && hasDndAccess(ctx)) {
            prev = nm.currentInterruptionFilter
            // Priority-only follows your own Do Not Disturb exceptions (alarms, starred contacts).
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        }
        val t = app.repo.startFocus(ms, prev, kind, planned, breaks, studyLeft, lunch)
        scheduleEnd(ctx, t.end ?: return)
    }

    /**
     * Ends the focus block: sound back on, the alarm cancelled, the block recorded. A break taken
     * mid-study hands back to the study timer (unless [resume] is false), whether it ran out or not.
     */
    fun end(ctx: Context, completed: Boolean, resume: Boolean = true) {
        val app = ctx.applicationContext as AdAstraApp
        val t = app.repo.data.value.timer ?: return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (hasDndAccess(ctx) && t.prevFilter > 0 &&
            nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY
        ) nm.setInterruptionFilter(t.prevFilter)
        ctx.getSystemService(AlarmManager::class.java).cancel(endIntent(ctx))
        val minutes = app.repo.endFocus()
        if (completed) buzz(ctx)
        val left = t.studyLeft
        val back = resume && t.kind == KIND_BREAK && left != null && left >= 60_000
        if (completed && minutes > 0) notifyDone(ctx, t, minutes, back)
        if (back && left != null) begin(ctx, left, KIND_STUDY, t.planned, t.breaks, studyLeft = null)
    }

    /** A vibration only, no sound: made for libraries. Uses the alarm usage so silent mode doesn't swallow it. */
    fun buzz(ctx: Context) {
        val v: Vibrator = if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(VibratorManager::class.java).defaultVibrator
        else @Suppress("DEPRECATION") ctx.getSystemService(Vibrator::class.java)
        if (!v.hasVibrator()) return
        val effect = VibrationEffect.createWaveform(longArrayOf(0, 350, 180, 350, 180, 700), -1)
        if (Build.VERSION.SDK_INT >= 33) v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        else @Suppress("DEPRECATION") v.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
    }

    /** After a restart: finish a block that ran out while the phone was off, or re-arm its alarm. */
    fun resume(ctx: Context) {
        val t = (ctx.applicationContext as AdAstraApp).repo.data.value.timer ?: return
        val end = t.end ?: return
        if (end <= System.currentTimeMillis()) end(ctx, completed = true) else scheduleEnd(ctx, end)
    }

    private fun endIntent(ctx: Context) = PendingIntent.getBroadcast(
        ctx, 7, Intent(ctx, FocusReceiver::class.java).setAction(ACTION_END),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    @SuppressLint("MissingPermission")
    private fun scheduleEnd(ctx: Context, at: Long) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = endIntent(ctx)
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    @SuppressLint("MissingPermission")
    private fun notifyDone(ctx: Context, t: RunningTimer, minutes: Int, back: Boolean) {
        val nm = NotificationManagerCompat.from(ctx)
        if (!nm.areNotificationsEnabled()) return
        if (t.kind == KIND_BREAK) {
            nm.notify(
                22,
                NotificationCompat.Builder(ctx, TimerNotice.CHANNEL_DONE)
                    .setSmallIcon(R.drawable.ic_star)
                    .setContentTitle(if (t.lunch) "Lunch is over" else "Break's over")
                    .setContentText(
                        if (back) "${minutes} min done. Study timer is running again: ${fmtLeft(t.studyLeft ?: 0)} to go."
                        else "${minutes} min done. Back to it.",
                    )
                    .setContentIntent(TimerNotice.openHours(ctx))
                    .setAutoCancel(true)
                    .build(),
            )
            return
        }
        nm.notify(
            22,
            NotificationCompat.Builder(ctx, TimerNotice.CHANNEL_DONE)
                .setSmallIcon(R.drawable.ic_star)
                .setContentTitle("Study block done: ${fmtDuration(minutes / 60f)}")
                .setContentText("Logged to Study. Do Not Disturb is off.")
                .setContentIntent(TimerNotice.openHours(ctx))
                .setAutoCancel(true)
                .build(),
        )
    }
}

/** The ongoing countdown notification while a focus block runs. */
object TimerNotice {
    private const val CHANNEL = "timer"
    const val CHANNEL_DONE = "focus_done_quiet"   // no sound: the app vibrates itself
    private const val ID = 21

    fun createChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Study timer", NotificationManager.IMPORTANCE_LOW).apply {
            description = "The countdown while a study block runs"
            setShowBadge(false)
        })
        nm.deleteNotificationChannel("focus_done")   // the old one, which made a sound
        nm.createNotificationChannel(NotificationChannel(CHANNEL_DONE, "Timer done", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "When a study block or break ends. Silent: the phone vibrates instead"
            setSound(null, null)
            enableVibration(false)
            // Must be allowed through Do Not Disturb so the end is never missed.
            setBypassDnd(true)
        })
    }

    fun openHours(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 5,
        Intent(ctx, MainActivity::class.java)
            .putExtra(NewsAlarm.EXTRA_OPEN_TAB, "Hours")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    @SuppressLint("MissingPermission")
    fun sync(ctx: Context, timer: RunningTimer?) {
        val nm = NotificationManagerCompat.from(ctx)
        if (timer?.end == null) { nm.cancel(ID); return }
        if (!nm.areNotificationsEnabled()) return
        val stop = PendingIntent.getBroadcast(
            ctx, 6, Intent(ctx, FocusReceiver::class.java).setAction(Focus.ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_star)
            .setContentTitle(if (timer.kind != KIND_BREAK) "Studying · phone on Do Not Disturb" else if (timer.lunch) "Lunch break" else "On a break")
            .setContentText(
                when {
                    timer.kind != KIND_BREAK -> "The phone vibrates when the timer ends."
                    timer.studyLeft != null -> "Study picks up again after: ${fmtLeft(timer.studyLeft)} to go."
                    else -> "The phone vibrates when it's over."
                },
            )
            .setWhen(timer.end)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setShowWhen(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openHours(ctx))
            .addAction(0, if (timer.kind == KIND_BREAK && timer.studyLeft != null) "Back to study" else "End now", stop)
            .build()
        nm.notify(ID, n)
    }
}

/** "1 h 05" or "47 min". */
fun fmtLeft(ms: Long): String {
    val m = ((ms + 59_999) / 60_000).toInt()
    return if (m >= 60) "%d h %02d".format(m / 60, m % 60) else "$m min"
}

class FocusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Focus.ACTION_END -> Focus.end(context, completed = true)
            Focus.ACTION_STOP -> Focus.end(context, completed = false)
        }
    }
}
