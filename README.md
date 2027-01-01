# Ad Astra

*Ad astra per aspera: to the stars through difficulties.*

Ad Astra is a personal Android app for staying consistent without burning out. It started as a paper notebook with a daily one-line journal, a habit grid and a hand-drawn sleep chart. The app keeps that system and adds a weekly review.

The rule is simple: **never a zero day.** You don't have to do everything. One habit, or a planned rest day, keeps the streak alive. Each day is compared with the day before it, never with a perfect day.

## Screenshots

<p>
  <img src="docs/screenshots/today.png" width="24%" alt="Today: streak, level, this week and hours">
  <img src="docs/screenshots/page.png" width="24%" alt="The day's page: habit grid, sleep and caffeine">
  <img src="docs/screenshots/drink.png" width="24%" alt="Adding a drink">
</p>
<p>
  <img src="docs/screenshots/week.png" width="24%" alt="Weekly report card">
  <img src="docs/screenshots/status.png" width="24%" alt="Level and stats">
  <img src="docs/screenshots/grid.png" width="24%" alt="Month grid and sleep chart">
  <img src="docs/screenshots/levelup.png" width="24%" alt="Level-up screen">
</p>

*Screenshots use made-up demo data.*

## Install

You need an Android phone running Android 8.0 or newer. There's no iPhone version.

