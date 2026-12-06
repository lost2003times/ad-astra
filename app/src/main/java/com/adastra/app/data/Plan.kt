package com.adastra.app.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** A 13-week stretch of the AppSec year, ending at a gate that has to be passed before the next one. */
data class PlanPhase(val name: String, val weeks: IntRange, val dates: String, val gate: String)

data class PlanTask(val id: String, val text: String)

/** A plan week runs Sunday to Saturday and is due Saturday at 11 PM (week 1 runs Thu 3 Dec to Sat 12 Dec). */
data class PlanWeek(val n: Int, val start: LocalDate, val end: LocalDate, val catchUp: Boolean, val tasks: List<PlanTask>)

/** Shipped = every task ticked. */
enum class WeekStatus { SHIPPED, OWED, NOW, AHEAD }

/**
 * The AppSec year: 52 weeks from Thursday 3 Dec 2026 to Saturday 4 Dec 2027. Weeks run Sunday to Saturday;
 * the first one is long, from Thursday 3 Dec to Saturday 12 Dec.
 * Tasks are fixed text; what's ticked lives in [AppData.planDone].
 * Task ids are "w<week>.<index>", so don't reorder a week's tasks once people have ticked them.
 */
object Plan {
    val START: LocalDate = LocalDate.of(2026, 12, 3)
    /** Sunday that week 2 starts on; every later week starts 7 days after the one before. */
    val WEEK2: LocalDate = LocalDate.of(2026, 12, 13)
    const val WEEKS = 52

    val phases = listOf(
        PlanPhase(
            "Break it and fix it", 1..13, "3 Dec – 6 Mar",
            "Core labs written up with fixes, a Semgrep rule, a code review report, Stamp 1G applied for, one OWASP Dublin meetup",
        ),
        PlanPhase(
            "Certify and ship", 14..26, "7 Mar – 5 Jun",
            "BSCP sat, Flagship A public, a threat model, CV and profiles ready by 5 June, applications already going out",
        ),
        PlanPhase(
            "The AI edge", 27..39, "6 Jun – 4 Sep",
            "Flagship B public with real accuracy numbers, talk proposed, about 60 applications sent",
        ),
        PlanPhase(
            "Proof and the offer", 40..52, "5 Sep – 4 Dec",
            "A real-world finding or upstream PR, a talk, 3 mock interviews, an offer or final rounds",
        ),
    )

    private val catchUp = setOf(4, 12, 20, 28, 36, 44, 52)

    private val interviewMode = listOf(
        "Company-specific prep for every live interview process",
        "One PortSwigger lab a day, 7 this week",
    )

