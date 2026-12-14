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
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.adastra.app.AdAstraApp
import com.adastra.app.MainActivity
import com.adastra.app.R
import com.adastra.app.data.WorkBreak

/**
 * Work mode, behind the Plan tab's work button. While you work the phone is on Do Not Disturb;
 * a break turns sound back on, then ends with a vibration only (made for a library) and work
 * picks up again. No clock is shown for the work itself: the hours are logged and stay hidden.
 */
object Work {
    const val ACTION_BREAK_END = "com.adastra.app.WORK_BREAK_END"
    const val ACTION_BREAK = "com.adastra.app.WORK_BREAK"
    const val ACTION_LUNCH = "com.adastra.app.WORK_LUNCH"
    const val ACTION_BACK = "com.adastra.app.WORK_BACK"
    const val ACTION_STOP = "com.adastra.app.WORK_STOP"
    const val LUNCH_MIN = 30

    /** The break you've earned from the time worked since the last one: under 45 min gets 5, under 2 h gets 10, more gets 15. */
    fun breakLength(workedMin: Long): Int = when {
        workedMin < 45 -> 5
        workedMin < 120 -> 10
        else -> 15
    }

    private fun repo(ctx: Context) = (ctx.applicationContext as AdAstraApp).repo

    fun hasDndAccess(ctx: Context) = ctx.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted

    fun dndSettingsIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    // Work has its own Do Not Disturb mode, "Ad Astra: working", switched on and off by the app.
    // Since Android 15 (and Samsung's Modes) an app can't reliably flip the phone's main Do Not Disturb,
    // but it can run its own mode. It never touches a Do Not Disturb you turned on yourself.
    private const val RULE_URI = "adastra://work"
    private const val PREFS = "work"

    /** The id of the app's own Do Not Disturb mode, created the first time it's needed. */
    private fun ruleId(ctx: Context): String? {
        if (Build.VERSION.SDK_INT < 29 || !hasDndAccess(ctx)) return null
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getString("rule", null)?.let { id -> if (nm.getAutomaticZenRule(id) != null) return id }
        return try {
            val rule = android.app.AutomaticZenRule(
                "Ad Astra: working", null, android.content.ComponentName(ctx, MainActivity::class.java),
                android.net.Uri.parse(RULE_URI), null, NotificationManager.INTERRUPTION_FILTER_PRIORITY, true,
            )
            nm.addAutomaticZenRule(rule).also { prefs.edit().putString("rule", it).apply() }
        } catch (_: Exception) {
            null
        }
    }

    private fun setRule(ctx: Context, on: Boolean): Boolean {
        val id = ruleId(ctx) ?: return false
        return try {
            val state = if (on) android.service.notification.Condition.STATE_TRUE else android.service.notification.Condition.STATE_FALSE
            ctx.getSystemService(NotificationManager::class.java).setAutomaticZenRuleState(
                id, android.service.notification.Condition(android.net.Uri.parse(RULE_URI), if (on) "Working" else "Not working", state),
            )
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Turns work's Do Not Disturb on. Returns true if it's on. */
    private fun quiet(ctx: Context): Boolean {
        if (!hasDndAccess(ctx)) return false
        if (Build.VERSION.SDK_INT >= 29) return setRule(ctx, true)
        // Older Android: flip the main setting, only if it was off.
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) return false
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        return true
    }

    /** Turns work's Do Not Disturb off again. A Do Not Disturb you turned on yourself stays on. */
    private fun loud(ctx: Context) {
        if (!hasDndAccess(ctx)) return
        if (Build.VERSION.SDK_INT >= 29) { setRule(ctx, false); return }
        if (!repo(ctx).data.value.workQuieted) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY) {
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        }
    }

    fun start(ctx: Context) {
        repo(ctx).startWork(quiet(ctx))
        WorkWatch.start(ctx)
    }

    /** Ends work, break or not: sound back on, the work so far logged. Returns the minutes logged. */
    fun stop(ctx: Context): Int {
        cancelAlarm(ctx)
        loud(ctx)
        val m = repo(ctx).stopWork()
        WorkWatch.stop(ctx)
        return m
    }

    fun takeBreak(ctx: Context, lunch: Boolean) {
        val d = repo(ctx).data.value
        val since = d.workStretchFrom ?: d.workingSince ?: return
        if (d.workingSince == null) return
        val mins = if (lunch) LUNCH_MIN else breakLength((System.currentTimeMillis() - since) / 60_000)
        loud(ctx)
        val b = repo(ctx).startWorkBreak(mins, lunch) ?: return
        scheduleAlarm(ctx, b.end)
    }

    /** Ends the break and starts work again, quiet. [buzz] when it ran out, so you notice without a sound. */
    fun endBreak(ctx: Context, buzz: Boolean) {
        val b = repo(ctx).data.value.workBreak ?: return
        cancelAlarm(ctx)
        repo(ctx).endWorkBreak(quiet(ctx))
        if (buzz) {
            buzz(ctx)
            WorkNotice.breakOver(ctx, b)
        }
    }

    /** Back in the app: if Do Not Disturb access was just granted while working, go quiet now. */
    fun refresh(ctx: Context) {
        val d = repo(ctx).data.value
        val working = (d.workingSince != null || d.workPausedAt != null) && d.workBreak == null
        if (!working) return
        // Android 10+: make sure work's own mode is on (safe to repeat). Older: only if work hasn't turned it on yet.
        if ((Build.VERSION.SDK_INT >= 29 || !d.workQuieted) && quiet(ctx)) { if (!d.workQuieted) repo(ctx).setWorkQuieted(true) }
    }

