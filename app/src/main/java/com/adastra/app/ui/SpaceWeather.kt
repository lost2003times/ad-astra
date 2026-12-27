package com.adastra.app.ui

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset

/**
 * The aurora forecast: NOAA's planetary Kp index in three-hour steps, observed and predicted.
 * From Ireland the aurora can be seen low in the north from about Kp 5, and higher up as it climbs.
 * Fetched at most every three hours and kept in a small file so the sky knows it offline too.
 */
object SpaceWeather {
    private const val URL_KP = "https://services.swpc.noaa.gov/products/noaa-planetary-k-index-forecast.json"
    private const val MAX_AGE_MS = 3 * 3_600_000L

    /** (start of the three-hour step in epoch ms, Kp). */
    private val _kp = MutableStateFlow<List<Pair<Long, Float>>>(emptyList())
    val kp: StateFlow<List<Pair<Long, Float>>> = _kp

    private val entry = Regex("\"time_tag\"\\s*:\\s*\"([0-9T:-]+)\"\\s*,\\s*\"kp\"\\s*:\\s*([0-9.]+)")

    private fun parse(json: String): List<Pair<Long, Float>> = entry.findAll(json).map { m ->
        LocalDateTime.parse(m.groupValues[1]).toInstant(ZoneOffset.UTC).toEpochMilli() to m.groupValues[2].toFloat()
    }.toList()

    /** Kp for the three-hour step covering [now], or 0 when there is no forecast for it. */
    fun kpAt(list: List<Pair<Long, Float>>, now: Long = System.currentTimeMillis()): Float =
        list.lastOrNull { it.first <= now && now < it.first + 3 * 3_600_000L }?.second ?: 0f

    suspend fun refresh(ctx: Context) = withContext(Dispatchers.IO) {
        val file = File(ctx.filesDir, "kp.json")
        if (_kp.value.isEmpty() && file.exists()) runCatching { _kp.value = parse(file.readText()) }
        if (file.exists() && System.currentTimeMillis() - file.lastModified() < MAX_AGE_MS) return@withContext
        runCatching {
            val conn = (URL(URL_KP).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000; readTimeout = 10_000
                setRequestProperty("User-Agent", "AdAstra/1.0")
            }
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val list = parse(text)
            if (list.isNotEmpty()) {
                file.writeText(text)
                _kp.value = list
            }
        }
    }

    @Suppress("unused")
    private fun now() = Instant.now()
}
