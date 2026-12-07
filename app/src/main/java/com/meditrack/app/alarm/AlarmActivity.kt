package com.meditrack.app.alarm

import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meditrack.app.appContainer
import com.meditrack.app.data.AppSettings
import com.meditrack.app.ui.screens.AlarmScreen
import com.meditrack.app.ui.theme.MediTrackTheme

/**
 * Full-screen SOS. Shown over the lock screen through the standard showWhenLocked flag;
 * it never dismisses or bypasses the keyguard.
 */
class AlarmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        val test = intent.getBooleanExtra(EXTRA_TEST, false)
        val container = appContainer
        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            MediTrackTheme(settings.appearance, forceDark = true) {
                AlarmScreen(test = test, onFinish = { finish() })
            }
        }
    }

    override fun onStart() {
        super.onStart()
        AlarmService.appInForeground = true
    }

    override fun onStop() {
        super.onStop()
        AlarmService.appInForeground = false
    }

    companion object {
        const val EXTRA_TEST = "test"
    }
}
