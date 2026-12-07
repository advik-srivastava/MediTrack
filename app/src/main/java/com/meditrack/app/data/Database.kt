package com.meditrack.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

class Converters {
    @TypeConverter
    fun fromIntList(value: List<Int>): String = value.joinToString(",")

    @TypeConverter
    fun toIntList(value: String): List<Int> =
        if (value.isBlank()) emptyList() else value.split(",").mapNotNull { it.trim().toIntOrNull() }
}

@Dao
interface TreatmentDao {
    @Query("SELECT * FROM treatments ORDER BY archived, name COLLATE NOCASE")
    fun observeAll(): Flow<List<Treatment>>

    @Query("SELECT * FROM treatments")
    suspend fun getAll(): List<Treatment>

    @Query("SELECT * FROM treatments WHERE id = :id")
    fun observe(id: Long): Flow<Treatment?>

    @Query("SELECT * FROM treatments WHERE id = :id")
    suspend fun get(id: Long): Treatment?

    @Insert
    suspend fun insert(treatment: Treatment): Long

    @Update
    suspend fun update(treatment: Treatment)

    @Delete
    suspend fun delete(treatment: Treatment)
}

@Dao
interface MedicineDao {
    @Query("SELECT * FROM medicines ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<Medicine>>

    @Query("SELECT * FROM medicines")
    suspend fun getAll(): List<Medicine>

    @Query("SELECT * FROM medicines WHERE id = :id")
    suspend fun get(id: Long): Medicine?

    @Query("SELECT * FROM medicines WHERE treatmentId = :treatmentId")
    suspend fun getForTreatment(treatmentId: Long): List<Medicine>

    @Insert
    suspend fun insert(medicine: Medicine): Long

    @Update
    suspend fun update(medicine: Medicine)

    @Delete
    suspend fun delete(medicine: Medicine)
}

@Dao
interface DoseLogDao {
    @Query("SELECT * FROM dose_logs WHERE epochDay = :day")
    fun observeDay(day: Long): Flow<List<DoseLog>>

    @Query("SELECT * FROM dose_logs WHERE epochDay = :day")
    suspend fun getDay(day: Long): List<DoseLog>

    @Query("SELECT * FROM dose_logs WHERE epochDay BETWEEN :from AND :to")
    fun observeRange(from: Long, to: Long): Flow<List<DoseLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(log: DoseLog)

    @Query("DELETE FROM dose_logs WHERE medicineId = :medicineId AND epochDay = :day AND slot = :slot")
    suspend fun delete(medicineId: Long, day: Long, slot: Int)
}

@Database(
    entities = [Treatment::class, Medicine::class, DoseLog::class],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun treatmentDao(): TreatmentDao
    abstract fun medicineDao(): MedicineDao
    abstract fun doseLogDao(): DoseLogDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "meditrack.db")
                .addMigrations(MIGRATION_1_2)
                .build()

        /** 1.4.0: optional medicine photo. */
        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE medicines ADD COLUMN photoPath TEXT")
            }
        }
    }
}
