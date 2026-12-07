package com.meditrack.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AlarmOn
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meditrack.app.appContainer
import com.meditrack.app.data.UserProfile
import com.meditrack.app.ui.ProfileDetailsFields
import com.meditrack.app.ui.components.CircleIconButton
import com.meditrack.app.ui.components.IconTile
import com.meditrack.app.ui.components.PrimaryButton
import com.meditrack.app.ui.components.TextAction
import com.meditrack.app.ui.rememberProfileDraft
import com.meditrack.app.ui.theme.AppShapes
import com.meditrack.app.ui.theme.AppSpacing
import com.meditrack.app.ui.theme.MediTrackTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * First launch only: an animated intro, then the user's name (required), then optional details.
 * [onDone] runs after everything is saved; the app then greets the user by name.
 */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val c = MediTrackTheme.colors
    val animate = MediTrackTheme.motion.enabled
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by rememberSaveable { mutableIntStateOf(0) }
    val draft = rememberProfileDraft(UserProfile())

    fun finish() = scope.launch {
        context.appContainer.settings.finishOnboarding(draft.toProfile())
        onDone()
    }

    BackHandler(enabled = step > 0) { step-- }

    Box(
        Modifier
            .fillMaxSize()
            .background(c.background),
    ) {
        AmbientGlow(animate)
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val forward = targetState > initialState
                val d = if (animate) 380 else 0
                (slideInHorizontally(tween(d)) { w -> if (forward) w / 4 else -w / 4 } + fadeIn(tween(d)))
                    .togetherWith(slideOutHorizontally(tween(d)) { w -> if (forward) -w / 4 else w / 4 } + fadeOut(tween(d / 2)))
            },
            label = "onboarding",
        ) { s ->
            when (s) {
                0 -> IntroStep(onStart = { step = 1 })
                1 -> StepScaffold(
                    step = 1,
                    onBack = { step = 0 },
                    primary = "Continue",
                    primaryEnabled = draft.name.isNotBlank(),
                    onPrimary = { step = 2 },
                ) {
                    StepTitle("What should we call you?", "We'll use your name to greet you. It stays on this phone.")
                    Spacer(Modifier.height(32.dp))
                    BigNameField(draft.name, { draft.name = it.take(40) }, onDone = { if (draft.name.isNotBlank()) step = 2 })
                }
                else -> StepScaffold(
                    step = 2,
                    onBack = { step = 1 },
                    primary = "Finish",
                    primaryEnabled = draft.isValid,
                    onPrimary = { finish() },
                    secondary = "Skip for now",
                    onSecondary = {
                        draft.gender = null; draft.age = ""; draft.height = ""; draft.weight = ""
                        finish()
                    },
                ) {
                    val first = draft.name.trim().substringBefore(' ')
                    StepTitle(
                        "Nice to meet you, $first",
                        "A few details complete your profile. They're all optional, and you can add them later in Settings.",
                    )
                    Spacer(Modifier.height(28.dp))
                    ProfileDetailsFields(draft)
                }
            }
        }
    }
}

// region Intro

