package com.basicfit.pplu.platform

import com.basicfit.pplu.R
import com.basicfit.pplu.domain.logic.MetricFormatters
import com.basicfit.pplu.domain.model.StreakStatus
import com.basicfit.pplu.domain.model.WidgetDashboardSummary
import com.basicfit.pplu.platform.widget.resolveVisualTokens
import com.basicfit.pplu.ui.theme.ObsidianColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetPresentationTest {

    private fun summary(
        status: StreakStatus,
        inProgress: Boolean = false,
        doneSets: Int = 0,
        totalSets: Int = 18
    ) = WidgetDashboardSummary(
        nextWorkoutIdx = 1,
        nextWorkoutShortTab = "PULL",
        nextWorkoutTitle = "Dos / Épaules / Biceps",
        nextWorkoutSubTab = "Épaisseur & Largeur",
        isSessionInProgress = inProgress,
        inProgressDoneSets = doneSets,
        inProgressTotalSets = totalSets,
        streakWeeks = 3,
        streakStatus = status,
        sessionsThisWeek = 2,
        completedWorkoutIndicesThisWeek = setOf(0),
        lastSessionDateLabel = "10/12/26",
        volume7DaysKg = 5400.0,
        trainedWeekdaysThisWeek = setOf(1, 3),
        todayDayOfWeekIso = 5
    )

    @Test
    fun resolveVisualTokensCoversSecuredAtRiskInactiveAndInProgressStates() {
        val secured = resolveVisualTokens(summary(StreakStatus.SECURED_THIS_WEEK))
        assertEquals(R.drawable.ic_widget_flame_active, secured.flameRes)
        assertEquals(ObsidianColors.StreakAccent, secured.streakAccent)
        assertEquals(ObsidianColors.SuccessLight, secured.statusColor)
        assertEquals("Série en feu !", secured.statusShort)
        assertEquals("Série sécurisée cette semaine", secured.statusLong)
        assertEquals(R.drawable.widget_cta_primary, secured.ctaBg)
        assertEquals(ObsidianColors.OnAccent, secured.ctaTextColor)
        assertEquals("PULL →", secured.ctaCompact)
        assertEquals("Prochaine : PULL →", secured.ctaStandard)

        val atRisk = resolveVisualTokens(summary(StreakStatus.AT_RISK))
        assertEquals(R.drawable.ic_widget_flame_risk, atRisk.flameRes)
        assertEquals(ObsidianColors.WarningLight, atRisk.streakAccent)
        assertEquals(ObsidianColors.Warning, atRisk.statusColor)
        assertEquals("Flamme en jeu !", atRisk.statusShort)
        assertEquals("1 séance pour garder ta flamme", atRisk.statusLong)

        val inactive = resolveVisualTokens(summary(StreakStatus.INACTIVE))
        assertEquals(R.drawable.ic_widget_flame_off, inactive.flameRes)
        assertEquals(ObsidianColors.TextSecondary, inactive.streakAccent)
        assertEquals(ObsidianColors.TextSecondary, inactive.statusColor)
        assertEquals("Lance ta série !", inactive.statusShort)
        assertEquals("Démarre ta 1re séance", inactive.statusLong)

        val active = resolveVisualTokens(
            summary(StreakStatus.SECURED_THIS_WEEK, inProgress = true, doneSets = 7, totalSets = 18)
        )
        assertEquals("Séance active", active.statusShort)
        assertEquals("PULL en cours • 7/18", active.statusLong)
        assertEquals(R.drawable.widget_cta_active, active.ctaBg)
        assertEquals(ObsidianColors.SuccessLight, active.ctaTextColor)
        assertEquals("PULL 7/18", active.ctaCompact)
        assertEquals("Reprendre PULL • 7/18", active.ctaStandard)
    }

    @Test
    fun resolveVisualTokensUsesCompactLabelsForUlulWhileKeepingFullLabelsInStandard() {
        val ululNext = WidgetDashboardSummary(
            nextWorkoutIdx = 4,
            nextWorkoutShortTab = "UPPER A",
            nextWorkoutTitle = "SÉANCE 1 : UPPER A",
            nextWorkoutSubTab = "7 Exos • 21 S.",
            isSessionInProgress = false,
            inProgressDoneSets = 0,
            inProgressTotalSets = 21,
            streakWeeks = 5,
            streakStatus = StreakStatus.SECURED_THIS_WEEK,
            sessionsThisWeek = 1,
            completedWorkoutIndicesThisWeek = setOf(7),
            lastSessionDateLabel = "10/12/26",
            activeProgramId = "ul_ul"
        )
        val tokensNext = resolveVisualTokens(ululNext)
        assertEquals("UP A →", tokensNext.ctaCompact)
        assertEquals("Prochaine : UPPER A →", tokensNext.ctaStandard)

        val ululActive = ululNext.copy(
            nextWorkoutIdx = 5,
            nextWorkoutShortTab = "LOWER A",
            isSessionInProgress = true,
            inProgressDoneSets = 7,
            inProgressTotalSets = 18
        )
        val tokensActive = resolveVisualTokens(ululActive)
        assertEquals("LOW A 7/18", tokensActive.ctaCompact)
        assertEquals("Reprendre LOWER A • 7/18", tokensActive.ctaStandard)
        assertEquals("LOWER A en cours • 7/18", tokensActive.statusLong)
    }

    @Test
    fun formatTonnageFormatsZeroNegativeKgAndTons() {
        assertEquals("0 kg", MetricFormatters.formatTonnage(0.0))
        assertEquals("0 kg", MetricFormatters.formatTonnage(-150.0))
        assertEquals("845 kg", MetricFormatters.formatTonnage(845.4))
        val tons = MetricFormatters.formatTonnage(12450.0)
        assertTrue("Expected 12,5 t or 12,4 t, got $tons", tons == "12,5 t" || tons == "12,4 t")
    }
}
