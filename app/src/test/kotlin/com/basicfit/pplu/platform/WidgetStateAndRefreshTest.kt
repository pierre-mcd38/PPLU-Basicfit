package com.basicfit.pplu.platform

import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.SizeMode
import androidx.test.core.app.ApplicationProvider
import com.basicfit.pplu.domain.model.StreakStatus
import com.basicfit.pplu.domain.model.WidgetDashboardSummary
import com.basicfit.pplu.platform.widget.PpluExpressWidget
import com.basicfit.pplu.platform.widget.PpluStreakWidget
import com.basicfit.pplu.platform.widget.WidgetRefreshBroadcastReceiver
import com.basicfit.pplu.platform.widget.WidgetStateCodec
import com.basicfit.pplu.platform.widget.WidgetSummaryLoader
import com.basicfit.pplu.platform.widget.WidgetUpdater
import com.basicfit.pplu.platform.widget.selectLatestSummary
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetStateAndRefreshTest {

    private fun sampleSummary(
        nextWorkoutIdx: Int = 1,
        isSessionInProgress: Boolean = true,
        doneSets: Int = 6,
        streakStatus: StreakStatus = StreakStatus.SECURED_THIS_WEEK
    ) = WidgetDashboardSummary(
        nextWorkoutIdx = nextWorkoutIdx,
        nextWorkoutShortTab = "PULL",
        nextWorkoutTitle = "Dos / Épaules / Biceps",
        nextWorkoutSubTab = "Épaisseur & Largeur",
        isSessionInProgress = isSessionInProgress,
        inProgressDoneSets = doneSets,
        inProgressTotalSets = 18,
        streakWeeks = 4,
        streakStatus = streakStatus,
        sessionsThisWeek = 2,
        completedWorkoutIndicesThisWeek = setOf(0, 3),
        lastSessionDateLabel = "10/12/26",
        volume7DaysKg = 12450.5,
        trainedWeekdaysThisWeek = setOf(1, 3),
        todayDayOfWeekIso = 5
    )

    @Test
    fun widgetStateCodecRoundTripsFullSummaryAndRejectsMalformedJson() {
        val original = sampleSummary()
        val encoded = WidgetStateCodec.encode(original)
        val decoded = WidgetStateCodec.decode(encoded)
        assertEquals(original, decoded)

        val inactive = sampleSummary(
            nextWorkoutIdx = 0,
            isSessionInProgress = false,
            doneSets = 0,
            streakStatus = StreakStatus.INACTIVE
        ).copy(lastSessionDateLabel = null, completedWorkoutIndicesThisWeek = emptySet(), trainedWeekdaysThisWeek = emptySet())
        assertEquals(inactive, WidgetStateCodec.decode(WidgetStateCodec.encode(inactive)))

        assertNull(WidgetStateCodec.decode("{invalid"))
        assertNull(WidgetStateCodec.decode(""))
    }

    @Test
    fun selectLatestSummaryUsesNewerStateDuringActiveSessionAndFallsBackOtherwise() {
        val fallback = sampleSummary(nextWorkoutIdx = 0, isSessionInProgress = false, doneSets = 0)
        val pushed = sampleSummary(nextWorkoutIdx = 2, isSessionInProgress = true, doneSets = 12)
        val pushedJson = WidgetStateCodec.encode(pushed)

        // Newer state pushed during an active Glance session must override the initial fallback
        val selectedFromState = selectLatestSummary(
            stateSummaryJson = pushedJson,
            stateUpdatedAtMs = 2_000L,
            fallbackSummary = fallback,
            fallbackLoadedAtMs = 1_000L
        )
        assertEquals(pushed, selectedFromState)

        // Fresh provideGlance loaded after or at same timestamp keeps the fresh fallback
        val selectedFromFallback = selectLatestSummary(
            stateSummaryJson = pushedJson,
            stateUpdatedAtMs = 1_000L,
            fallbackSummary = fallback,
            fallbackLoadedAtMs = 1_000L
        )
        assertEquals(fallback, selectedFromFallback)

        // Corrupted or blank JSON falls back safely
        val selectedFromCorrupted = selectLatestSummary(
            stateSummaryJson = "{not-valid-json",
            stateUpdatedAtMs = 5_000L,
            fallbackSummary = fallback,
            fallbackLoadedAtMs = 1_000L
        )
        assertEquals(fallback, selectedFromCorrupted)

        val selectedFromBlank = selectLatestSummary(
            stateSummaryJson = " ",
            stateUpdatedAtMs = 5_000L,
            fallbackSummary = fallback,
            fallbackLoadedAtMs = 1_000L
        )
        assertEquals(fallback, selectedFromBlank)
    }

    @Test
    fun widgetStateCodecPreservesUlUlProgramAndDefaultsLegacyJsonToPplU() {
        val ulul = sampleSummary(
            nextWorkoutIdx = 4,
            isSessionInProgress = false,
            doneSets = 0,
            streakStatus = StreakStatus.SECURED_THIS_WEEK
        ).copy(
            nextWorkoutShortTab = "UPPER A",
            completedWorkoutIndicesThisWeek = setOf(4, 5),
            activeProgramId = "ul_ul"
        )
        val decodedUlUl = WidgetStateCodec.decode(WidgetStateCodec.encode(ulul))
        assertEquals(ulul, decodedUlUl)
        assertEquals("ul_ul", decodedUlUl?.activeProgramId)

        val legacyWithoutProgramId = """
            {
              "nextWorkoutIdx": 1,
              "nextWorkoutShortTab": "PULL",
              "nextWorkoutTitle": "Dos",
              "nextWorkoutSubTab": "6 Exos",
              "isSessionInProgress": false,
              "inProgressDoneSets": 0,
              "inProgressTotalSets": 18,
              "streakWeeks": 3,
              "streakStatus": "SECURED_THIS_WEEK",
              "sessionsThisWeek": 1,
              "completedWorkoutIndicesThisWeek": [0],
              "lastSessionDateLabel": "10/12/26"
            }
        """.trimIndent()
        val decodedLegacy = WidgetStateCodec.decode(legacyWithoutProgramId)
        assertEquals("ppl_u", decodedLegacy?.activeProgramId)
        assertEquals(1, decodedLegacy?.nextWorkoutIdx)
    }

    @Test
    fun widgetLoaderUpdaterReceiverAndConfigsWorkWithoutCrashing() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val streakWidget = PpluStreakWidget()
        val expressWidget = PpluExpressWidget()
        assertTrue(streakWidget.sizeMode is SizeMode.Responsive)
        assertNotNull(expressWidget.stateDefinition)

        val loaded = WidgetSummaryLoader.load(ctx)
        assertNotNull(loaded.nextWorkoutShortTab)

        // With no widgets pinned, refreshAll returns safely without error
        WidgetUpdater.refreshAll(ctx)

        val receiver = WidgetRefreshBroadcastReceiver()
        receiver.onReceive(ctx, null)
        receiver.onReceive(ctx, Intent("unsupported.action"))
        receiver.onReceive(ctx, Intent(Intent.ACTION_TIME_CHANGED))
        receiver.onReceive(ctx, Intent(Intent.ACTION_TIMEZONE_CHANGED))
        receiver.onReceive(ctx, Intent(Intent.ACTION_MY_PACKAGE_REPLACED))
    }
}
