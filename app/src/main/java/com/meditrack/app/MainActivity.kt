package com.meditrack.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meditrack.app.ui.MediTrackRoot
import com.meditrack.app.ui.screens.OnboardingScreen
import com.meditrack.app.ui.screens.WelcomeScreen
import com.meditrack.app.ui.theme.MediTrackTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = appContainer
        val coldStart = savedInstanceState == null
        setContent {
            // Welcome plays once per launch, not on rotation or theme changes.
            var showWelcome by rememberSaveable { mutableStateOf(coldStart) }
            val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
            val s = settings
            if (s == null) {
                // DataStore answers within a frame; the window background matches the system appearance meanwhile.
                Box(Modifier.fillMaxSize())
                return@setContent
            }
            MediTrackTheme(s.appearance) {
                val dark = MediTrackTheme.colors.isDark
                LaunchedEffect(dark) {
                    val style = if (dark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                }
                Box(Modifier.fillMaxSize().background(MediTrackTheme.colors.background)) {
                    androidx.compose.animation.Crossfade(s.onboarded, label = "onboarding") { onboarded ->
                        if (!onboarded) {
                            // First launch: intro and setup. When it's saved, the greeting below plays with their name.
                            OnboardingScreen(onDone = { showWelcome = true })
                        } else {
                            Box(Modifier.fillMaxSize()) {
                                MediTrackRoot()
                                AnimatedVisibility(
                                    visible = showWelcome,
                                    enter = androidx.compose.animation.EnterTransition.None,
                                    exit = fadeOut(tween(450)) + scaleOut(tween(450), targetScale = 1.08f),
                                ) {
                                    WelcomeScreen(name = s.profileName, onFinished = { showWelcome = false })
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        com.meditrack.app.alarm.AlarmService.appInForeground = true
    }

    override fun onStop() {
        super.onStop()
        com.meditrack.app.alarm.AlarmService.appInForeground = false
    }
}
