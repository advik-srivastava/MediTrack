package com.meditrack.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meditrack.app.appContainer
import com.meditrack.app.ui.theme.MediTrackTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

fun greetingFor(time: LocalTime = LocalTime.now()): String = when (time.hour) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    in 17..22 -> "Good evening"
    else -> "Up late"
}

/**
 * Personal welcome shown on each cold start: the app mark springs in over a soft accent glow,
 * then "Hi, <name>" writes itself letter by letter with a short line about today's doses.
 * Tap anywhere to skip. With motion off it simply appears and leaves.
 */
@Composable
fun WelcomeScreen(name: String, onFinished: () -> Unit) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val animate = MediTrackTheme.motion.enabled
    val context = LocalContext.current
    val finish by rememberUpdatedState(onFinished)

    val first = name.trim().split(" ").firstOrNull().orEmpty()
    val hello = if (first.isBlank()) "Hi there" else "Hi, $first"
    val greeting = remember { greetingFor() }

    var subtitle by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        subtitle = runCatching {
            val plan = context.appContainer.repository.dayPlan(LocalDate.now())
            when {
                plan.total == 0 -> "Let's set up your medicines."
                plan.pending == 0 -> "Everything's done for today. Nice work."
                plan.pending == 1 -> "Just 1 dose to go today."
                else -> "${plan.pending} doses to go today."
            }
        }.getOrDefault("Let's take care of you today.")
    }

    val glow = remember { Animatable(if (animate) 0f else 1f) }
    val markScale = remember { Animatable(if (animate) 0.55f else 1f) }
    val markAlpha = remember { Animatable(if (animate) 0f else 1f) }
    val eyebrow = remember { Animatable(if (animate) 0f else 1f) }
    val letters = remember(hello) { hello.map { Animatable(if (animate) 0f else 1f) } }
    val wave = remember { Animatable(0f) }
    val tail = remember { Animatable(if (animate) 0f else 1f) }
    val bloom = remember { Animatable(0.9f) }

    LaunchedEffect(hello) {
        if (!animate) {
            delay(1200)
            finish()
            return@LaunchedEffect
        }
        launch { glow.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
        // The glow keeps opening slowly for the whole greeting (finite, so tests can idle).
        launch { bloom.animateTo(1.08f, tween(2900, easing = LinearEasing)) }
        launch { markAlpha.animateTo(1f, tween(300)) }
        launch { markScale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow)) }
        delay(380)
        launch { eyebrow.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
        delay(160)
        letters.forEachIndexed { i, a ->
            launch {
                delay(i * 45L)
                a.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow))
            }
        }
        delay(letters.size * 45L + 120)
        launch {
            // A friendly wave: two swings, then back to rest.
            repeat(2) {
                wave.animateTo(22f, tween(150))
                wave.animateTo(-10f, tween(150))
            }
            wave.animateTo(0f, tween(160))
        }
        launch { tail.animateTo(1f, tween(500, easing = FastOutSlowInEasing)) }
        delay(1250)
        finish()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { finish() }
            .semantics { contentDescription = "$greeting. $hello. ${subtitle.ifBlank { "" }} Tap to continue." },
        contentAlignment = Alignment.Center,
    ) {
        // Accent glow behind the mark.
        Canvas(Modifier.fillMaxSize()) {
            val centre = Offset(size.width / 2f, size.height * 0.40f)
            val r = size.minDimension * 0.75f * bloom.value
            drawCircle(
                brush = Brush.radialGradient(
                    0f to c.accent.copy(alpha = (if (c.isDark) 0.30f else 0.20f) * glow.value),
                    0.55f to c.accent.copy(alpha = (if (c.isDark) 0.08f else 0.06f) * glow.value),
                    1f to Color.Transparent,
                    center = centre,
                    radius = r,
                ),
                radius = r,
                center = centre,
            )
        }

        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp)
                .padding(bottom = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppMark(
                size = 96.dp,
                modifier = Modifier.graphicsLayer {
                    scaleX = markScale.value
                    scaleY = markScale.value
                    alpha = markAlpha.value
                    rotationZ = (1f - markScale.value) * -40f
                },
            )
            Spacer(Modifier.height(36.dp))
            Text(
                greeting.uppercase(),
                style = t.captionMedium.copy(letterSpacing = 1.6.sp),
                color = c.accent,
                modifier = Modifier.graphicsLayer {
                    alpha = eyebrow.value
                    translationY = (1f - eyebrow.value) * 10.dp.toPx()
                },
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                hello.forEachIndexed { i, ch ->
                    val a = letters[i]
                    Text(
                        ch.toString(),
                        style = t.largeTitle.copy(fontSize = 44.sp, lineHeight = 52.sp),
                        color = c.textPrimary,
                        modifier = Modifier.graphicsLayer {
                            alpha = a.value.coerceIn(0f, 1f)
                            translationY = (1f - a.value) * 18.dp.toPx()
                            val s = 0.85f + 0.15f * a.value
                            scaleX = s
                            scaleY = s
                        },
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    "👋",
                    fontSize = 38.sp,
                    modifier = Modifier.graphicsLayer {
                        alpha = letters.lastOrNull()?.value?.coerceIn(0f, 1f) ?: 1f
                        rotationZ = wave.value
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.75f, 0.9f)
                    },
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                subtitle.ifBlank { " " },
                style = t.body,
                color = c.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    alpha = tail.value
                    translationY = (1f - tail.value) * 8.dp.toPx()
                },
            )
        }

        Text(
            "MediTrack",
            style = t.captionMedium.copy(letterSpacing = 0.6.sp),
            color = c.textSecondary,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp)
                .alpha(tail.value * 0.8f),
        )
    }
}

