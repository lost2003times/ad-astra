package com.adastra.app.notify

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.adastra.app.AdAstraApp
import com.adastra.app.MainActivity
import com.adastra.app.R
import com.adastra.app.data.fmtDuration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** While the sleep tracker runs: a quiet notification with "I'm awake", so waking up is one tap. */
object SleepNotice {
    private const val CHANNEL = "sleep"
    private const val ID = 40
    const val ACTION_WAKE = "com.adastra.app.WAKE"

    fun createChannel(ctx: Context) {
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Sleep tracker", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shown while you're asleep, with a button for when you wake up"
                setShowBadge(false)
            },
        )
    }

    @SuppressLint("MissingPermission")
    fun sync(ctx: Context, since: Long?) {
        val nm = NotificationManagerCompat.from(ctx)
        if (since == null) { nm.cancel(ID); return }
        if (!nm.areNotificationsEnabled()) return
        val wake = PendingIntent.getBroadcast(
            ctx, 12, Intent(ctx, SleepReceiver::class.java).setAction(ACTION_WAKE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val open = PendingIntent.getActivity(
            ctx, 13, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val at = Instant.ofEpochMilli(since).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("h:mm a"))
        nm.notify(
            ID,
            NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_star)
                .setContentTitle("Asleep since $at")
                .setContentText("Tap \"I'm awake\" when you get up.")
                .setWhen(since).setUsesChronometer(true).setShowWhen(true)
                .setOngoing(true).setSilent(true)
                .setContentIntent(open)
                .addAction(0, "I'm awake", wake)
                .build(),
        )
    }

    @SuppressLint("MissingPermission")
    fun wake(ctx: Context) {
        val hours = (ctx.applicationContext as AdAstraApp).repo.wakeUp() ?: return
        val nm = NotificationManagerCompat.from(ctx)
        if (!nm.areNotificationsEnabled()) return
        nm.notify(
            41,
            NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_star)
                .setContentTitle("Good morning. You slept ${fmtDuration(hours)}.")
                .setContentText("Logged to today.")
                .setTimeoutAfter(60_000)
                .setAutoCancel(true)
                .build(),
        )
    }
}

class SleepReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == SleepNotice.ACTION_WAKE) SleepNotice.wake(context)
    }
}
