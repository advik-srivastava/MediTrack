package com.meditrack.app.screens

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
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

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class AlarmScreenshotTest {
    init {
        // Seed before the activity launches: two doses due a few minutes and 40 minutes ago.
        runBlocking {
            val app = ApplicationProvider.getApplicationContext<MediTrackApp>()
            val repo = app.container.repository
            val now = LocalTime.now().let { it.hour * 60 + it.minute }
            val today = LocalDate.now().toEpochDay()
            repo.saveMedicine(Medicine(name = "Topiramate", dosage = "25 mg", meal = MealInstruction.AFTER_MEAL, times = listOf((now - 5).coerceAtLeast(0)), startDay = today))
            repo.saveMedicine(Medicine(name = "Metformin", dosage = "500 mg", meal = MealInstruction.WITH_MEAL, times = listOf((now - 40).coerceAtLeast(0)), startDay = today))
        }
    }

    @get:Rule
    val compose = createAndroidComposeRule<AlarmActivity>()

    @Test
    fun alarm() {
        compose.waitUntil(10_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasText("Topiramate")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(500)
        compose.onRoot().captureRoboImage("screenshots/11_sos_alarm.png")
    }
}