    private val tasks: Map<Int, List<String>> = mapOf(
        1 to listOf(
            "Practicum: cover sheet added and submitted",
            "SQL injection labs (Apprentice + Practitioner)",
            "Root cause + fix added to all 18 SQL injection write-ups",
            "Public write-up repo live on GitHub",
            "Semgrep on OWASP Juice Shop: 10 findings triaged, true or false positive",
            "10 Irish AppSec postings read, every skill listed",
            "OWASP Dublin LinkedIn group joined",
        ),
        2 to listOf(
            "Authentication labs",
            "Path traversal labs",
            "First exploit script: Python + requests automates one authentication lab",
        ),
        3 to listOf(
            "OS command injection labs",
            "Business logic labs",
            "Flashcard deck started: cause, sign and fix for every vuln",
        ),
        4 to listOf(
            "Every carry-over cleared",
            "Write-up repo README written",
        ),
        5 to listOf(
            "Information disclosure labs",
            "Access control labs",
            "First custom Semgrep rule: an injection or IDOR pattern in Flask code",
        ),
        6 to listOf(
            "File upload labs",
            "Race conditions labs",
            "A Node/Express app run locally, one request traced through it",
        ),
        7 to listOf(
            "SSRF labs",
            "XXE labs",
            "Code review report: one module of a real Flask or Express project",
        ),
        8 to listOf(
            "NoSQL injection labs",
            "API testing labs",
            "Juice Shop and crAPI running locally in Docker",
        ),
        9 to listOf(
            "Web cache deception labs",
            "Your 10 hardest server-side labs redone from scratch, no notes",
            "Stamp 1G application started",
        ),
        10 to listOf(
            "Cross-site scripting labs, all of them",
        ),
        11 to listOf(
            "CSRF labs",
            "CORS labs",
            "Clickjacking labs",
        ),
        12 to listOf(
            "Every carry-over cleared",
        ),
        13 to listOf(
            "DOM-based vulnerability labs",
            "WebSockets labs",
            "Python course: fundamentals through APIs finished",
            "At least one OWASP Dublin meetup attended",
            "Phase 1 self-check: one page on what you can now do without notes",
        ),
        14 to listOf(
            "Insecure deserialization labs",
            "Server-side template injection labs",
        ),
        15 to listOf(
            "JWT labs",
            "OAuth authentication labs",
            "OAuth/OIDC login flow diagram, with where each attack hits",
        ),
        16 to listOf(
            "HTTP Host header labs",
            "Web cache poisoning labs",
        ),
        17 to listOf(
            "HTTP request smuggling labs, all week",
        ),
        18 to listOf(
            "Prototype pollution labs",
            "GraphQL API labs",
        ),
        19 to listOf(
            "Flagship A: GitHub Actions running Semgrep, gitleaks and a dependency scan on a vulnerable app",
            "Build fails on high findings",
        ),
        20 to listOf(
            "Every carry-over cleared",
            "3 PortSwigger mystery labs, done cold",
        ),
        21 to listOf(
            "Juice Shop threat model: data-flow diagram, STRIDE table, top 5 risks with fixes",
            "5 messages to Dublin security people asking for a 15-minute chat",
        ),
        22 to listOf(
            "Burp Suite Pro bought, BSCP exam booked",
            "Practice exam 1, with a written post-mortem",
            "5 Java findings with fixes from OWASP WebGoat",
        ),
        23 to listOf(
            "Practice exam 2",
            "3 weakest topics drilled until each lab falls in under 20 minutes",
        ),
        24 to listOf(
            "BSCP exam sat",
        ),
        25 to listOf(
            "Flagship A finished: README and screenshots",
            "Blog post: what the pipeline caught",
        ),
        26 to listOf(
            "Python course: scraping, Flask, databases and authentication finished",
            "CV rewritten for AppSec",
            "LinkedIn headline and About rewritten",
            "GitHub profile: top 4 repos pinned",
            "Portfolio site updated with the new findings",
        ),
        27 to listOf(
            "Web LLM attacks labs",
            "OWASP Top 10 for LLM Applications: a paragraph per risk in your words",
        ),
        28 to listOf(
            "Every carry-over cleared",
            "Application tracker reviewed",
        ),
        29 to listOf(
            "Flagship B design doc: LLM triage of Semgrep findings",
            "Threat model of the tool itself: prompt injection, leaking code",
        ),
        30 to listOf(
            "Flagship B build: findings in, model verdicts and draft fixes out",
        ),
        31 to listOf(
            "Flagship B scored against your hand-labelled findings",
            "Real accuracy published, even if it's bad",
        ),
        32 to listOf(
            "Flagship B hardened, README and demo video, public",
        ),
        33 to listOf(
            "Lakera's Gandalf: every level",
            "Write-up: securing an LLM feature in a web app",
        ),
        34 to listOf(
            "Code review: 3 open-source repos, a findings report for each",
        ),
        35 to listOf(
            "Talk proposal sent to the OWASP Dublin chapter leaders",
            "30 common AppSec interview questions answered in writing",
        ),
        36 to listOf(
            "Every carry-over cleared",
        ),
        37 to listOf(
            "Small app deployed behind AWS WAF with Cognito login, free tier",
            "What each control blocks, documented",
        ),
        38 to listOf(
            "Mock interview 1 recorded: 5 vulns and their fixes, out loud",
            "Weak answers rewritten",
        ),
        39 to listOf(
            "10 more referral messages to security engineers in Dublin",
            "Phase 3 self-check",
        ),
        40 to listOf(
            "Bug bounty programme picked (Intigriti or YesWeHack), rules and scope read",
            "Attack surface mapped, one testing session logged, strictly in scope",
        ),
        41 to listOf(
            "2 more bounty sessions, or one privately reported vuln from an open-source code review",
        ),
        42 to listOf(
            "Applied to every Irish cyber graduate scheme for 2028 starts (they close by late October)",
        ),
        43 to listOf(
            "OWASP Dublin talk given, or published as a recorded walkthrough + blog post",
        ),
        44 to listOf(
            "Every carry-over cleared",
        ),
        45 to listOf(
            "Upstream PR: a Semgrep community rule or an open-source security fix",
        ),
        46 to listOf(
            "Mock interview 2: live 45-minute code review, timed and recorded",
        ),
        47 to listOf(
            "Mock interview 3: a threat-modelling exercise, out loud",
        ),
        48 to listOf(
            "Portfolio refreshed: bounty or disclosure, talk, PR",
            "CV updated",
        ),
        49 to interviewMode,
        50 to interviewMode,
        51 to interviewMode,
        52 to listOf(
            "Every carry-over cleared",
            "Year review written: what landed, what didn't, the plan for 2028",
        ),
    )

