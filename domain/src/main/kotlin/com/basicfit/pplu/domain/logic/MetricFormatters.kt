package com.basicfit.pplu.domain.logic

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Utilitaires partagés de formatage (tonnage, dates modernes java.time)
 * et d'analyse des nombres décimaux saisis (virgule ou point).
 */
object MetricFormatters {

    private val dateTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.FRANCE)

    private val shortDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd/MM/yy", Locale.FRANCE)

    fun formatTonnage(volumeKg: Double, locale: Locale = Locale.FRANCE): String {
        if (!volumeKg.isFinite() || volumeKg <= 0.0) return "0 kg"
        return if (volumeKg >= 1000.0) {
            String.format(locale, "%.1f t", volumeKg / 1000.0)
        } else {
            "${volumeKg.roundToInt()} kg"
        }
    }

    fun normalizeDecimalSeparator(raw: String): String = raw.replace(',', '.')

    fun parseDecimalInput(raw: String?): Double? =
        raw?.let(::normalizeDecimalSeparator)
            ?.trim()
            ?.toDoubleOrNull()
            ?.takeIf { it.isFinite() }

    fun parsePositiveDecimalInput(raw: String?): Double? =
        parseDecimalInput(raw)?.takeIf { it > 0.0 }

    fun formatDateTime(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).format(dateTimeFormatter)

    fun formatShortDate(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).format(shortDateFormatter)
}
