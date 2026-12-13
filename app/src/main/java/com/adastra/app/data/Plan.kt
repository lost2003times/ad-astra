package com.adastra.app.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** A 13-week stretch of the AppSec year, ending at a gate that has to be passed before the next one. */
data class PlanPhase(val name: String, val weeks: IntRange, val dates: String, val gate: String)

data class PlanTask(val id: String, val text: String)

/** A plan week runs Monday to Sunday and is due Sunday at 11 PM (week 1 runs Mon 30 Nov to Sun 13 Dec). */
data class PlanWeek(val n: Int, val start: LocalDate, val end: LocalDate, val catchUp: Boolean, val tasks: List<PlanTask>)

/** Shipped = every task ticked. */
enum class WeekStatus { SHIPPED, OWED, NOW, AHEAD }

/**
 * The AppSec year: 52 weeks from Monday 30 Nov 2026 to Sunday 5 Dec 2027. Weeks run Monday to Sunday,
 * the same weeks as the rest of the app; the first one is long, from Monday 30 Nov to Sunday 13 Dec.
 * Tasks are fixed text; what's ticked lives in [AppData.planDone].
 * Task ids are "w<week>.<index>", so don't reorder a week's tasks once people have ticked them.
 */
object Plan {
    val START: LocalDate = LocalDate.of(2026, 11, 30)
    /** Monday that week 2 starts on; every later week starts 7 days after the one before. */
    val WEEK2: LocalDate = LocalDate.of(2026, 12, 14)
    const val WEEKS = 52

    val phases = listOf(
        PlanPhase(
            "Finish the MSc, break it and fix it", 1..13, "30 Nov – 7 Mar",
            "Dissertation submitted, Authentication to XSS labs written up with fixes, JWT and OAuth done, a PQC threat model, a code review, a Semgrep rule, one OWASP Dublin meetup",
        ),
        PlanPhase(
            "Build and ship", 14..26, "8 Mar – 6 Jun",
            "LLM attack labs, Flagship A public with Trivy, Terraform and Kubernetes scans, an AWS threat model, CV and profiles ready by 6 June, applications going out",
        ),
        PlanPhase(
            "The AI edge and BSCP", 27..39, "7 Jun – 5 Sep",
            "Flagship B public with real accuracy numbers, BSCP sat or its readiness check passed, talk proposed",
        ),
        PlanPhase(
            "Proof and the offer", 40..52, "6 Sep – 5 Dec",
            "A real-world finding or upstream PR, a talk, 3 mock interviews, an offer or final rounds",
        ),
    )

    private val catchUp = setOf(4, 12, 20, 28, 36, 44, 52)

    private val interviewMode = listOf(
        "Company-specific prep for every live interview process",
        "5 PortSwigger labs this week, mixed topics, done cold",
    )

