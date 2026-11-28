package com.adastra.app.data

import kotlin.math.pow

/** One size of a drink, with its typical caffeine. */
data class DrinkSize(val label: String, val ml: Int, val mg: Int)

data class DrinkType(val key: String, val name: String, val icon: String, val sizes: List<DrinkSize>)

/**
 * Typical caffeine for common drinks (published averages; real cups vary, so the amount can be
 * nudged before adding). Coffee shop sizes are the usual 10 / 14 / 20 oz cups.
 */
object Caffeine {
    const val DAILY_LIMIT = 400          // mg: the usual upper guide for healthy adults
    const val HALF_LIFE_H = 5f           // hours for half of it to leave the body (typical)

    val drinks = listOf(
        DrinkType("coffee", "Coffee", "☕", listOf(
            DrinkSize("Small", 295, 140), DrinkSize("Medium", 415, 195), DrinkSize("Large", 590, 270), DrinkSize("X-Large", 710, 330),
        )),
        DrinkType("espresso", "Espresso", "☕", listOf(
            DrinkSize("Single", 30, 63), DrinkSize("Double", 60, 126), DrinkSize("Triple", 90, 189),
        )),
        DrinkType("latte", "Latte / cappuccino", "🥛", listOf(
            DrinkSize("Small", 295, 75), DrinkSize("Medium", 415, 150), DrinkSize("Large", 590, 225),
        )),
        DrinkType("cold_brew", "Cold brew / iced", "🧊", listOf(
            DrinkSize("Small", 355, 155), DrinkSize("Medium", 475, 205), DrinkSize("Large", 710, 310),
        )),
        DrinkType("instant", "Instant coffee", "☕", listOf(
            DrinkSize("Cup", 240, 62), DrinkSize("Mug", 350, 90), DrinkSize("Strong mug", 350, 130),
        )),
        DrinkType("energy", "Energy drink", "⚡", listOf(
            DrinkSize("250 ml can", 250, 80), DrinkSize("355 ml can", 355, 114), DrinkSize("473 ml can", 473, 160), DrinkSize("500 ml can", 500, 160),
        )),
        DrinkType("energy_strong", "Strong energy drink", "⚡", listOf(
            DrinkSize("355 ml can", 355, 200), DrinkSize("473 ml can", 473, 300),
        )),
        DrinkType("black_tea", "Black tea / chai", "🍵", listOf(
            DrinkSize("Cup", 240, 47), DrinkSize("Mug", 350, 70),
        )),
        DrinkType("green_tea", "Green tea", "🍵", listOf(
            DrinkSize("Cup", 240, 28), DrinkSize("Mug", 350, 41), DrinkSize("Matcha", 240, 70),
        )),
        DrinkType("cola", "Cola", "🥤", listOf(
            DrinkSize("355 ml can", 355, 34), DrinkSize("500 ml bottle", 500, 48), DrinkSize("Diet, 355 ml", 355, 46),
        )),
        DrinkType("preworkout", "Pre-workout", "💪", listOf(
            DrinkSize("Half scoop", 0, 100), DrinkSize("1 scoop", 0, 200), DrinkSize("2 scoops", 0, 400),
        )),
        DrinkType("pill", "Caffeine pill", "💊", listOf(
            DrinkSize("100 mg", 0, 100), DrinkSize("200 mg", 0, 200),
        )),
    )

    fun type(key: String) = drinks.firstOrNull { it.key == key }

    /** Milligrams logged on one app day. */
    fun dayTotal(d: AppData, date: java.time.LocalDate) = d.days[date.toString()]?.drinks?.sumOf { it.mg } ?: 0

    /** Caffeine still in the body at [at], from every drink in the last two days. */
    fun inBody(d: AppData, at: Long): Float {
        val from = at - 48 * 3_600_000L
        return d.days.values.asSequence().flatMap { it.drinks }.filter { it.at in from..at }
            .sumOf { (it.mg * 0.5.pow((at - it.at) / 3_600_000.0 / HALF_LIFE_H)) }.toFloat()
    }

    /** When you usually go to bed (from the sleep tracker), as minutes after midnight; 11 PM if unknown. */
    fun usualBedMinute(d: AppData): Int {
        val zone = java.time.ZoneId.systemDefault()
        val beds = d.days.values.mapNotNull { it.bed }.sortedDescending().take(14).map {
            val t = java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalTime()
            val m = t.hour * 60 + t.minute
            if (m < 12 * 60) m + 24 * 60 else m        // 1 AM counts as 25:00
        }
        return if (beds.isEmpty()) 23 * 60 else beds.sorted()[beds.size / 2]
    }
}