    /** After the app restarts: finish a break that ran out meanwhile, or re-arm its alarm. */
    fun resume(ctx: Context) {
        val d = repo(ctx).data.value
        if (d.workingSince != null || d.workBreak != null || d.workPausedAt != null) WorkWatch.start(ctx)
        val b = d.workBreak ?: return
        if (b.end <= System.currentTimeMillis()) endBreak(ctx, buzz = true) else scheduleAlarm(ctx, b.end)
    }

    /** A vibration only, no sound. Uses the alarm usage so silent mode and Do Not Disturb don't swallow it. */
    private fun buzz(ctx: Context) {
        val v: Vibrator = if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(VibratorManager::class.java).defaultVibrator
        else @Suppress("DEPRECATION") ctx.getSystemService(Vibrator::class.java)
        if (!v.hasVibrator()) return
        val effect = VibrationEffect.createWaveform(longArrayOf(0, 350, 180, 350, 180, 700), -1)
        if (Build.VERSION.SDK_INT >= 33) v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        else @Suppress("DEPRECATION") v.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
    }

    private fun alarmIntent(ctx: Context) = PendingIntent.getBroadcast(
        ctx, 31, Intent(ctx, WorkReceiver::class.java).setAction(ACTION_BREAK_END),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun cancelAlarm(ctx: Context) = ctx.getSystemService(AlarmManager::class.java).cancel(alarmIntent(ctx))

    @SuppressLint("MissingPermission")
    private fun scheduleAlarm(ctx: Context, at: Long) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = alarmIntent(ctx)
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }
}

/** The ongoing notification while working or on a break, with the break buttons on it. */
object WorkNotice {
    private const val CHANNEL = "work"
    private const val CHANNEL_DONE = "work_break_over"   // silent: the app vibrates itself
    private const val ID = 41
    private const val ID_DONE = 42

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Working", NotificationManager.IMPORTANCE_LOW).apply {
            description = "While the work button is on: break and stop buttons"
            setShowBadge(false)
        })
        nm.createNotificationChannel(NotificationChannel(CHANNEL_DONE, "Break over", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "When a break ends. Silent: the phone vibrates instead"
            setSound(null, null)
            enableVibration(false)
            setBypassDnd(true)
        })
    }

    private fun openPlan(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 32,
        Intent(ctx, MainActivity::class.java)
            .putExtra(NewsAlarm.EXTRA_OPEN_TAB, "Plan")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun action(ctx: Context, code: Int, act: String) = PendingIntent.getBroadcast(
        ctx, code, Intent(ctx, WorkReceiver::class.java).setAction(act),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    const val NOTICE_ID = ID

    @SuppressLint("MissingPermission")
    fun sync(ctx: Context, since: Long?, br: WorkBreak?, paused: Boolean) {
        val nm = NotificationManagerCompat.from(ctx)
        if (since == null && br == null && !paused) { nm.cancel(ID); return }
        if (!nm.areNotificationsEnabled()) return
        nm.notify(ID, build(ctx, br, paused))
    }

    fun build(ctx: Context, br: WorkBreak?, paused: Boolean): android.app.Notification {
        val b = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_star)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPlan(ctx))
        if (br != null) {
            b.setContentTitle(if (br.lunch) "Lunch break" else "On a break")
                .setContentText("The phone vibrates when it's over, then work picks up again.")
                .setWhen(br.end).setUsesChronometer(true).setChronometerCountDown(true).setShowWhen(true)
                .addAction(0, "Back to work", action(ctx, 33, Work.ACTION_BACK))
                .addAction(0, "Stop", action(ctx, 34, Work.ACTION_STOP))
        } else if (paused) {
            b.setContentTitle("Work paused: Instagram is open")
                .setContentText("Close Instagram and work picks up again.")
                .setShowWhen(false)
                .addAction(0, "Stop", action(ctx, 34, Work.ACTION_STOP))
        } else {
            b.setContentTitle("Working")
                .setContentText("Take a break when you need one.")
                .setShowWhen(false)
                .addAction(0, "Break", action(ctx, 35, Work.ACTION_BREAK))
                .addAction(0, "Lunch", action(ctx, 36, Work.ACTION_LUNCH))
                .addAction(0, "Stop", action(ctx, 34, Work.ACTION_STOP))
        }
        return b.build()
    }

    @SuppressLint("MissingPermission")
    fun breakOver(ctx: Context, br: WorkBreak) {
        val nm = NotificationManagerCompat.from(ctx)
        if (!nm.areNotificationsEnabled()) return
        nm.notify(
            ID_DONE,
            NotificationCompat.Builder(ctx, CHANNEL_DONE)
                .setSmallIcon(R.drawable.ic_star)
                .setContentTitle(if (br.lunch) "Lunch is over" else "Break's over")
                .setContentText("Back to work.")
                .setContentIntent(openPlan(ctx))
                .setAutoCancel(true)
                .setTimeoutAfter(10 * 60_000L)
                .build(),
        )
    }
}

class WorkReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Work.ACTION_BREAK_END -> Work.endBreak(context, buzz = true)
            Work.ACTION_BACK -> Work.endBreak(context, buzz = false)
            Work.ACTION_BREAK -> Work.takeBreak(context, lunch = false)
            Work.ACTION_LUNCH -> Work.takeBreak(context, lunch = true)
            Work.ACTION_STOP -> Work.stop(context)
        }
    }
}
