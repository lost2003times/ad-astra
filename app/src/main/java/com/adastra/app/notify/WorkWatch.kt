package com.adastra.app.notify

import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.adastra.app.AdAstraApp
import com.adastra.app.usage.PhoneUsage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Runs only while work mode is on. Every couple of seconds it reads the phone's app-switch events
 * (usage access, nothing leaves the phone) and pauses work while Instagram is on screen, then
 * starts it again when Instagram leaves the screen. It uses the events' own times, so the logged
 * work stops and starts exactly when Instagram opened and closed. Instagram left open in the
 * background doesn't count: only on screen does.
 */
class WorkWatch : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var running = false
    private var front: String? = null        // the app on screen, as far as the events tell
    private var frontAt = 0L
    private var checked = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val d = repo().data.value
        val n = WorkNotice.build(this, d.workBreak, d.workPausedAt != null)
        try {
            ServiceCompat.startForeground(
                this, WorkNotice.NOTICE_ID, n,
                if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0,
            )
        } catch (e: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!running) {
            running = true
            scope.launch { watch() }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun repo() = (applicationContext as AdAstraApp).repo

    private suspend fun watch() {
        val usm = getSystemService(UsageStatsManager::class.java)
        // Learn what's on screen now from the last few minutes of events.
        checked = System.currentTimeMillis() - 10 * 60_000L
        while (scope.isActive) {
            val d = repo().data.value
            val on = d.workingSince != null || d.workBreak != null || d.workPausedAt != null
            if (!on) { stopSelf(); return }
            if (PhoneUsage.hasAccess(this)) {
                val now = System.currentTimeMillis()
                read(usm, checked, now)
                checked = now
                val insta = front in INSTAGRAM
                when {
                    // A break isn't work, so Instagram is fine then.
                    d.workBreak != null -> {}
                    insta && d.workingSince != null -> repo().pauseWork(frontAt)
                    !insta && d.workPausedAt != null -> repo().resumeWork(if (frontAt > 0) frontAt else now)
                }
            }
            delay(2_000)
        }
    }

    /** Walks the app-switch events in [from, to), keeping track of which app is on screen. */
    private fun read(usm: UsageStatsManager, from: Long, to: Long) {
        val events = usm.queryEvents(from, to)
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            when (e.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> { front = e.packageName; frontAt = e.timeStamp }
                UsageEvents.Event.ACTIVITY_PAUSED -> if (e.packageName == front) { front = null; frontAt = e.timeStamp }
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> { front = null; frontAt = e.timeStamp }
            }
        }
    }

    companion object {
        val INSTAGRAM = setOf("com.instagram.android", "com.instagram.lite")

        fun start(ctx: Context) {
            try {
                ContextCompat.startForegroundService(ctx, Intent(ctx, WorkWatch::class.java))
            } catch (_: Exception) {
                // Android can refuse from the background; the app starts it again when opened.
            }
        }

        fun stop(ctx: Context) = ctx.stopService(Intent(ctx, WorkWatch::class.java))
    }
}
