package com.meditrack.app.screens

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.meditrack.app.MainActivity
import com.meditrack.app.MediTrackApp
import com.meditrack.app.data.DoseLog
import com.meditrack.app.data.DoseStatus
import com.meditrack.app.data.MealInstruction
import com.meditrack.app.data.Medicine
import com.meditrack.app.data.MedicineForm
import com.meditrack.app.data.ScheduleType
import com.meditrack.app.data.Treatment
import com.meditrack.app.data.UserProfile
import com.meditrack.app.data.TreatmentCategory
import com.meditrack.app.ui.theme.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Renders the real app on the JVM so the design can be reviewed without a device. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class ScreenshotTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun seed(theme: ThemeMode) = runBlocking {
        val app = ApplicationProvider.getApplicationContext<MediTrackApp>()
        val c = app.container
        c.settings.updateAppearance { it.copy(themeMode = theme) }
        c.settings.setProfileName("Asha Rao")
        val repo = c.repository
        val today = LocalDate.now().toEpochDay()
        val neuro = repo.saveTreatment(Treatment(name = "Migraine care", category = TreatmentCategory.NEUROLOGY, doctor = "Dr. Mehta", startDay = today - 20))
        val eye = repo.saveTreatment(Treatment(name = "Dry eye", category = TreatmentCategory.EYE, doctor = "Dr. Iyer", startDay = today - 10))
        val skin = repo.saveTreatment(Treatment(name = "Eczema", category = TreatmentCategory.SKIN, startDay = today - 5))
        val topi = repo.saveMedicine(Medicine(treatmentId = neuro, name = "Topiramate", dosage = "25 mg", meal = MealInstruction.AFTER_MEAL, times = listOf(8 * 60, 20 * 60), startDay = today - 20, photoPath = samplePhoto(app)))
        repo.saveMedicine(Medicine(treatmentId = neuro, name = "Magnesium", dosage = "250 mg", meal = MealInstruction.WITH_MEAL, times = listOf(13 * 60), startDay = today - 20))
        repo.saveMedicine(Medicine(name = "Vitamin D3", dosage = "1000 IU", scheduleType = ScheduleType.ONCE_DAILY, startDay = today - 20))
        val drops = repo.saveMedicine(Medicine(treatmentId = eye, name = "Lubricating drops", dosage = "1 drop", form = MedicineForm.DROPS, scheduleType = ScheduleType.APPLICATIONS, applicationsPerDay = 4, startDay = today - 10))
        repo.saveMedicine(Medicine(treatmentId = skin, name = "Mometasone cream", dosage = "Thin layer", form = MedicineForm.CREAM, scheduleType = ScheduleType.APPLICATIONS, applicationsPerDay = 2, startDay = today - 5))
        val db = c.database.doseLogDao()
        db.upsert(DoseLog(medicineId = topi, epochDay = today, slot = 8 * 60, status = DoseStatus.TAKEN))
        db.upsert(DoseLog(medicineId = drops, epochDay = today, slot = 0, status = DoseStatus.TAKEN))
        for (d in 1..6) {
            db.upsert(DoseLog(medicineId = topi, epochDay = today - d, slot = 8 * 60, status = DoseStatus.TAKEN))
            if (d != 3) db.upsert(DoseLog(medicineId = topi, epochDay = today - d, slot = 20 * 60, status = DoseStatus.TAKEN))
        }
    }

    /** A stand-in "photo": a blister strip with two white tablets. */
    private fun samplePhoto(context: android.content.Context): String {
        val bmp = android.graphics.Bitmap.createBitmap(400, 400, android.graphics.Bitmap.Config.ARGB_8888)
        val cv = android.graphics.Canvas(bmp)
        cv.drawColor(0xFF9FB8D0.toInt())
        val foil = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE3E8EE.toInt() }
        cv.drawRoundRect(60f, 90f, 340f, 310f, 36f, 36f, foil)
        val pill = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
        val shade = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0x22000000 }
        listOf(150f, 250f).forEach { x ->
            cv.drawCircle(x + 4f, 204f, 46f, shade)
            cv.drawCircle(x, 200f, 46f, pill)
        }
        val f = java.io.File(java.io.File(context.filesDir, "photos").apply { mkdirs() }, "sample.jpg")
        f.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }
        return f.absolutePath
    }

    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    private fun awaitText(text: String) {
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }


    private fun shot(name: String) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1500)
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }

    /** Runs frames with a little real time between them so DataStore and Room (real threads) can answer. */
    private fun pumpUntil(timeoutMs: Long = 10_000, done: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (!done() && System.currentTimeMillis() < end) {
            compose.mainClock.advanceTimeBy(16)
            Thread.sleep(5)
        }
    }

    private fun welcomeShot(theme: ThemeMode, name: String) {
        compose.mainClock.autoAdvance = false
        runBlocking {
            val settings = ApplicationProvider.getApplicationContext<MediTrackApp>().container.settings
            settings.updateAppearance { it.copy(themeMode = theme) }
            settings.finishOnboarding(UserProfile(name = "Advik"))
        }
        pumpUntil {
            compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Tap to continue", substring = true))
                .fetchSemanticsNodes().isNotEmpty()
        }
        Thread.sleep(300)
        compose.mainClock.advanceTimeBy(2100)
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }

    @Test
    fun onboarding() {
        runBlocking {
            val settings = ApplicationProvider.getApplicationContext<MediTrackApp>().container.settings
            settings.updateAppearance { it.copy(themeMode = ThemeMode.LIGHT) }
            settings.resetOnboarding() // DataStore outlives a single test in the same JVM
        }
        awaitText("Get started")
        compose.mainClock.advanceTimeBy(3000)
        shot("15_onboarding_intro")
        compose.onNodeWithText("Get started").performClick()
        compose.onNodeWithContentDescription("Your first name").performTextInput("Advik")
        shot("16_onboarding_name")
        compose.onNodeWithText("Continue").performClick()
        awaitText("Nice to meet you, Advik")
        compose.onNodeWithText("Male").performClick()
        shot("17_onboarding_details")
        compose.onNodeWithText("Skip for now").performClick()
        awaitText("Today")
        shot("18_after_onboarding_today")
    }

    @Test
    fun welcomeLight() = welcomeShot(ThemeMode.LIGHT, "00_welcome_light")

    @Test
    fun welcomeDark() = welcomeShot(ThemeMode.DARK, "00_welcome_dark")

    @Test
    fun lightTour() {
        seed(ThemeMode.LIGHT)
        awaitText("Pending")
        shot("01_today_light")
        compose.onNodeWithText("Treatments").performClick(); shot("02_treatments_light")
        compose.onNodeWithText("Migraine care").performClick(); shot("03_treatment_detail_light")
        compose.activity.onBackPressedDispatcher.onBackPressed()
        compose.onNodeWithText("History").performClick(); shot("04_history_light")
        compose.onNodeWithText("Settings").performClick(); shot("05_settings_light")
        repeat(5) { compose.onRoot().performTouchInput { swipeUp() } }
        shot("14_settings_bottom_light")
        compose.onNodeWithText("About MediTrack").performClick(); shot("12_about_light")
        repeat(4) { compose.onRoot().performTouchInput { swipeUp() } }
        shot("13_about_bottom_light")
        compose.activity.onBackPressedDispatcher.onBackPressed()
        compose.onNodeWithText("Today").performClick()
        awaitText("Pending")
        compose.onNodeWithContentDescription("Add medicine").performClick()
        awaitText("New medicine")
        shot("09_add_medicine_light")
        compose.onNodeWithText("2").performClick()
        compose.onNodeWithText("How many times a day").performTouchInput { swipeUp() }
        shot("19_schedule_two_doses")
        compose.onNodeWithText("3").performClick()
        shot("20_schedule_three_doses")
        compose.onNodeWithText("4+").performClick()
        shot("21_schedule_four_doses")
        compose.onNodeWithText("Cancel").performClick()
        awaitText("Pending")
        compose.onAllNodesWithText("Topiramate")[0].performClick()
        awaitText("Mark as not taken")
        compose.waitForIdle(); compose.mainClock.advanceTimeBy(1500)
        com.github.takahirom.roborazzi.captureScreenRoboImage("screenshots/22_dose_detail_photo.png")
    }

    @Test
    fun darkTour() {
        seed(ThemeMode.DARK)
        awaitText("Pending")
        shot("06_today_dark")
        compose.onNodeWithText("Treatments").performClick(); shot("07_treatments_dark")
        compose.onNodeWithText("Settings").performClick(); shot("08_settings_dark")
        compose.onNodeWithText("History").performClick(); shot("10_history_dark")
    }
}
