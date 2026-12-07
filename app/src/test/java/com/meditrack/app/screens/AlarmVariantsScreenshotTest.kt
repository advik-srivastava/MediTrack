package com.meditrack.app.screens

import android.content.Intent
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.meditrack.app.MediTrackApp
import com.meditrack.app.alarm.AlarmActivity
import com.meditrack.app.data.MealInstruction
import com.meditrack.app.data.Medicine
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalTime

/** Alarm screen for one medicine with a photo, and for the test alarm. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class AlarmVariantsScreenshotTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private fun launch(test: Boolean): ActivityScenario<AlarmActivity> {
        val app = ApplicationProvider.getApplicationContext<MediTrackApp>()
        return ActivityScenario.launch(Intent(app, AlarmActivity::class.java).putExtra(AlarmActivity.EXTRA_TEST, test))
    }

    private fun capture(name: String) {
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(500)
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }

    @Test
    fun singleDoseWithPhoto() {
        runBlocking {
            val app = ApplicationProvider.getApplicationContext<MediTrackApp>()
            val now = LocalTime.now().let { it.hour * 60 + it.minute }
            val photo = java.io.File(java.io.File(app.filesDir, "photos").apply { mkdirs() }, "strip.jpg")
            val bmp = android.graphics.Bitmap.createBitmap(400, 400, android.graphics.Bitmap.Config.ARGB_8888)
            android.graphics.Canvas(bmp).apply {
                drawColor(0xFFB9C9D8.toInt())
                val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                p.color = 0xFFEEF1F4.toInt(); drawRoundRect(70f, 110f, 330f, 290f, 30f, 30f, p)
                p.color = android.graphics.Color.WHITE; drawCircle(160f, 200f, 44f, p); drawCircle(240f, 200f, 44f, p)
            }
            photo.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }
            app.container.repository.saveMedicine(
                Medicine(
                    name = "Topiramate", dosage = "25 mg", meal = MealInstruction.AFTER_MEAL,
                    times = listOf((now - 3).coerceAtLeast(0)), startDay = LocalDate.now().toEpochDay(),
                    photoPath = photo.absolutePath,
                ),
            )
        }
        launch(test = false).use {
            compose.waitUntil(10_000) { compose.onAllNodes(hasText("Topiramate")).fetchSemanticsNodes().isNotEmpty() }
            capture("23_alarm_single_photo")
        }
    }

    @Test
    fun testAlarm() {
        launch(test = true).use {
            compose.waitUntil(10_000) { compose.onAllNodes(hasText("Test alarm")).fetchSemanticsNodes().isNotEmpty() }
            capture("24_alarm_test")
        }
    }
}
