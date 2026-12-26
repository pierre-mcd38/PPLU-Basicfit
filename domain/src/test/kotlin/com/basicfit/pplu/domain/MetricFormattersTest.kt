package com.basicfit.pplu.domain

import com.basicfit.pplu.domain.logic.MetricFormatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

class MetricFormattersTest {

    @Test
    fun formatTonnageHandlesEdgeCasesKgAndTons() {
        assertEquals("0 kg", MetricFormatters.formatTonnage(0.0))
        assertEquals("0 kg", MetricFormatters.formatTonnage(-150.0))
        assertEquals("0 kg", MetricFormatters.formatTonnage(Double.NaN))
        assertEquals("0 kg", MetricFormatters.formatTonnage(Double.POSITIVE_INFINITY))
        assertEquals("0 kg", MetricFormatters.formatTonnage(Double.NEGATIVE_INFINITY))
        assertEquals("845 kg", MetricFormatters.formatTonnage(845.4))
        assertEquals("846 kg", MetricFormatters.formatTonnage(845.6))
        assertEquals("1,0 t", MetricFormatters.formatTonnage(1000.0, Locale.FRANCE))
        assertEquals("12,5 t", MetricFormatters.formatTonnage(12450.0, Locale.FRANCE))
        assertEquals("12.5 t", MetricFormatters.formatTonnage(12450.0, Locale.US))
    }

    @Test
    fun normalizeDecimalSeparatorReplacesCommasOnly() {
        assertEquals("82.5", MetricFormatters.normalizeDecimalSeparator("82,5"))
        assertEquals("82.5", MetricFormatters.normalizeDecimalSeparator("82.5"))
        assertEquals("", MetricFormatters.normalizeDecimalSeparator(""))
        assertEquals("1.2.3", MetricFormatters.normalizeDecimalSeparator("1,2,3"))
    }

    @Test
    fun parseDecimalInputHandlesCommaPointWhitespaceAndInvalidValues() {
        assertEquals(82.5, MetricFormatters.parseDecimalInput("82,5")!!, 0.0001)
        assertEquals(82.5, MetricFormatters.parseDecimalInput("  82.5  ")!!, 0.0001)
        assertEquals(0.0, MetricFormatters.parseDecimalInput("0")!!, 0.0001)
        assertEquals(-5.25, MetricFormatters.parseDecimalInput("-5,25")!!, 0.0001)
        assertNull(MetricFormatters.parseDecimalInput(null))
        assertNull(MetricFormatters.parseDecimalInput(""))
        assertNull(MetricFormatters.parseDecimalInput("   "))
        assertNull(MetricFormatters.parseDecimalInput("abc"))
        assertNull(MetricFormatters.parseDecimalInput("NaN"))
        assertNull(MetricFormatters.parseDecimalInput("Infinity"))
        assertNull(MetricFormatters.parseDecimalInput("-Infinity"))
    }

    @Test
    fun parsePositiveDecimalInputRejectsZeroAndNegatives() {
        assertEquals(42.5, MetricFormatters.parsePositiveDecimalInput("42,5")!!, 0.0001)
        assertNull(MetricFormatters.parsePositiveDecimalInput("0"))
        assertNull(MetricFormatters.parsePositiveDecimalInput("-10,5"))
        assertNull(MetricFormatters.parsePositiveDecimalInput(null))
    }

    @Test
    fun formatDateTimeAndShortDateUseDeterministicZone() {
        val epochMs = Instant.parse("2026-04-07T09:05:30Z").toEpochMilli()
        val utc = ZoneId.of("UTC")
        assertEquals("07/04/2026 09:05", MetricFormatters.formatDateTime(epochMs, utc))
        assertEquals("07/04/26", MetricFormatters.formatShortDate(epochMs, utc))
    }
}