@Composable
private fun IntroStep(onStart: () -> Unit) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val animate = MediTrackTheme.motion.enabled

    val mark = remember { Animatable(if (animate) 0f else 1f) }
    val pulse = remember { Animatable(if (animate) 0f else 1f) }
    val title = remember { Animatable(if (animate) 0f else 1f) }
    val rows = remember { List(3) { Animatable(if (animate) 0f else 1f) } }
    val cta = remember { Animatable(if (animate) 0f else 1f) }

    LaunchedEffect(Unit) {
        if (!animate) return@LaunchedEffect
        launch { mark.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow)) }
        launch { delay(250); pulse.animateTo(1f, tween(1400, easing = FastOutSlowInEasing)) }
        delay(350)
        launch { title.animateTo(1f, tween(600, easing = FastOutSlowInEasing)) }
        delay(350)
        rows.forEach { a ->
            launch { a.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) }
            delay(120)
        }
        delay(150)
        cta.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = AppSpacing.screenHorizontal + 8.dp),
    ) {
        Spacer(Modifier.weight(0.8f))
        Box(Modifier.align(Alignment.CenterHorizontally), contentAlignment = Alignment.Center) {
            // Two rings expand out of the mark once, like a heartbeat.
            Canvas(Modifier.size(200.dp)) {
                val base = 52.dp.toPx()
                listOf(0f, 0.25f).forEach { offset ->
                    val p = ((pulse.value - offset) / (1f - offset)).coerceIn(0f, 1f)
                    if (p > 0f && p < 1f) {
                        drawCircle(
                            c.accent.copy(alpha = 0.35f * (1f - p)),
                            radius = base + (size.minDimension / 2f - base) * p,
                            style = Stroke(width = 2.dp.toPx()),
                        )
                    }
                }
            }
            AppMark(
                size = 104.dp,
                modifier = Modifier.graphicsLayer {
                    scaleX = 0.6f + 0.4f * mark.value
                    scaleY = 0.6f + 0.4f * mark.value
                    alpha = mark.value.coerceIn(0f, 1f)
                    rotationZ = (1f - mark.value) * -30f
                },
            )
        }
        Spacer(Modifier.height(20.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = title.value
                    translationY = (1f - title.value) * 16.dp.toPx()
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("WELCOME TO", style = t.captionMedium.copy(letterSpacing = 2.sp), color = c.accent)
            Spacer(Modifier.height(8.dp))
            Text(
                "MediTrack",
                style = t.largeTitle.copy(fontSize = 44.sp, lineHeight = 50.sp),
                color = c.textPrimary,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Your medicines, on time.\nEvery single day.",
                style = t.body.copy(fontSize = 17.sp, lineHeight = 24.sp),
                color = c.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(36.dp))
        val features = listOf(
            Triple(Icons.Outlined.NotificationsActive, "Reminders that ring on time", "Exact alarms, even on the lock screen."),
            Triple(Icons.Outlined.AlarmOn, "An SOS alarm for missed doses", "It keeps ringing until you mark the dose."),
            Triple(Icons.Outlined.Shield, "Private by design", "No account. Everything stays on your phone."),
        )
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            features.forEachIndexed { i, (icon, head, body) ->
                FeatureRow(
                    icon, head, body,
                    Modifier.graphicsLayer {
                        alpha = rows[i].value.coerceIn(0f, 1f)
                        translationX = (1f - rows[i].value) * 24.dp.toPx()
                    },
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Column(
            Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
                .graphicsLayer {
                    alpha = cta.value
                    translationY = (1f - cta.value) * 12.dp.toPx()
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PrimaryButton("Get started", onStart, Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            Text("Made with ❤️ by $STUDIO_NAME", style = t.caption, color = c.textSecondary)
        }
    }
}

@Composable
private fun FeatureRow(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconTile(icon, c.accent, size = 44.dp)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = t.headline, color = c.textPrimary)
            Spacer(Modifier.height(2.dp))
            Text(body, style = t.secondary, color = c.textSecondary)
        }
    }
}

/** Two soft accent glows that drift a little while onboarding is open. */
@Composable
private fun AmbientGlow(animate: Boolean) {
    val c = MediTrackTheme.colors
    val drift = remember { Animatable(0f) }
    LaunchedEffect(animate) { if (animate) drift.animateTo(1f, tween(6000, easing = LinearEasing)) }
    val strength = if (c.isDark) 0.22f else 0.14f
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val a = Offset(w * (0.15f + 0.1f * drift.value), h * (0.12f + 0.04f * drift.value))
        val b = Offset(w * (0.95f - 0.1f * drift.value), h * (0.55f - 0.05f * drift.value))
        drawCircle(Brush.radialGradient(listOf(c.accent.copy(alpha = strength), Color.Transparent), a, w * 0.8f), w * 0.8f, a)
        drawCircle(Brush.radialGradient(listOf(c.info.copy(alpha = strength * 0.6f), Color.Transparent), b, w * 0.7f), w * 0.7f, b)
    }
}

// endregion

// region Steps

@Composable
private fun StepScaffold(
    step: Int,
    onBack: () -> Unit,
    primary: String,
    primaryEnabled: Boolean,
    onPrimary: () -> Unit,
    secondary: String? = null,
    onSecondary: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack, filled = false)
            Spacer(Modifier.weight(1f))
            StepDots(current = step, total = 2)
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.width(48.dp)) // balances the back button so the dots sit centred
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppSpacing.screenHorizontal)
                .padding(top = 16.dp, bottom = 24.dp),
            content = content,
        )
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.screenHorizontal)
                .padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PrimaryButton(primary, onPrimary, Modifier.fillMaxWidth(), enabled = primaryEnabled)
            if (secondary != null) {
                Spacer(Modifier.height(4.dp))
                TextAction(secondary, onSecondary)
            }
        }
    }
}

@Composable
private fun StepDots(current: Int, total: Int) {
    val c = MediTrackTheme.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.semantics { contentDescription = "Step $current of $total" },
    ) {
        for (i in 1..total) {
            val active = i <= current
            val width by animateDpAsState(if (i == current) 28.dp else 8.dp, tween(300), label = "dot")
            val color by animateColorAsState(if (active) c.accent else c.fill, tween(300), label = "dotColor")
            Box(
                Modifier
                    .size(width = width, height = 8.dp)
                    .clip(AppShapes.pill)
                    .background(color),
            )
        }
    }
}

@Composable
private fun StepTitle(title: String, subtitle: String) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    Text(title, style = t.largeTitle.copy(fontSize = 30.sp, lineHeight = 36.sp), color = c.textPrimary, modifier = Modifier.semantics { heading() })
    Spacer(Modifier.height(10.dp))
    Text(subtitle, style = t.body, color = c.textSecondary)
}

@Composable
private fun BigNameField(value: String, onChange: (String) -> Unit, onDone: () -> Unit) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(400); runCatching { focus.requestFocus() } }
    Box(
        Modifier
            .fillMaxWidth()
            .clip(AppShapes.card)
            .background(com.meditrack.app.ui.components.groupBackground())
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = t.title.copy(color = c.textPrimary),
            cursorBrush = SolidColor(c.accent),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { onDone() }),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focus)
                .semantics { contentDescription = "Your first name" },
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text("Your first name", style = t.title, color = c.textSecondary.copy(alpha = 0.6f))
                    inner()
                }
            },
        )
    }
}

// endregion
