package com.meditrack.app.data

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** Builds a real version-1 database from the exported schema, then opens it with the current app. */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    @Test
    fun upgradeFrom1KeepsMedicinesAndAddsPhoto() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val name = "migration-test.db"
        context.deleteDatabase(name)
        val schema = JSONObject(File("schemas/com.meditrack.app.data.AppDatabase/1.json").readText()).getJSONObject("database")

        val db = SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name).apply { parentFile?.mkdirs() }, null)
        val entities = schema.getJSONArray("entities")
        for (i in 0 until entities.length()) {
            val e = entities.getJSONObject(i)
            val table = e.getString("tableName")
            db.execSQL(e.getString("createSql").replace("\${TABLE_NAME}", table))
            e.optJSONArray("indices")?.let { idx ->
                for (j in 0 until idx.length()) db.execSQL(idx.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
            }
        }
        val setup = schema.getJSONArray("setupQueries")
        for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
        db.execSQL(
            "INSERT INTO medicines (id, treatmentId, name, dosage, form, meal, scheduleType, times, applicationsPerDay, daysMask, startDay, endDay, notes, alarmEnabled, archived, createdAt) " +
                "VALUES (1, NULL, 'Topiramate', '25 mg', 'TABLET', 'NONE', 'FIXED_TIMES', '480,1200', 0, 127, 20000, NULL, '', 1, 0, 0)",
        )
        db.version = 1
        db.close()

        val room = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(AppDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
        val med = runBlocking { room.medicineDao().get(1) }!!
        assertEquals("Topiramate", med.name)
        assertEquals(listOf(480, 1200), med.times)
        assertNull(med.photoPath)
        room.close()
    }
}