1. On the phone, open the [latest release](https://github.com/lost2003times/ad-astra/releases/latest) and download `AdAstra.apk`.
2. Open the downloaded file. Android asks to allow installs from your browser or Files app the first time: allow it, go back, and tap **Install**.
3. If Play Protect warns that it doesn't recognise the app, tap **More details**, then **Install anyway**. It warns because the app isn't from the Play Store.
4. Open Ad Astra. A fresh install starts clean: a few sample habits, no history. Add, rename or delete habits in **Setup**.

The app asks for a few permissions as you use it. All of them are optional:

| Permission | Asked when | What it's for |
| --- | --- | --- |
| Notifications | First launch | The evening reminder, the sleep tracker and the Monday report card |
| Usage access | Hours tab, "Allow" button | Phone-use numbers in the advice and report card (the same data Digital Wellbeing uses), and pausing work while Instagram is on screen. Nothing leaves the phone |
| Do Not Disturb access | Plan tab, under the work button | Turning Do Not Disturb on while you work and off when you stop |
| A file in Google Drive | Setup, "Progress file" | Optional: a summary of plan ticks and hours you can read from a computer. Picked once through Android's file picker |

**Updating:** install a newer `AdAstra.apk` over the old one. Your data stays.

**Keep your data safe:** everything is stored only on the phone. Uninstalling the app, clearing its storage or resetting the phone deletes it.

**"App not installed" when updating:** Android only accepts an update signed with the same key as the version already installed. If yours came from somewhere else (for example you built it yourself), uninstall it first. That deletes its data.

## Features

| Tab | What it does |
| --- | --- |
| **Today** | The evening check-in. Tick habits, mark a rest day, log last night's sleep and write one line about the day. Shows your streak of days without a zero, how today compares with yesterday, and one of your own lines. Only today can be edited. |
| **Plan** | The 52-week AppSec plan as islands (30 Nov 2026 to 5 Dec 2027), in four phases: finish the MSc, build and ship, the AI edge and BSCP, proof and the offer. The tasks follow what Irish AppSec job postings ask for most: web and API bugs (the PortSwigger labs, towards BSCP), threat modelling, secure code review, Python security tools, OAuth/JWT, LLM security, CI scanning, Terraform and Kubernetes. Each week runs Monday to Sunday and is due Sunday at 11 PM: no clock times, no reminders. Every task you finish raises its share of a dot island, from the middle out; tick every task and a star rises over it. Tasks still owed from earlier weeks stay on screen. Built not to burn you out: about 20 h a week is a target, not a contract, no week has more than 4 tasks of its own, every 8th week is a catch-up week, and after a week over 25 h the coach line tells you to ease off. Raise all 13 islands in a phase for a small crown, all 52 for the big one. A card on Today shows the week's island. |
| **Work mode** | The work button on the Plan tab: tap Start when you sit down, tap again when you're done. There's no clock for the work itself. It puts the phone on Do Not Disturb (and turns it off again, unless you'd turned it on yourself). Break gives 5, 10 or 15 min depending on how long you've worked since the last one, and Lunch gives 30 min; a break turns sound back on, ends with a vibration only (made for a library), and work picks up again by itself. While you work, Instagram on screen pauses the work log, and leaving it (another app, home or screen off) starts it again, using the exact times it opened and closed. Break, Lunch and Stop are also on a notification. Study logged this way stays hidden on every tab (Today, Hours, Week, day pages and the Monday report) until the week closes on Sunday at 11 PM; the Hours tab puts a dot on the days you studied. |
| **Hours** | The 1,000-hours-a-year study goal, with 20 h of study and 20 h of shifts a week (all adjustable, including the day the year starts). Hours are logged with the work button, or on Today: tapping Study or Shift asks how many. Shows the year against an even pace, this week, the last 8 weeks, and your phone use from the same data Digital Wellbeing uses (time per app, unlocks, phone use by hour and late at night), with plain advice: what is working, where the time goes, and what each day needs from here. |
| **News** | The morning's top 5 cyber security stories from BleepingComputer, The Hacker News, SecurityWeek, Krebs on Security, Dark Reading, The Record and Help Net Security. Stories rank higher when several outlets cover them, when they're recent, and when they mention actively exploited bugs, zero-days or breaches. Tap a story to read it on the site. A notification with the top story arrives each morning (8:00 AM by default). |
| **Grid** | A month at a glance, laid out like the notebook. Days run down the rows, habits run across the columns (with vertical labels), and sleep hours sit in the last column. Above it is the month's sleep curve. Tap a day to read it as a page, then swipe to turn to the next or previous day. Past days are read-only unless you hold the lock on a day page, which unlocks that one day for editing. |
| **Level** | A level system on Today. Study and shift minutes, habits, steps, days without a zero, good sleep and a memorable note earn XP, worked out from your whole history. Daily caps (12 h of study, 16 h of study and shifts, 15,000 steps) keep one odd day from skewing it, and study in a hidden week earns its XP once the week unlocks. Levels climb ranks E, D, C, B, A and S, with five stats (Mind, Body, Will, Rest, Work) and a level-up screen. Unit tests in `app/src/test` (run `run-tests.ps1`). |
| **Walking** | Daily steps from Health Connect (Samsung Health or the phone now, a Fitbit later), read every two hours even with the app closed. Exercise ticks itself on days at the step goal (8,000 by default, set in Setup). |
| **Sleep and caffeine** | Press Going to sleep at night and I'm awake in the morning (also from the notification) and the night logs itself; times can be fixed by hand. Caffeine: Coffee is a normal cup of milk coffee; Monster and Red Bull ask for the can size (250, 300, 350 or 500 ml); the milligrams are filled in, with the day against 400 mg and an estimate of what is still in you at bedtime. Both feed the weekly report card. |
| **Week** | The weekly review, opening with a report card: a grade out of 100 (study and shift against goal, days studied, sleep), the main numbers against last week, work blocks and breaks, insights including phone use, and what to improve. Every Monday at 9 AM a notification brings last week's card. Then it shows days without a zero, a 7-day row of squares, check-ins, average sleep and rest days. Then "What went well" comes first, then "What to work on", then each habit's 7 days compared with last week. You also set one focus for next week, which appears on Today. |
| **Words** | Your mantras and saved journal lines. They appear on Today and in the evening reminder. |
| **Setup** | Your name, the reminder time, and your habits: add, rename, reorder or hide them. Hidden habits keep their history; deleting a habit removes it and its ticks. Tap a habit here (or its name in the Grid, or hold it on Today) to see every day you ticked it as a grid. Optionally, pick a progress file in Google Drive: the app keeps a Markdown summary in it (each plan week's tasks and ticks, what's owed, study and shift hours per week) so your goals can be updated from a computer without plugging the phone in. It's rewritten a couple of seconds after any change, when you leave the app, and on Monday morning. The open week's study stays hidden in it too. Setup warns if the file you picked isn't in Drive. |

**Evening reminder.** If nothing is logged by the set time (9:30 PM by default), you get a notification with one of your own lines. It doesn't nag, and it doesn't show red marks.

**Look.** Black page, parchment ink and seal red: big scoreboard numbers, brush-stroke progress bars, and a red stamp for every day this week that wasn't a zero. Today is filled in like the notebook grid, with habit names written sideways and the last few days above today's row. Switching tabs or days turns a page.

**Fair stats.** Days before you started using the app don't count as zeros. Today only counts once you log something. A day runs from 4 AM to 4 AM, so a check-in after midnight still counts for the day you just finished.

## Privacy

All your data lives in one JSON file in the app's private storage on the phone (`files/adastra.json`). There's no account and no analytics. Screen-time numbers, and which app is on screen while you work, are read on the phone through Android's usage access, which you switch on yourself, and are never stored or sent anywhere. The only network access is downloading the public news feeds listed above, directly from each site; nothing about you is sent. If you turn on the progress file, a summary of your plan ticks and study and shift hours (nothing else: no sleep, habits, words or phone use) is written to the file you picked in your own Google Drive. This repository contains only the app's code, not anyone's tracking data.

## Tech

- Kotlin 2.0, Jetpack Compose (Material 3), single activity
- kotlinx.serialization for the JSON store, with a `StateFlow` repository
- `AlarmManager` for the evening reminder and the end of a break, and a boot receiver that reschedules after a restart
- A small foreground service while work mode is on, reading app-switch events from `UsageStatsManager` every 2 s
- The Storage Access Framework for the progress file (any document provider; Google Drive in practice)
- Min SDK 26 (Android 8.0), target SDK 35
- Android Gradle Plugin 8.7, Gradle 8.11 (wrapper included), JDK 17

## Project layout

```
app/src/main/java/com/adastra/app/
  AdAstraApp.kt          Application: creates the repository and notification channel
  MainActivity.kt        Bottom navigation and the eight tabs
  data/Models.kt         Habit, DayEntry, Word, Settings, AppData and the defaults
  data/Repository.kt     Loads and saves the JSON file; every edit goes through here
  data/Stats.kt          Streaks, weekly numbers and the weekly review text
  data/Plan.kt           The 52-week plan, its phases and rules, and which study is hidden
  notify/Work.kt         Work mode: Do Not Disturb, breaks, the notification
  notify/WorkWatch.kt    The service that pauses work while Instagram is on screen
  notify/ProgressExport.kt  The progress file written to Google Drive
  notify/Reminder.kt     Evening reminder scheduling, alarm and boot receivers
  ui/Theme.kt            Colors, type and shared pieces (glass Section, BigNumber, GlassCircle, StatusPill)
  ui/Atmosphere.kt       The Low orbit background: Earth from orbit, sun moving with the time of day
  ui/PageTurn.kt         The page-turn animation
  ui/DayPagesScreen.kt   Read-only pages for past days
  news/News.kt           Feed reader, story ranking and the saved briefing
  notify/NewsAlarm.kt    Morning news fetch and notification
  data/Hours.kt          Study and shift totals, pace and weekly numbers
  data/Report.kt         The weekly report card: grade, insights and what to improve
  usage/Usage.kt         Screen time per app from UsageStatsManager
  usage/Advice.kt        The rules that turn the numbers into advice
  ui/HabitHistory.kt     The per-habit grid of ticked days
  ui/*Screen.kt          One file per tab
```

## Building

### With Android Studio

Open the folder, let it sync, then run the `app` configuration on a device or emulator.

### From the command line (Windows)

`build-apk.ps1` expects the toolchain under `L:\Android` (JDK 17 in `jdk17`, Android SDK in `sdk`, with platform 35 and build-tools 35). Edit the paths at the top of the script if yours are somewhere else.

```bat
build-apk.cmd
```

The APK is written to `app\build\outputs\apk\debug\app-debug.apk`.

`local.properties` (which holds `sdk.dir`) isn't committed, so create it on a new machine:

```properties
sdk.dir=C\:\\path\\to\\Android\\sdk
```

### Installing on a phone

Turn on USB debugging, connect the phone, then run:

```bat
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

Or use `install-phone.ps1`, which also works without the cable:

```powershell
.\install-phone.ps1 -Build   # build, then install over the cable, Wi-Fi or the phone's hotspot
.\install-phone.ps1 -Arm     # with the cable in: allow installs over the network until the phone restarts
```

It finds the phone in this order: already connected; Wireless debugging on the same Wi-Fi (paired once with `adb pair`); or, when the computer is on the phone's hotspot, the phone as the computer's gateway on port 5555 (after `-Arm`).

Updating the app keeps your data, but uninstalling it deletes the data.
