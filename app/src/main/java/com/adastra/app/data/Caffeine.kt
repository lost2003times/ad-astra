package com.adastra.app.data

import kotlin.math.pow

/** One size of a drink, with its typical caffeine. */
data class DrinkSize(val label: String, val ml: Int, val mg: Int)

data class DrinkType(val key: String, val name: String, val icon: String, val sizes: List<DrinkSize>)

/**
 * Typical caffeine for common drinks (published averages; real cups vary, so the amount can be
 * nudged before adding). Coffee is a normal cup of milk coffee.
 */
object Caffeine {
    const val DAILY_LIMIT = 400          // mg: the usual upper guide for healthy adults
    const val HALF_LIFE_H = 5f           // hours for half of it to leave the body (typical)

    /** Energy drinks run about 32 mg per 100 ml (Monster and Red Bull alike). */
    private fun cans() = listOf(250, 300, 350, 500).map { DrinkSize("$it ml", it, (it * 32 + 50) / 100) }

    val drinks = listOf(
        DrinkType("milk_coffee", "Coffee", "☕", listOf(DrinkSize("1 cup", 240, 80))),
        DrinkType("monster", "Monster", "⚡", cans()),
        DrinkType("redbull", "Red Bull", "⚡", cans()),
        DrinkType("black_tea", "Tea / chai", "🍵", listOf(DrinkSize("1 cup", 240, 47))),
        DrinkType("cola", "Cola", "🥤", listOf(DrinkSize("355 ml can", 355, 34), DrinkSize("500 ml bottle", 500, 48))),
        DrinkType("preworkout", "Pre-workout", "💪", listOf(DrinkSize("1 scoop", 0, 200))),
    )

    // Older entries keep their names even though they're no longer on the list.
    private val retired = mapOf(
        "coffee" to "Coffee", "espresso" to "Espresso", "latte" to "Latte", "cold_brew" to "Cold brew", "instant" to "Instant coffee",
        "energy" to "Energy drink", "energy_strong" to "Energy drink", "green_tea" to "Green tea", "pill" to "Caffeine pill",
    )

    fun name(key: String) = drinks.firstOrNull { it.key == key }?.name ?: retired[key] ?: key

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