/** The app mark: accent gradient tile with a tilted capsule and a check badge, matching the launcher icon. */
@Composable
fun AppMark(size: Dp, modifier: Modifier = Modifier) {
    val accent = MediTrackTheme.colors.accent
    val light = lerpColor(accent, Color.White, 0.35f)
    Canvas(modifier.size(size)) {
        val w = this.size.width
        drawRoundRect(
            brush = Brush.linearGradient(listOf(light, accent), start = Offset.Zero, end = Offset(w, w)),
            cornerRadius = CornerRadius(w * 0.28f),
        )
        // Soft top highlight for depth.
        drawRoundRect(
            brush = Brush.verticalGradient(0f to Color.White.copy(alpha = 0.22f), 0.5f to Color.Transparent),
            cornerRadius = CornerRadius(w * 0.28f),
        )
        val capW = w * 0.56f
        val capH = w * 0.24f
        rotate(-40f, pivot = Offset(w / 2f, w / 2f)) {
            val topLeft = Offset((w - capW) / 2f, (w - capH) / 2f)
            drawRoundRect(Color.White, topLeft, Size(capW, capH), CornerRadius(capH / 2f))
            drawRoundRect(
                Color.White.copy(alpha = 0.55f),
                Offset(topLeft.x + capW / 2f, topLeft.y),
                Size(capW / 2f, capH),
                CornerRadius(capH / 2f),
            )
            drawLine(accent.copy(alpha = 0.35f), Offset(w / 2f, topLeft.y + capH * 0.18f), Offset(w / 2f, topLeft.y + capH * 0.82f), strokeWidth = w * 0.012f)
        }
        // Check badge, bottom right.
        val br = w * 0.15f
        val bc = Offset(w * 0.74f, w * 0.74f)
        drawCircle(Color.White, br, bc)
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(bc.x - br * 0.45f, bc.y + br * 0.02f)
            lineTo(bc.x - br * 0.1f, bc.y + br * 0.36f)
            lineTo(bc.x + br * 0.48f, bc.y - br * 0.32f)
        }
        drawPath(path, accent, style = Stroke(width = br * 0.26f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
}

private fun lerpColor(a: Color, b: Color, f: Float) = androidx.compose.ui.graphics.lerp(a, b, f)

