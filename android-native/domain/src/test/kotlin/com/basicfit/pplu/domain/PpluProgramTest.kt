package com.basicfit.pplu.domain

import com.basicfit.pplu.domain.program.PpluProgram
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PpluProgramTest {

    @Test
    fun programContainsExactWorkoutsAndVariantCounts() {
        assertEquals(4, PpluProgram.workouts.size)
        assertEquals(listOf("push", "pull", "legs", "upper"), PpluProgram.workouts.map { it.id })
        assertEquals(listOf(6, 6, 5, 7), PpluProgram.workouts.map { it.exercises.size })

        PpluProgram.workouts.forEach { w ->
            w.exercises.forEach { ex ->
                assertEquals(3, ex.numSets)
                assertEquals(3, ex.variants.size)
                assertTrue(ex.repMin in 6..10)
                assertTrue(ex.repMax in 8..12)
                assertTrue(ex.restSec in 120..180)
                ex.variants.forEach { v ->
                    assertTrue(v.name.isNotBlank())
                    assertTrue(v.grip.isNotBlank())
                    assertTrue(v.bio.isNotBlank())
                }
            }
        }

        assertEquals(7, PpluProgram.volumeData.size)
        assertEquals(4, PpluProgram.biomechanicsRules.size)
    }
}
