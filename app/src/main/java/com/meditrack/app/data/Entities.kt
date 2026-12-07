package com.meditrack.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class TreatmentCategory(val label: String) {
    GENERAL("General"),
    NEUROLOGY("Neurology"),
    SKIN("Skin"),
    ENT("ENT"),
    EYE("Eye"),
    HEART("Heart"),
    RESPIRATORY("Respiratory"),
    DIGESTIVE("Digestive"),
    BONES("Bones & joints"),
    DIABETES("Diabetes"),
}

enum class MedicineForm(val label: String) {
    TABLET("Tablet"), CAPSULE("Capsule"), LIQUID("Liquid"), DROPS("Drops"),
    CREAM("Cream or ointment"), INHALER("Inhaler"), SPRAY("Spray"),
    INJECTION("Injection"), OTHER("Other"),
}

enum class MealInstruction(val label: String) {
    NONE("Any time"),
    BEFORE_MEAL("Before food"),
    AFTER_MEAL("After food"),
    WITH_MEAL("With food"),
    EMPTY_STOMACH("Empty stomach"),
    BEDTIME("At bedtime"),
}

enum class ScheduleType {
    /** Taken at specific clock times; each time rings an alarm. */
    FIXED_TIMES,

    /** Taken once at any point in the day; no alarm. */
    ONCE_DAILY,

    /** Applied a number of times per day without fixed times (drops, creams). */
    APPLICATIONS,
}

enum class DoseStatus { TAKEN, SKIPPED }

@Entity(tableName = "treatments")
data class Treatment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: TreatmentCategory,
    val doctor: String = "",
    val notes: String = "",
    val startDay: Long,
    val endDay: Long? = null,
    val archived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "medicines",
    foreignKeys = [
        ForeignKey(
            entity = Treatment::class,
            parentColumns = ["id"],
            childColumns = ["treatmentId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("treatmentId")],
)
data class Medicine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val treatmentId: Long? = null,
    val name: String,
    val dosage: String = "",
    val form: MedicineForm = MedicineForm.TABLET,
    val meal: MealInstruction = MealInstruction.NONE,
    val scheduleType: ScheduleType = ScheduleType.FIXED_TIMES,
    /** Minutes after midnight, sorted. Used by [ScheduleType.FIXED_TIMES]. */
    val times: List<Int> = emptyList(),
    /** Used by [ScheduleType.APPLICATIONS]. */
    val applicationsPerDay: Int = 0,
    /** Bit 0 = Monday … bit 6 = Sunday. 127 = every day. */
    val daysMask: Int = EVERY_DAY,
    val startDay: Long,
    val endDay: Long? = null,
    val notes: String = "",
    /** When true, fixed-time doses ring the SOS alarm. */
    val alarmEnabled: Boolean = true,
    val archived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    /** Absolute path of a small JPEG in app-private storage, so the pill is easy to recognise. */
    val photoPath: String? = null,
) {
    companion object {
        const val EVERY_DAY = 0b1111111
    }
}

@Entity(
    tableName = "dose_logs",
    foreignKeys = [
        ForeignKey(
            entity = Medicine::class,
            parentColumns = ["id"],
            childColumns = ["medicineId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["medicineId", "epochDay", "slot"], unique = true),
        Index("epochDay"),
    ],
)
data class DoseLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val medicineId: Long,
    val epochDay: Long,
    /**
     * FIXED_TIMES: minute of day of the scheduled dose.
     * ONCE_DAILY: 0.
     * APPLICATIONS: application index (0-based).
     */
    val slot: Int,
    val status: DoseStatus,
    val loggedAt: Long = System.currentTimeMillis(),
)
