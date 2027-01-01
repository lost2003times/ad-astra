package com.adastra.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.background
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.adastra.app.data.Repository
import com.adastra.app.notify.Reminder
import com.adastra.app.ui.Astra
import com.adastra.app.ui.AstraTheme
import androidx.activity.compose.BackHandler
import com.adastra.app.ui.DayPagesScreen
import com.adastra.app.ui.GridScreen
import com.adastra.app.ui.PageTurner
import com.adastra.app.ui.SettingsScreen
import com.adastra.app.ui.NewsScreen
import com.adastra.app.news.NewsRepository
import com.adastra.app.notify.NewsAlarm
import android.content.Intent
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.ui.unit.dp
import com.adastra.app.ui.TodayScreen
import com.adastra.app.ui.WeekScreen
import com.adastra.app.ui.WordsScreen
import com.adastra.app.ui.HoursScreen
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Lock
import com.adastra.app.ui.PlanScreen
import java.time.LocalDate
import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope

class MainActivity : ComponentActivity() {
    /** A tab a notification asked to open (consumed once shown). */
    private val openTab = mutableStateOf<String?>(null)

    /** Leaving the app: write the progress file now, so a quick swipe-away doesn't lose the last change. */
    override fun onStop() {
        super.onStop()
        val ctx = applicationContext
        Thread { com.adastra.app.notify.ProgressExport.write(ctx) }.start()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openTab.value = intent.getStringExtra(NewsAlarm.EXTRA_OPEN_TAB)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        val app = application as AdAstraApp
        val repo = app.repo
        Reminder.schedule(this, repo.data.value.settings)
        NewsAlarm.schedule(this, repo.data.value.settings)
        com.adastra.app.health.WalkAlarm.schedule(this)
        com.adastra.app.notify.WeeklyReport.schedule(this)
        openTab.value = intent?.getStringExtra(NewsAlarm.EXTRA_OPEN_TAB)
        setContent { AstraTheme { AppRoot(repo, app.news, openTab.value) { openTab.value = null } } }
    }
}

enum class Tab(val label: String, val icon: ImageVector) {
    Today("Today", Icons.Filled.CheckCircle),
    Plan("Plan", Icons.Filled.Lock),
    Hours("Hours", Icons.Filled.Star),
    News("News", Icons.Filled.Notifications),
    Grid("Grid", Icons.Filled.DateRange),
    Week("Week", Icons.AutoMirrored.Filled.List),
    Words("Words", Icons.Filled.Create),
    Setup("Setup", Icons.Filled.Settings),
}

@Composable
fun AppRoot(repo: Repository, news: NewsRepository, requestedTab: String?, onTabOpened: () -> Unit) {
    val pager = androidx.compose.foundation.pager.rememberPagerState { Tab.entries.size }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(requestedTab) {
        Tab.entries.firstOrNull { it.name == requestedTab }?.let { pager.scrollToPage(it.ordinal) }
        if (requestedTab != null) onTabOpened()
    }
    // A past day opened from the Grid as a read-only page (null = none open).
    var openDay by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(enabled = openDay != null) { openDay = null }
    val ctx = LocalContext.current

    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    // Each time the app comes to the front, pick up new steps and tick Exercise where they're enough.
    val appCtx = androidx.compose.ui.platform.LocalContext.current
    val walkScope = androidx.compose.runtime.rememberCoroutineScope()
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        walkScope.launch { runCatching { com.adastra.app.health.Walking.sync(appCtx, repo) } }
        onPauseOrDispose { }
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && repo.data.value.settings.reminderOn &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    Box(Modifier.fillMaxSize().background(Astra.Bg)) {
        com.adastra.app.ui.AtmosphereBackground()
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                com.adastra.app.ui.StretchTabBar(pager, Tab.entries.map { it.label to it.icon }) { i ->
                    openDay = null
                    scope.launch {
                        pager.animateScrollToPage(
                            i, animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.9f, stiffness = 260f),
                        )
                    }
                }
            },
        ) { pad ->
            Box(Modifier.padding(pad).consumeWindowInsets(pad).imePadding()) {
                val day = openDay
                if (day != null) {
                    DayPagesScreen(repo, LocalDate.parse(day)) { openDay = null }
                } else {
                    com.adastra.app.ui.SwipePages(pager) { page ->
                        when (Tab.entries[page]) {
                            Tab.Today -> TodayScreen(repo)
                            Tab.Plan -> PlanScreen(repo)
                            Tab.Hours -> HoursScreen(repo)
                            Tab.News -> NewsScreen(news)
                            Tab.Grid -> GridScreen(repo) { openDay = it.toString() }
                            Tab.Week -> WeekScreen(repo)
                            Tab.Words -> WordsScreen(repo)
                            Tab.Setup -> SettingsScreen(repo)
                        }
                    }
                }
            }
        }
    }
}
