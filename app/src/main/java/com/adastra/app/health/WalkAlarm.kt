package com.adastra.app.health

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.adastra.app.AdAstraApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Reads new steps every couple of hours, app open or not, so Exercise ticks itself. */
object WalkAlarm {
    private const val EVERY = 2 * 60 * 60 * 1000L

    fun schedule(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(
            ctx, 41, Intent(ctx, WalkReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        am.cancel(pi)
        // Inexact: the phone may batch it with other wake-ups to save battery.
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + EVERY, pi)
    }
}

class WalkReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext as AdAstraApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(25_000) { runCatching { Walking.sync(context, app.repo) } }
            } finally {
                WalkAlarm.schedule(context)
                pending.finish()
            }
        }
    }
}
