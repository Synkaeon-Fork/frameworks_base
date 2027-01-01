/*
 * Copyright (C) 2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.panels.ui.compose

import android.animation.ValueAnimator
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import com.android.systemui.qs.MiuiQsMotion
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

internal val LocalMiuiQsPanelMotion = staticCompositionLocalOf<MiuiQsPanelMotion?> { null }

internal class MiuiQsPanelMotion(
    val expansion: () -> Float,
    val visible: () -> Boolean,
    val swiping: () -> Boolean,
    val gestureFromLeft: () -> Boolean,
    val viewportSize: () -> Size,
    val resetSequence: () -> Int,
    val reveal: Boolean = false,
) {
    val initialResetSequence = resetSequence()
    var bounds by mutableStateOf(Rect.Zero)
    var headerY by mutableFloatStateOf(0f)
        private set
    var showing by mutableStateOf(visible() && expansion() >= 1f)
    var showStartMillis = 0L
    var fromLeft by mutableStateOf(gestureFromLeft())
    private val grids = mutableMapOf<MiuiQsGridGeometry, Pair<Int, Float>>()

    fun updateBounds(value: Rect) {
        bounds = value
        updateHeader()
    }

    fun updateGrid(geometry: MiuiQsGridGeometry, row: Int, origin: Offset) {
        geometry.origin = origin
        geometry.placed = true
        grids[geometry] = row to origin.y
        updateHeader()
    }

    fun removeGrid(geometry: MiuiQsGridGeometry) {
        grids.remove(geometry)
        updateHeader()
    }

    private fun updateHeader() {
        headerY = grids.values.minByOrNull { it.first }?.second ?: bounds.top
    }
}

internal class MiuiQsGridGeometry {
    var origin by mutableStateOf(Offset.Zero)
    var placed by mutableStateOf(false)
    var itemBounds by mutableStateOf<Map<String, Rect>>(emptyMap())
}

internal fun Modifier.miuiQsMotionBounds(motion: MiuiQsPanelMotion?): Modifier =
    if (motion == null) this
    else
        onPlaced {
            val origin = it.positionInRoot()
            motion.updateBounds(
                Rect(origin.x, origin.y, origin.x + it.size.width, origin.y + it.size.height)
            )
        }

private data class MiuiQsAppearanceInput(
    val expansion: Float,
    val visible: Boolean,
    val swiping: Boolean,
    val fromLeft: Boolean,
    val resetSequence: Int,
)

@Composable
internal fun rememberMiuiQsPanelMotion(
    expansion: () -> Float,
    visible: () -> Boolean,
    swiping: () -> Boolean = { false },
    fromLeft: () -> Boolean = { false },
    resetSequence: () -> Int = { 0 },
    reveal: Boolean = false,
): MiuiQsPanelMotion {
    val currentExpansion by rememberUpdatedState(expansion)
    val currentVisible by rememberUpdatedState(visible)
    val currentSwiping by rememberUpdatedState(swiping)
    val currentFromLeft by rememberUpdatedState(fromLeft)
    val currentResetSequence by rememberUpdatedState(resetSequence)
    val view = LocalView.current
    val motion =
        remember(view, reveal) {
            MiuiQsPanelMotion(
                expansion = { currentExpansion() },
                visible = { currentVisible() },
                swiping = { currentSwiping() },
                gestureFromLeft = { currentFromLeft() },
                viewportSize = {
                    val metrics = view.resources.displayMetrics
                    Size(
                        (if (view.width > 0) view.width else metrics.widthPixels).toFloat(),
                        maxOf(view.height, metrics.heightPixels).toFloat(),
                    )
                },
                resetSequence = { currentResetSequence() },
                reveal = reveal,
            )
        }
    LaunchedEffect(motion) {
        val appearance = MiuiQsMotion.Appearance()
        var lastResetSequence = motion.initialResetSequence
        snapshotFlow {
                MiuiQsAppearanceInput(
                    motion.expansion(),
                    motion.visible(),
                    motion.swiping(),
                    motion.gestureFromLeft(),
                    motion.resetSequence(),
                )
            }
            .collect { input ->
                if (input.resetSequence != lastResetSequence) {
                    appearance.update(0f, false, false, motion.reveal)
                    motion.fromLeft = input.fromLeft
                    motion.showing = false
                    lastResetSequence = input.resetSequence
                }
                val showing =
                    appearance.update(input.expansion, input.visible, input.swiping, motion.reveal)
                if (input.expansion <= 0f || (showing && !motion.showing)) {
                    motion.fromLeft = input.fromLeft
                }
                if (showing && !motion.showing) {
                    motion.showStartMillis = SystemClock.uptimeMillis()
                }
                motion.showing = showing
            }
    }
    return motion
}

@Composable
internal fun Modifier.miuiQsElementMotion(
    motion: MiuiQsPanelMotion,
    geometry: MiuiQsGridGeometry,
    itemId: String,
    canAnimate: () -> Boolean = { true },
    originY: Float = motion.headerY,
): Modifier {
    val reveal = motion.reveal
    val resetSequence = motion.resetSequence()
    var lastResetSequence by remember(motion) { mutableIntStateOf(resetSequence) }
    val freshCycle = lastResetSequence != resetSequence
    val itemBounds = geometry.itemBounds[itemId]
    val panel = motion.bounds
    val ready =
        geometry.placed &&
            itemBounds != null &&
            itemBounds.width > 0f &&
            itemBounds.height > 0f &&
            panel.width > 0f &&
            panel.height > 0f
    val center = geometry.origin + (itemBounds?.center ?: Offset.Zero)
    val fromLeft = if (freshCycle) motion.gestureFromLeft() else motion.fromLeft
    val cornerX = if (fromLeft) panel.left else panel.right
    val originX = if (reveal) center.x else cornerX
    val viewport = motion.viewportSize()
    val distance =
        if (ready) {
            if (reveal) {
                MiuiQsMotion.revealDepth(
                    center.y,
                    originY,
                    if (viewport.height > 0f) viewport.height else panel.height,
                )
            } else {
                MiuiQsMotion.distance(
                    center.x,
                    center.y,
                    cornerX,
                    originY,
                    if (viewport.width > 0f) viewport.width else panel.width,
                    if (viewport.height > 0f) viewport.height else panel.height,
                )
            }
        } else 0f
    val currentCanAnimate by rememberUpdatedState(canAnimate)
    val initial =
        remember(motion) {
            when {
                motion.expansion() <= 0f -> 0f
                motion.swiping() || !currentCanAnimate() || motion.expansion() >= 1f -> 1f
                else -> 0f
            }
        }
    val appearanceProgress =
        remember(motion) { Animatable(initial, MiuiQsMotion.VISIBILITY_THRESHOLD) }
    val horizontal = remember(motion) { Animatable(initial, MiuiQsMotion.VISIBILITY_THRESHOLD) }
    val vertical = remember(motion) { Animatable(initial, MiuiQsMotion.VISIBILITY_THRESHOLD) }
    val swiping by remember(motion) { derivedStateOf { motion.swiping() } }
    val closed by remember(motion) { derivedStateOf { motion.expansion() <= 0f } }
    val fullyExpanded by remember(motion) { derivedStateOf { motion.expansion() >= 1f } }
    val target by
        remember(motion) {
            derivedStateOf {
                MiuiQsMotion.itemTarget(
                    closed,
                    fullyExpanded,
                    motion.showing,
                    currentCanAnimate(),
                    currentCanAnimate(),
                    swiping,
                )
            }
        }
    val resetNow by remember(motion) { derivedStateOf { closed || swiping || !currentCanAnimate() } }
    val snapProgress: suspend (Float) -> Unit =
        remember(motion) {
            { value ->
                coroutineScope {
                    launch(start = CoroutineStart.UNDISPATCHED) {
                        appearanceProgress.snapTo(value)
                    }
                    launch(start = CoroutineStart.UNDISPATCHED) { horizontal.snapTo(value) }
                    launch(start = CoroutineStart.UNDISPATCHED) { vertical.snapTo(value) }
                }
            }
        }

    LaunchedEffect(motion, resetSequence, ready, target, resetNow) {
        if (lastResetSequence != resetSequence) {
            lastResetSequence = resetSequence
            if (!swiping && currentCanAnimate()) snapProgress(0f)
        }
        if (resetNow) {
            snapProgress(target)
        } else if (
            ready &&
                (appearanceProgress.value != target ||
                    horizontal.value != target ||
                    vertical.value != target)
        ) {
            val revealing = target == 1f
            if (
                !reveal &&
                    revealing &&
                    appearanceProgress.value == 0f &&
                    horizontal.value == 0f &&
                    vertical.value == 0f
            ) {
                delay(MiuiQsMotion.showDelayMillis(distance))
            }
            val appearance = MiuiQsMotion.appearanceSpring(distance, revealing, reveal).spec()
            coroutineScope {
                launch(start = CoroutineStart.UNDISPATCHED) {
                    if (
                        reveal &&
                            revealing &&
                            appearanceProgress.value == 0f &&
                            ValueAnimator.areAnimatorsEnabled()
                    ) {
                        val threshold = MiuiQsMotion.revealThreshold(distance)
                        snapshotFlow { motion.expansion() >= threshold }.first { it }
                        delay(
                            MiuiQsMotion.revealDelayMillis(
                                distance,
                                SystemClock.uptimeMillis() - motion.showStartMillis,
                            )
                        )
                    }
                    appearanceProgress.animateTo(target, appearance)
                }
                launch(start = CoroutineStart.UNDISPATCHED) {
                    horizontal.animateTo(
                        target,
                        MiuiQsMotion.horizontalSpring(distance, reveal).spec(),
                    )
                }
                launch(start = CoroutineStart.UNDISPATCHED) {
                    vertical.animateTo(
                        target,
                        MiuiQsMotion.verticalSpring(distance, reveal).spec(),
                    )
                }
            }
        }
    }

    return graphicsLayer {
        val holdExpanded = motion.swiping() || !currentCanAnimate()
        val aValue = appearanceProgress.value
        val hValue = horizontal.value
        val vValue = vertical.value
        alpha =
            when {
                holdExpanded -> 1f
                ready || initial == 1f -> MiuiQsMotion.clamp(aValue)
                else -> 0f
            }
        scaleX =
            if (holdExpanded) 1f
            else MiuiQsMotion.scale(if (reveal) vValue else aValue, reveal)
        scaleY = scaleX
        transformOrigin = TransformOrigin.Center
        translationX =
            if (holdExpanded) 0f
            else MiuiQsMotion.translation(center.x, originX, hValue, reveal)
        translationY =
            if (holdExpanded) 0f
            else MiuiQsMotion.translation(center.y, originY, vValue, reveal)
    }
}

private fun MiuiQsMotion.SpringParameters.spec(): SpringSpec<Float> =
    spring(
        dampingRatio = dampingRatio,
        stiffness = stiffness,
        visibilityThreshold = MiuiQsMotion.VISIBILITY_THRESHOLD,
    )
