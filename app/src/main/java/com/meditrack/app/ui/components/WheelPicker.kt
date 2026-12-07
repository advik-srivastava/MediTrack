package com.meditrack.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.meditrack.app.ui.theme.AppShapes
import com.meditrack.app.ui.theme.MediTrackTheme
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Snapping wheel. Every item is also tappable, so TalkBack users can pick values directly. */
@Composable
fun WheelPicker(
    count: Int,
    selected: Int,
    onSelected: (Int) -> Unit,
    label: (Int) -> String,
    modifier: Modifier = Modifier,
    itemHeight: Dp = 44.dp,
    visibleItems: Int = 5,
    description: String = "",
) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val haptics = MediTrackTheme.haptics
    val scope = rememberCoroutineScope()
    val state = rememberLazyListState(initialFirstVisibleItemIndex = selected.coerceIn(0, count - 1))
    val fling = rememberSnapFlingBehavior(lazyListState = state, snapPosition = SnapPosition.Center)
    val center by remember {
        derivedStateOf {
            val info = state.layoutInfo
            val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - mid) }?.index ?: selected
        }
    }
    var reported by remember { mutableIntStateOf(selected) }
    LaunchedEffect(center) {
        if (center != reported) {
            reported = center
            haptics.selection()
            onSelected(center)
        }
    }
    Box(modifier.height(itemHeight * visibleItems), contentAlignment = Alignment.Center) {
        LazyColumn(
            state = state,
            flingBehavior = fling,
            contentPadding = PaddingValues(vertical = itemHeight * (visibleItems / 2)),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(count) { i ->
                val distance = abs(i - center)
                Text(
                    label(i),
                    style = t.title.copy(fontFeatureSettings = "tnum"),
                    color = if (i == center) c.textPrimary else c.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                        .wrapContentHeight()
                        .alpha(if (distance == 0) 1f else (1f - distance * 0.28f).coerceAtLeast(0.2f))
                        .graphicsLayer {
                            val s = 1f - (distance * 0.06f).coerceAtMost(0.2f)
                            scaleX = s; scaleY = s
                        }
                        .semantics {
                            contentDescription = "$description ${label(i)}"
                            this.selected = i == center
                        }
                        .clickable(interactionSource = null, indication = null) {
                            scope.launch { state.animateScrollToItem(i) }
                        },
                )
            }
        }
    }
}

/** Hour, minute and (in 12-hour locales) AM/PM wheels over a shared selection band. */
@Composable
fun WheelTimePicker(
    minuteOfDay: Int,
    onChange: (Int) -> Unit,
    use24h: Boolean,
    modifier: Modifier = Modifier,
) {
    val c = MediTrackTheme.colors
    val hour = minuteOfDay / 60
    val minute = minuteOfDay % 60
    var h by remember { mutableIntStateOf(hour) }
    var m by remember { mutableIntStateOf(minute) }
    fun emit() = onChange(h * 60 + m)
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(AppShapes.control)
                .background(c.fill),
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            if (use24h) {
                WheelPicker(24, h, { h = it; emit() }, { "%02d".format(it) }, Modifier.width(80.dp), description = "Hour")
            } else {
                WheelPicker(
                    12, (h % 12).let { if (it == 0) 11 else it - 1 },
                    { idx -> val h12 = idx + 1; h = (if (h >= 12) 12 else 0) + (h12 % 12); emit() },
                    { "${it + 1}" }, Modifier.width(72.dp), description = "Hour",
                )
            }
            WheelPicker(60, m, { m = it; emit() }, { "%02d".format(it) }, Modifier.width(80.dp), description = "Minute")
            if (!use24h) {
                WheelPicker(
                    2, if (h >= 12) 1 else 0,
                    { idx -> h = (h % 12) + if (idx == 1) 12 else 0; emit() },
                    { if (it == 0) "AM" else "PM" }, Modifier.width(72.dp), description = "",
                )
            }
        }
    }
}
