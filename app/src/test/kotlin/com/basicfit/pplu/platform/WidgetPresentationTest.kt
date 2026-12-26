package com.basicfit.pplu.platform

import com.basicfit.pplu.R
import com.basicfit.pplu.domain.logic.MetricFormatters
import com.basicfit.pplu.domain.model.StreakStatus
import com.basicfit.pplu.domain.model.WidgetDashboardSummary
import com.basicfit.pplu.platform.widget.WidgetPillStatus
import com.basicfit.pplu.platform.widget.WidgetSizeBucket
import com.basicfit.pplu.platform.widget.buildWidgetTexts
import com.basicfit.pplu.platform.widget.buildWidgetWeekdays
import com.basicfit.pplu.platform.widget.buildWidgetWorkoutPills
import com.basicfit.pplu.platform.widget.resolveVisualTokens
import com.basicfit.pplu.platform.widget.resolveWidgetSizeBucket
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

    @Test
    fun widgetSizeBucketsPillsWeekdaysAndTextsCoverAllFormatsAndPrograms() {
        assertEquals(WidgetSizeBucket.EXPRESS, resolveWidgetSizeBucket(240f, 56f))
        assertEquals(WidgetSizeBucket.EXPRESS, resolveWidgetSizeBucket(240f, 104f))
        assertEquals(WidgetSizeBucket.SQUARE, resolveWidgetSizeBucket(204f, 105f))
        assertEquals(WidgetSizeBucket.STANDARD, resolveWidgetSizeBucket(205f, 194f))
        assertEquals(WidgetSizeBucket.LARGE, resolveWidgetSizeBucket(205f, 195f))

        val ppluSummary = summary(StreakStatus.SECURED_THIS_WEEK)
        val ppluPills = buildWidgetWorkoutPills(ppluSummary)
        assertEquals(4, ppluPills.size)
        assertEquals(WidgetPillStatus.DONE, ppluPills[0].status)
        assertTrue(ppluPills[0].standardText.startsWith("✓ "))
        assertEquals(WidgetPillStatus.NEXT, ppluPills[1].status)
        assertEquals(WidgetPillStatus.IDLE, ppluPills[2].status)

        val weekdays = buildWidgetWeekdays(ppluSummary)
        assertEquals(7, weekdays.size)
        assertTrue(weekdays[0].trained)
        assertEquals("✓", weekdays[0].checkMark)
        assertEquals(R.drawable.widget_day_done, weekdays[0].circleBgRes)
        assertTrue(weekdays[4].isToday)
        assertEquals(R.drawable.widget_day_today, weekdays[4].circleBgRes)
        assertEquals(R.drawable.widget_day_idle, weekdays[6].circleBgRes)
        assertEquals("", weekdays[6].checkMark)

        val ppluTexts = buildWidgetTexts(ppluSummary)
        assertEquals("PPL + U", ppluTexts.programBadge)
        assertEquals("3 sem.", ppluTexts.streakCompact)
        assertEquals("3 semaines", ppluTexts.streakStandard)
        assertEquals("3 sem. de série", ppluTexts.streakLarge)
        assertEquals("2/4", ppluTexts.weeklyRatio)
        assertEquals("2/4 sem.", ppluTexts.weeklyRatioCompact)
        assertEquals("Prochaine séance", ppluTexts.largeCtaEyebrow)
        assertEquals("PULL • Épaisseur & Largeur", ppluTexts.largeCtaDetail)

        val ululActive = ppluSummary.copy(
            activeProgramId = "ul_ul",
            nextWorkoutIdx = 5,
            nextWorkoutShortTab = "LOWER A",
            nextWorkoutSubTab = "",
            streakWeeks = 1,
            isSessionInProgress = true,
            inProgressDoneSets = 8,
            inProgressTotalSets = 18,
            completedWorkoutIndicesThisWeek = setOf(4),
            weeklySessionsTarget = 0
        )
        val ululPills = buildWidgetWorkoutPills(ululActive)
        assertEquals(4, ululPills.size)
        assertEquals(WidgetPillStatus.DONE, ululPills[0].status)
        assertEquals(WidgetPillStatus.NEXT, ululPills[1].status)

        val ululTexts = buildWidgetTexts(ululActive)
        assertEquals("UL + UL", ululTexts.programBadge)
        assertEquals("1 semaine", ululTexts.streakStandard)
        assertEquals("2/1", ululTexts.weeklyRatio)
        assertEquals("Séance en cours", ululTexts.largeCtaEyebrow)
        assertEquals("LOWER A • 8/18 séries", ululTexts.largeCtaDetail)

        val noSubTab = ululActive.copy(isSessionInProgress = false, nextWorkoutSubTab = "")
        assertEquals("LOWER A", buildWidgetTexts(noSubTab).largeCtaDetail)
    }
}
