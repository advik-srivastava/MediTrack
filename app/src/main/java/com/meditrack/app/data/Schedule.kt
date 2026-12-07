package com.meditrack.app.data

import java.time.LocalDate

/** One scheduled dose of a medicine on a given day. */
data class DoseItem(
    val medicine: Medicine,
    val treatment: Treatment?,
    val epochDay: Long,
    val slot: Int,
    /** Minute of day for fixed-time doses, null otherwise. */
    val minute: Int?,
    val log: DoseLog?,
) {
    val key: String get() = "${medicine.id}-$epochDay-$slot"
    val isTaken: Boolean get() = log?.status == DoseStatus.TAKEN
    val isSkipped: Boolean get() = log?.status == DoseStatus.SKIPPED
    val isResolved: Boolean get() = log != null
}

/** A medicine applied N times a day without fixed times. */
data class ApplicationsItem(
    val medicine: Medicine,
    val treatment: Treatment?,
    val epochDay: Long,
    val total: Int,
    val logs: List<DoseLog>,
) {
    val key: String get() = "app-${medicine.id}-$epochDay"
    val taken: Int get() = logs.count { it.status == DoseStatus.TAKEN }.coerceAtMost(total)
    val isComplete: Boolean get() = taken >= total
}

enum class DaySection(val title: String) {
    MORNING("Morning"),
    AFTERNOON("Afternoon"),
    EVENING("Evening"),
    ONCE_DAILY("Once daily"),
    THROUGHOUT("Throughout the day"),
}

fun sectionForMinute(minute: Int): DaySection = when {
    minute < 12 * 60 -> DaySection.MORNING
    minute < 17 * 60 -> DaySection.AFTERNOON
    else -> DaySection.EVENING
}

data class DayPlan(
    val date: LocalDate,
    val fixed: List<DoseItem>,
    val onceDaily: List<DoseItem>,
    val applications: List<ApplicationsItem>,
) {
    val total: Int get() = fixed.size + onceDaily.size + applications.sumOf { it.total }
    val taken: Int get() = fixed.count { it.isTaken } + onceDaily.count { it.isTaken } + applications.sumOf { it.taken }
    val skipped: Int get() = fixed.count { it.isSkipped } + onceDaily.count { it.isSkipped }
    val pending: Int get() = total - taken - skipped
    val progress: Float get() = if (total == 0) 0f else taken.toFloat() / total
    val isEmpty: Boolean get() = total == 0

    fun fixedIn(section: DaySection): List<DoseItem> = fixed.filter { sectionForMinute(it.minute ?: 0) == section }

    fun filterTreatment(treatmentId: Long?): DayPlan = copy(
        fixed = fixed.filter { it.medicine.treatmentId == treatmentId },
        onceDaily = onceDaily.filter { it.medicine.treatmentId == treatmentId },
        applications = applications.filter { it.medicine.treatmentId == treatmentId },
    )

    /** Earliest unresolved fixed dose that is due now or later; falls back to the earliest overdue one. */
    fun nextDose(nowMinute: Int): DoseItem? {
        val open = fixed.filter { !it.isResolved }
        return open.firstOrNull { (it.minute ?: 0) >= nowMinute } ?: open.firstOrNull()
    }

    fun overdue(nowMinute: Int, graceMinutes: Int = 0): List<DoseItem> =
        fixed.filter { !it.isResolved && (it.minute ?: 0) + graceMinutes <= nowMinute }
}

fun Medicine.isScheduledOn(date: LocalDate): Boolean {
    if (archived) return false
    val day = date.toEpochDay()
    if (day < startDay) return false
    if (endDay != null && day > endDay) return false
    return daysMask and (1 shl (date.dayOfWeek.value - 1)) != 0
}

fun buildDayPlan(
    date: LocalDate,
    medicines: List<Medicine>,
    treatments: List<Treatment>,
    logs: List<DoseLog>,
): DayPlan {
    val day = date.toEpochDay()
    val treatmentById = treatments.associateBy { it.id }
    val logsByMedicine = logs.filter { it.epochDay == day }.groupBy { it.medicineId }
    val fixed = mutableListOf<DoseItem>()
    val once = mutableListOf<DoseItem>()
    val apps = mutableListOf<ApplicationsItem>()
    for (m in medicines) {
        val treatment = m.treatmentId?.let { treatmentById[it] }
        if (treatment?.archived == true) continue
        if (!m.isScheduledOn(date)) continue
        val medLogs = logsByMedicine[m.id].orEmpty()
        when (m.scheduleType) {
            ScheduleType.FIXED_TIMES -> m.times.distinct().sorted().forEach { minute ->
                fixed += DoseItem(m, treatment, day, minute, minute, medLogs.firstOrNull { it.slot == minute })
            }
            ScheduleType.ONCE_DAILY ->
                once += DoseItem(m, treatment, day, 0, null, medLogs.firstOrNull { it.slot == 0 })
            ScheduleType.APPLICATIONS -> if (m.applicationsPerDay > 0) {
                apps += ApplicationsItem(m, treatment, day, m.applicationsPerDay, medLogs)
            }
        }
    }
    return DayPlan(
        date = date,
        fixed = fixed.sortedWith(compareBy({ it.minute }, { it.medicine.name.lowercase() })),
        onceDaily = once.sortedBy { it.medicine.name.lowercase() },
        applications = apps.sortedBy { it.medicine.name.lowercase() },
    )
}