    /**
     * Standing tasks added on top of a week's own list. Applications run every week from Week 14;
     * the machine, the post and the coding problem skip catch-up weeks.
     */
    private fun standing(n: Int): List<String> {
        val off = n in catchUp
        return listOfNotNull(
            when (n) {
                in 14..26 -> "2 targeted applications sent and logged (pentest, security testing, new-grad security engineer, AppSec)"
                in 27..51 -> "5 targeted applications sent and logged, each with a tuned CV"
                else -> null
            },
            if (n in 14..51 && n % 2 == 0 && !off) "One Hack The Box or TryHackMe machine (the Active Directory path counts)" else null,
            if (n in 15..51 && n % 2 == 1 && !off) "LinkedIn post: one write-up or project, in your own words" else null,
            if (n in 27..51 && !off) "One timed practical coding problem in Python" else null,
        )
    }

    val weeks: List<PlanWeek> = (1..WEEKS).map { n ->
        val start = if (n == 1) START else WEEK2.plusWeeks((n - 2).toLong())
        PlanWeek(
            n = n,
            start = start,
            end = if (n == 1) WEEK2.minusDays(1) else start.plusDays(6),
            catchUp = n in catchUp,
            tasks = (tasks[n].orEmpty() + standing(n)).mapIndexed { i, t -> PlanTask("w$n.$i", t) },
        )
    }

    fun week(n: Int): PlanWeek = weeks[n.coerceIn(1, WEEKS) - 1]

    /** The plan week a day falls in (1 before the start, 52 after the end). */
    fun weekOf(date: LocalDate): Int =
        if (date.isBefore(WEEK2)) 1 else (ChronoUnit.DAYS.between(WEEK2, date) / 7 + 2).toInt().coerceIn(1, WEEKS)

    /**
     * Study logged in the plan week that's still open stays hidden everywhere until the week closes,
     * Saturday at 11 PM. Returns the first hidden day, or null when nothing is hidden.
     * The first week also covers the days of that calendar week before the plan began (from Mon 30 Nov),
     * so a week's study never shows half-hidden.
     */
    fun hiddenFrom(now: LocalDateTime = LocalDateTime.now()): LocalDate? {
        val day = now.toLocalDate()
        if (day.isBefore(START)) return null
        val w = week(weekOf(day))
        if (!now.isBefore(w.end.atTime(23, 0))) return null
        return if (w.n == 1) START.with(java.time.DayOfWeek.MONDAY) else w.start
    }