    private val tasks: Map<Int, List<String>> = mapOf(
        // ---- Phase 1: the dissertation comes first until it's in (about January)
        1 to listOf(
            "Practicum: cover sheet added and submitted",
            "SQL injection labs (Apprentice + Practitioner)",
            "Root cause + fix added to all 18 SQL injection write-ups",
            "Public write-up repo live on GitHub",
            "Authentication labs: the first 7, each logged in Obsidian",
            "10 Irish AppSec postings read, every skill listed",
            "OWASP Dublin LinkedIn group joined",
        ),
        2 to listOf(
            "Dissertation: supervisor feedback asked for on the final report",
            "Authentication labs: the rest",
            "First exploit script: Python + requests brute-forces one authentication lab",
        ),
        3 to listOf(
            "Light week (Christmas): dissertation feedback worked in",
            "Access control labs: the first 6",
        ),
        4 to listOf(
            "Every carry-over cleared",
            "Write-up repo README written",
        ),
        5 to listOf(
            "Dissertation: formatting, references and a full read-through",
            "Access control labs: the rest",
        ),
        6 to listOf(
            "Dissertation: final report submitted (or the last fixes in, if the deadline is later)",
            "XSS labs: the Apprentice ones",
        ),
        7 to listOf(
            "XSS labs: half the Practitioner ones",
            "First custom Semgrep rule: an injection or IDOR pattern in Flask code",
            "STRIDE threat model of your PQC tool: data-flow diagram, threats and fixes, on GitHub",
        ),
        8 to listOf(
            "XSS labs: the rest (1 h time box each, then the solution)",
            "Juice Shop and crAPI running locally in Docker",
            "Python security tool: a script that automates blind SQL injection extraction",
        ),
        9 to listOf(
            "OS command injection labs",
            "Path traversal labs",
            "Code review of Juice Shop: 10 Semgrep findings checked in the code, each real one written up with its fix",
        ),
        10 to listOf(
            "JWT labs",
            "JWT write-up that ties web crypto to your PQC dissertation",
        ),
        11 to listOf(
            "OAuth authentication labs",
            "OAuth/OIDC login flow diagram, with where each attack hits",
        ),
        12 to listOf(
            "Every carry-over cleared",
            "Stamp 1G application started",
        ),
        13 to listOf(
            "Information disclosure labs",
            "Python course: fundamentals through APIs finished",
            "At least one OWASP Dublin meetup attended",
            "Phase 1 self-check: one page on what you can now do without notes",
        ),
        // ---- Phase 2: build things, keep the labs going
        14 to listOf(
            "Web LLM attacks labs",
            "OWASP Top 10 for LLM Applications: a paragraph per risk in your words",
            "Ollama running a local model (Flagship B runs on it), nothing private leaves the PC",
        ),
        15 to listOf(
            "Race conditions labs",
            "NoSQL injection labs",
            "Code review report: one module of a real Flask or Express project",
        ),
        16 to listOf(
            "API testing labs",
            "Web cache deception labs",
            "A Node/Express app run locally, one request traced through it",
        ),
        17 to listOf(
            "CSRF labs",
            "CORS and clickjacking labs",
        ),
        18 to listOf(
            "DOM-based vulnerability labs",
            "WebSockets labs",
            "Flashcard deck started: cause, sign and fix for every vuln",
        ),
        19 to listOf(
            "Flagship A: GitHub Actions running Semgrep, gitleaks, Trivy and a dependency scan on a vulnerable app",
            "Build fails on high findings",
        ),
        20 to listOf(
            "Every carry-over cleared",
            "3 PortSwigger mystery labs, done cold",
        ),
        21 to listOf(
            "SSRF labs",
            "XXE labs",
        ),
        22 to listOf(
            "File upload labs",
            "SAML attacks write-up: how signature wrapping works, building on XXE",
        ),
        23 to listOf(
            "Insecure deserialization labs",
            "Server-side template injection labs",
            "Terraform: a small AWS app deployed, scanned with Checkov in Flagship A's pipeline",
        ),
        24 to listOf(
            "AWS stack threat model: data-flow diagram, STRIDE table, top 5 risks with fixes",
            "5 messages to Dublin security people asking for a 15-minute chat",
        ),
        25 to listOf(
            "Flagship A finished: README and screenshots",
            "Blog post: what the pipeline caught",
            "Kubernetes: Juice Shop on a local kind cluster, scanned with Trivy and kube-bench",
        ),
        26 to listOf(
            "CV rewritten for AppSec",
            "LinkedIn headline and About rewritten, top 4 GitHub repos pinned",
            "Python course: through Flask and databases",
        ),
        // ---- Phase 3: the AI edge, and BSCP once you're ready for it
        27 to listOf(
            "Business logic labs",
        ),
        28 to listOf(
            "Every carry-over cleared",
            "Application tracker reviewed",
        ),
        29 to listOf(
            "HTTP Host header labs",
            "Flagship B design doc: LLM triage of Semgrep findings, run on a local model with Ollama",
        ),
        30 to listOf(
            "Flagship B build: findings in, model verdicts and draft fixes out",
        ),
        31 to listOf(
            "GraphQL API labs",
            "Flagship B scored against your hand-labelled findings, real accuracy published",
        ),
        32 to listOf(
            "Flagship B hardened: threat model of the tool itself, README and demo video, public",
        ),
        33 to listOf(
            "Web cache poisoning labs",
            "Lakera's Gandalf: every level",
        ),
        34 to listOf(
            "HTTP request smuggling labs: the first half",
            "Write-up: securing an LLM feature in a web app",
        ),
        35 to listOf(
            "HTTP request smuggling labs: the rest",
            "Talk proposal sent to the OWASP Dublin chapter leaders",
        ),
        36 to listOf(
            "Every carry-over cleared",
        ),
        37 to listOf(
            "Prototype pollution labs",
            "30 common AppSec interview questions answered in writing",
            "10 referral messages to security engineers in Dublin",
        ),
        38 to listOf(
            "BSCP readiness check: 3 Practitioner mystery labs, no hints. Pass: start the free Burp Pro trial and book the exam inside it. Not yet: check again in 4 weeks",
            "Mock interview 1 recorded: 5 vulns and their fixes, out loud",
        ),
        39 to listOf(
            "BSCP exam sat (if booked), or the next readiness check planned",
            "Phase 3 self-check",
        ),
        // ---- Phase 4: proof and the offer
        40 to listOf(
            "Bug bounty programme picked (Intigriti or YesWeHack), rules and scope read",
            "Attack surface mapped, one testing session logged, strictly in scope",
        ),
        41 to listOf(
            "2 more bounty sessions, or one privately reported vuln from an open-source code review",
            "3 TryHackMe incident response rooms",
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
     * Standing tasks added on top of a week's own list: applications from week 14, and one rotating
     * extra (a machine, a LinkedIn post, or from week 27 a timed coding problem). Catch-up weeks get none.
     */
    private fun standing(n: Int): List<String> {
        if (n in catchUp) return emptyList()
        return listOfNotNull(
            when (n) {
                in 14..26 -> "2 targeted applications sent and logged (pentest, security testing, new-grad security engineer, AppSec)"
                in 27..51 -> "3 targeted applications sent and logged, each with a tuned CV"
                else -> null
            },
            if (n in 14..51) when (n % 3) {
                0 -> "One code review challenge: spot the bug in a snippet, write the fix"
                1 -> "LinkedIn post: one write-up or project, in your own words"
                else -> if (n >= 27) "One timed practical coding problem in Python" else null
            } else null,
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
     * Study logged in the current Mon-Sun week stays hidden everywhere until that week closes,
     * Sunday at 11 PM. Only the calendar week is hidden, so last week shows in full on Monday
     * even while a plan week (like the two-week week 1) is still open.
     * Returns the first hidden day, or null when nothing is hidden.
     */
    fun hiddenFrom(now: LocalDateTime = LocalDateTime.now()): LocalDate? {
        val day = now.toLocalDate()
        if (day.isBefore(START)) return null
        val monday = day.with(java.time.DayOfWeek.MONDAY)
        if (!now.isBefore(monday.plusDays(6).atTime(23, 0))) return null
        return monday
    }

    /** When the hidden hours unlock (the Sunday that closes the hidden week). */
    fun unlocksOn(): LocalDate? = hiddenFrom()?.plusDays(6)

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
        "Standing: 100 Days of Code (Angela Yu), 3–4 h a week inside the 20: videos on the bus, code on study days. " +
            "Skip the games, Tkinter, data science and styling days. In the XSS weeks (6–8), 1 h of it goes to javascript.info Part 1 instead."

    /** How labs are done, all year. */
    const val LABS =
        "Labs: about one a day on study days. A hard Practitioner lab gets a 1 h time box, then the solution, then a redo " +
            "next time with no notes. Log each in Obsidian and commit the write-up: the bug, how you found it, what failed, the fix."

    val rules = listOf(
        "Tasks, not hours. Finish early, stop early, guilt-free.",
        "About 20 h a week is a target, not a contract. A short week is fine; a 25 h week is a warning, not a win.",
        "3 study days, 3 shift days (Thu, Fri, Sat), 1 full rest day with no study at all.",
        "Hard work first on study days: labs and research while you're fresh; write-ups, applications and reels later.",
        "Nothing disappears. Unfinished tasks carry into next week, and next week doesn't shrink.",
        "Two misses in a row: we cut scope together, on purpose. Never by drifting.",
        "Every 8th week is a catch-up week. No new topics.",
        "Reels and clipping sit outside the 20 h and never take a study day's fresh hours.",
        "Every write-up includes the fix: the bug, how you found it, the vulnerable code, the patched code.",
    )

    /** What each kind of "I can't" gets instead of a skip. */
    val cant = listOf(
        "Stuck" to "Try 45 minutes. Read the hint or solution, then redo the lab from scratch tomorrow with no notes. That counts.",
        "Tired" to "Do the minimum: 25 minutes on the task, then decide. Skipping the 25 minutes is the only real failure.",
        "No time" to "Say so before Sunday. The task carries over. Twice in a row and we cut scope.",
        "Scared" to "Split it in half and do the first half today. Hard is the point.",
    )
}
