package com.meditrack.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ScheduleTest {
    private val monday = LocalDate.of(2026, 12, 7)
    private val day = monday.toEpochDay()

    private fun med(id: Long, times: List<Int> = emptyList(), type: ScheduleType = ScheduleType.FIXED_TIMES, treatmentId: Long? = null, apps: Int = 0, mask: Int = Medicine.EVERY_DAY, start: Long = day, end: Long? = null) =
        Medicine(id = id, name = "M$id", times = times, scheduleType = type, treatmentId = treatmentId, applicationsPerDay = apps, daysMask = mask, startDay = start, endDay = end)

    @Test
    fun groupsFixedDosesIntoMorningAfternoonEvening() {
        val plan = buildDayPlan(monday, listOf(med(1, listOf(8 * 60, 13 * 60, 21 * 60))), emptyList(), emptyList())
        assertEquals(1, plan.fixedIn(DaySection.MORNING).size)
        assertEquals(1, plan.fixedIn(DaySection.AFTERNOON).size)
        assertEquals(1, plan.fixedIn(DaySection.EVENING).size)
        assertEquals(3, plan.total)
    }

    @Test
    fun respectsDaysAndDateRange() {
        val tuesdayOnly = med(1, listOf(480), mask = 0b10)
        val notStarted = med(2, listOf(480), start = day + 1)
        val ended = med(3, listOf(480), start = day - 5, end = day - 1)
        assertFalse(tuesdayOnly.isScheduledOn(monday))
        assertTrue(tuesdayOnly.isScheduledOn(monday.plusDays(1)))
        assertTrue(buildDayPlan(monday, listOf(tuesdayOnly, notStarted, ended), emptyList(), emptyList()).isEmpty)
    }

    @Test
    fun countsTakenSkippedAndApplications() {
        val meds = listOf(med(1, listOf(480, 1200)), med(2, type = ScheduleType.ONCE_DAILY), med(3, type = ScheduleType.APPLICATIONS, apps = 3))
        val logs = listOf(
            DoseLog(medicineId = 1, epochDay = day, slot = 480, status = DoseStatus.TAKEN),
            DoseLog(medicineId = 2, epochDay = day, slot = 0, status = DoseStatus.SKIPPED),
            DoseLog(medicineId = 3, epochDay = day, slot = 0, status = DoseStatus.TAKEN),
            DoseLog(medicineId = 3, epochDay = day, slot = 1, status = DoseStatus.TAKEN),
        )
        val plan = buildDayPlan(monday, meds, emptyList(), logs)
        assertEquals(6, plan.total)
        assertEquals(3, plan.taken)
        assertEquals(1, plan.skipped)
        assertEquals(2, plan.pending)
    }

    @Test
    fun nextDosePrefersUpcomingThenOverdue() {
        val plan = buildDayPlan(monday, listOf(med(1, listOf(480, 840))), emptyList(), emptyList())
        assertEquals(840, plan.nextDose(600)?.minute)
        assertEquals(480, plan.nextDose(900)?.minute)
        assertEquals(listOf(480, 840), plan.overdue(900).map { it.minute })
        val allDone = buildDayPlan(monday, listOf(med(1, listOf(480))), emptyList(), listOf(DoseLog(medicineId = 1, epochDay = day, slot = 480, status = DoseStatus.TAKEN)))
        assertNull(allDone.nextDose(600))
    }

    @Test
    fun filtersByTreatmentAndHidesArchivedTreatments() {
        val eye = Treatment(id = 10, name = "Eye", category = TreatmentCategory.EYE, startDay = day)
        val old = Treatment(id = 11, name = "Old", category = TreatmentCategory.SKIN, startDay = day, archived = true)
        val plan = buildDayPlan(monday, listOf(med(1, listOf(480), treatmentId = 10), med(2, listOf(480), treatmentId = 11), med(3, listOf(480))), listOf(eye, old), emptyList())
        assertEquals(2, plan.total)
        assertEquals(listOf(1L), plan.filterTreatment(10).fixed.map { it.medicine.id })
        assertEquals(listOf(3L), plan.filterTreatment(null).fixed.map { it.medicine.id })
    }
}