    /** When the hidden hours unlock, for the note on screens that hide them. */
    fun unlocksOn(): LocalDate? = hiddenFrom()?.let { week(weekOf(it)).end }

    fun isHidden(date: LocalDate, from: LocalDate? = hiddenFrom()): Boolean = from != null && !date.isBefore(from)

    /** The data with the hidden study sessions left out, for screens that show hours. Shifts stay. */
    fun withoutHiddenStudy(d: AppData): AppData {
        val from = hiddenFrom()?.toString() ?: return d
        return d.copy(sessions = d.sessions.filterNot { it.kind == KIND_STUDY && it.date >= from })
    }

    fun phaseOf(n: Int): PlanPhase = phases.firstOrNull { n in it.weeks } ?: phases.last()

    fun phaseNumber(n: Int): Int = phases.indexOf(phaseOf(n)) + 1

    fun done(d: AppData, w: PlanWeek): Int = w.tasks.count { it.id in d.planDone }

    fun status(d: AppData, w: PlanWeek, current: Int): WeekStatus {
        val all = w.tasks.all { it.id in d.planDone }
        return when {
            all -> WeekStatus.SHIPPED
            w.n < current -> WeekStatus.OWED
            w.n == current -> WeekStatus.NOW
            else -> WeekStatus.AHEAD
        }
    }

    /** A phase is crowned when all 13 of its weeks are shipped (every task ticked). */
    fun crowned(d: AppData, p: PlanPhase): Boolean =
        weeks.filter { it.n in p.weeks }.all { it.tasks.all { t -> t.id in d.planDone } }

    /** Minutes worked (study sessions) on each day of a plan week, first day first. */
    fun dayMinutes(d: AppData, w: PlanWeek): List<Pair<LocalDate, Int>> {
        val days = generateSequence(w.start) { it.plusDays(1) }.takeWhile { !it.isAfter(w.end) }.toList()
        val byDay = d.sessions.filter { it.kind == KIND_STUDY }.groupBy { it.date }
        return days.map { day -> day to (byDay[day.toString()]?.sumOf { it.minutes } ?: 0) }
    }

    fun minutes(d: AppData, w: PlanWeek): Int = dayMinutes(d, w).sumOf { it.second }

    fun sessions(d: AppData, w: PlanWeek): Int {
        val from = w.start.toString(); val to = w.end.toString()
        return d.sessions.count { it.kind == KIND_STUDY && it.date >= from && it.date <= to }
    }

    /** Rule 3: tasks from earlier weeks that aren't ticked yet. They don't disappear. */
    fun owed(d: AppData, current: Int): List<Pair<PlanWeek, PlanTask>> =
        weeks.filter { it.n < current }.flatMap { w -> w.tasks.filter { it.id !in d.planDone }.map { w to it } }

    /** The standing task for the first half of the year. */
    const val PYTHON =
        "Standing: Python course, trimmed. 3–4 h a week: videos on the bus, code Sunday to Wednesday. " +
            "Skip the games, Tkinter, data science and styling days."

    val rules = listOf(
        "Tasks, not hours. Finish early, stop early, guilt-free.",
        "Nothing disappears. Unfinished tasks carry into next week, and next week doesn't shrink.",
        "Two misses in a row: we cut scope together, on purpose. Never by drifting.",
        "Every 8th week is a catch-up week. No new topics.",
        "One evening a week is fully off: Thursday, after the long shift.",
        "Every write-up includes the fix: the bug, how you found it, the vulnerable code, the patched code.",
    )

    /** What each kind of "I can't" gets instead of a skip. */
    val cant = listOf(
        "Stuck" to "Try 45 minutes. Read the hint or solution, then redo the lab from scratch tomorrow with no notes. That counts.",
        "Tired" to "Do the minimum: 25 minutes on the task, then decide. Skipping the 25 minutes is the only real failure.",
        "No time" to "Say so before Saturday. The task carries over. Twice in a row and we cut scope.",
        "Scared" to "Split it in half and do the first half today. Hard is the point.",
    )
}
