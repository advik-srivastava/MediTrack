package com.meditrack.app.data

import com.meditrack.app.alarm.AlarmScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate

/**
 * Single source of truth for treatments, medicines and dose logs.
 * Today, Treatment detail, History and the SOS alarm all read through here,
 * and every write re-plans the next alarm.
 */
class MedRepository(
    private val db: AppDatabase,
    private val scheduler: AlarmScheduler,
) {
    private val treatmentDao = db.treatmentDao()
    private val medicineDao = db.medicineDao()
    private val logDao = db.doseLogDao()

    val treatments: Flow<List<Treatment>> = treatmentDao.observeAll()
    val medicines: Flow<List<Medicine>> = medicineDao.observeAll()

    fun observeTreatment(id: Long): Flow<Treatment?> = treatmentDao.observe(id)

    fun observeDay(date: LocalDate): Flow<DayPlan> =
        combine(medicines, treatments, logDao.observeDay(date.toEpochDay())) { meds, trs, logs ->
            buildDayPlan(date, meds, trs, logs)
        }

    suspend fun dayPlan(date: LocalDate): DayPlan =
        buildDayPlan(date, medicineDao.getAll(), treatmentDao.getAll(), logDao.getDay(date.toEpochDay()))

    /** Day plans from [from] to [to] inclusive, newest first. */
    fun observeHistory(from: LocalDate, to: LocalDate): Flow<List<DayPlan>> =
        combine(medicines, treatments, logDao.observeRange(from.toEpochDay(), to.toEpochDay())) { meds, trs, logs ->
            generateSequence(to) { it.minusDays(1) }
                .takeWhile { !it.isBefore(from) }
                .map { buildDayPlan(it, meds, trs, logs) }
                .toList()
        }

    // region Doses

    suspend fun setDose(item: DoseItem, status: DoseStatus?) {
        if (status == null) {
            logDao.delete(item.medicine.id, item.epochDay, item.slot)
        } else {
            logDao.upsert(DoseLog(medicineId = item.medicine.id, epochDay = item.epochDay, slot = item.slot, status = status))
        }
        scheduler.rescheduleAll()
    }

    suspend fun toggleDose(item: DoseItem) = setDose(item, if (item.isTaken) null else DoseStatus.TAKEN)

    suspend fun markAllTaken(items: List<DoseItem>) {
        items.filter { !it.isTaken }.forEach {
            logDao.upsert(DoseLog(medicineId = it.medicine.id, epochDay = it.epochDay, slot = it.slot, status = DoseStatus.TAKEN))
        }
        scheduler.rescheduleAll()
    }

    /** Logs one more application, or removes the latest when [increment] is false. */
    suspend fun changeApplications(item: ApplicationsItem, increment: Boolean) {
        val used = item.logs.map { it.slot }.toSet()
        if (increment) {
            val slot = (0 until item.total).firstOrNull { it !in used } ?: return
            logDao.upsert(DoseLog(medicineId = item.medicine.id, epochDay = item.epochDay, slot = slot, status = DoseStatus.TAKEN))
        } else {
            val slot = used.maxOrNull() ?: return
            logDao.delete(item.medicine.id, item.epochDay, slot)
        }
    }

    // endregion

    // region Medicines

    suspend fun getMedicine(id: Long): Medicine? = medicineDao.get(id)

    suspend fun saveMedicine(medicine: Medicine): Long {
        val clean = medicine.copy(name = medicine.name.trim(), times = medicine.times.distinct().sorted())
        val id = if (clean.id == 0L) medicineDao.insert(clean) else clean.id.also { medicineDao.update(clean) }
        scheduler.rescheduleAll()
        return id
    }

    suspend fun deleteMedicine(medicine: Medicine) {
        medicineDao.delete(medicine)
        scheduler.rescheduleAll()
    }

    // endregion

    // region Treatments

    suspend fun getTreatment(id: Long): Treatment? = treatmentDao.get(id)

    suspend fun saveTreatment(treatment: Treatment): Long {
        val clean = treatment.copy(name = treatment.name.trim(), doctor = treatment.doctor.trim())
        val id = if (clean.id == 0L) treatmentDao.insert(clean) else clean.id.also { treatmentDao.update(clean) }
        scheduler.rescheduleAll()
        return id
    }

    /** Deletes the treatment; its medicines are kept and become unassigned unless [deleteMedicines]. */
    suspend fun deleteTreatment(treatment: Treatment, deleteMedicines: Boolean) {
        if (deleteMedicines) medicineDao.getForTreatment(treatment.id).forEach { medicineDao.delete(it) }
        treatmentDao.delete(treatment)
        scheduler.rescheduleAll()
    }

    // endregion
}
