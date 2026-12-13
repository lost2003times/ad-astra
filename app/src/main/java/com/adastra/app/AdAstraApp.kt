package com.adastra.app

import android.app.Application
import com.adastra.app.data.Repository
import com.adastra.app.news.NewsRepository
import com.adastra.app.notify.NewsAlarm
import com.adastra.app.notify.Reminder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.File

class AdAstraApp : Application() {
    lateinit var repo: Repository
        private set
    lateinit var news: NewsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repo = Repository(File(filesDir, "adastra.json"))
        news = NewsRepository(File(filesDir, "news.json"))
        Reminder.createChannel(this)
        NewsAlarm.createChannel(this)
        // The study timer is gone: drop its notification channels.
        getSystemService(android.app.NotificationManager::class.java).apply {
            listOf("timer", "focus_done", "focus_done_quiet").forEach { deleteNotificationChannel(it) }
        }
        com.adastra.app.notify.WeeklyReport.createChannel(this)
        com.adastra.app.notify.SleepNotice.createChannel(this)
        com.adastra.app.notify.WorkNotice.createChannels(this)
        // Keep the progress file current: a few seconds after any change, off the main thread.
        @OptIn(kotlinx.coroutines.FlowPreview::class)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            repo.data.debounce(5_000).collect { d ->
                if (d.settings.progressUri != null) com.adastra.app.notify.ProgressExport.write(this@AdAstraApp, d)
            }
        }
        com.adastra.app.notify.Work.resume(this)
        CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
            repo.data.map { Triple(it.workingSince, it.workBreak, it.workPausedAt != null) }.distinctUntilChanged()
                .collect { (since, br, paused) -> com.adastra.app.notify.WorkNotice.sync(this@AdAstraApp, since, br, paused) }
        }
        CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
            repo.data.map { it.sleepingSince }.distinctUntilChanged().collect { com.adastra.app.notify.SleepNotice.sync(this@AdAstraApp, it) }
        }
    }
}
