package com.careerglobe.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.careerglobe.app.theme.Cg
import com.careerglobe.app.theme.Radius
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** Heights the sheet rests at: 0 peek (112 dp), 1 half (46%), 2 full (88%). */
fun sheetVisibleDp(snap: Int, containerDp: Float): Float = when (snap) { 0 -> 112f; 1 -> containerDp * 0.46f; else -> containerDp * 0.88f }

/**
 * Bottom sheet. It follows the finger 1:1, resists past its ends, and on release lands on the snap point
 * nearest where the flick was heading (velocity projected like iOS's deceleration). A tap on the handle
 * steps it up. Its content scrolls only when the sheet is fully open.
 */
@Composable
fun BottomSheet(snap: Int, onSnap: (Int) -> Unit, handle: @Composable () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    BoxWithConstraints(modifier.fillMaxSize()) {
        val containerPx = with(density) { maxHeight.toPx() }
        val panelPx = containerPx * 0.88f
        fun yFor(i: Int) = panelPx - with(density) { sheetVisibleDp(i, maxHeight.value).dp.toPx() }
        val y = remember { Animatable(yFor(snap)) }
        LaunchedEffect(snap, containerPx) { y.animateTo(yFor(snap), spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) }

        fun rubber(over: Float, dim: Float, c: Float = 0.55f) = (over * dim * c) / (dim + c * abs(over))
        val drag = rememberDraggableState { delta ->
            val top = yFor(2); val bottom = yFor(0)
            scope.launch {
                var v = y.value + delta
                if (v < top) v = top + rubber(v - top, panelPx) else if (v > bottom) v = bottom + rubber(v - bottom, panelPx)
                y.snapTo(v)
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(with(density) { panelPx.toDp() })
                .offset { IntOffset(0, y.value.roundToInt()) }
                .shadow(14.dp, RoundedCornerShape(topStart = Radius.sheet, topEnd = Radius.sheet))
                .clip(RoundedCornerShape(topStart = Radius.sheet, topEnd = Radius.sheet))
                .background(Cg.colors.surface)
                .border(1.dp, Cg.colors.line, RoundedCornerShape(topStart = Radius.sheet, topEnd = Radius.sheet))
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .draggable(drag, Orientation.Vertical, onDragStopped = { v ->
                        val target = y.value + (v / 1000f) * 0.998f / (1 - 0.998f)
                        val best = (0..2).minByOrNull { abs(yFor(it) - target) } ?: 0
                        onSnap(best)
                        scope.launch { y.animateTo(yFor(best), spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 0.5f), v) }
                    })
                    .clickable { onSnap(if (snap == 2) 1 else if (snap == 1) 2 else 1) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.padding(top = 8.dp, bottom = 6.dp).size(width = 40.dp, height = 5.dp).clip(RoundedCornerShape(3.dp)).background(Cg.colors.line))
                handle()
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().then(if (snap == 2) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .padding(horizontal = 16.dp).navigationBarsPadding(),
                content = content
            )
        }
    }
}
