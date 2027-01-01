/*
 * Copyright (C) 2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.panels.ui.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.android.systemui.qs.panels.shared.model.ModularQsCustomization
import com.android.systemui.qs.panels.shared.model.ModularQsGradientScope
import com.android.systemui.qs.panels.shared.model.ModularQsStrokeStyle
import com.android.systemui.qs.panels.shared.model.ModularQsTileShape
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val LocalModularQsCustomization = staticCompositionLocalOf { ModularQsCustomization() }

private val PillShape = RoundedCornerShape(percent = 50)
private val RoundedTileShape = RoundedCornerShape(22.dp)

@Composable
internal fun resolveModularTileShape(
    defaultShape: RoundedCornerShape,
    isActive: Boolean,
    isSmallRow: Boolean,
): RoundedCornerShape {
    val shapeMode = LocalModularQsCustomization.current.tileShape
    if (shapeMode == ModularQsTileShape.DEFAULT || !isSmallRow) return defaultShape
    return when (shapeMode) {
        ModularQsTileShape.DEFAULT -> defaultShape
        ModularQsTileShape.PILL -> PillShape
        ModularQsTileShape.ROUNDED -> RoundedTileShape
        ModularQsTileShape.DYNAMIC -> if (isActive) PillShape else RoundedTileShape
        ModularQsTileShape.DYNAMIC_INVERTED -> if (isActive) RoundedTileShape else PillShape
    }
}

@Composable
internal fun Modifier.modularTileStroke(shape: Shape, isActive: Boolean): Modifier {
    val custom = LocalModularQsCustomization.current
    val style = custom.tileStrokeStyle
    val width = custom.tileStrokeWidthDp.coerceIn(0, 4)
    if (style == ModularQsStrokeStyle.NONE || width <= 0) return this
    val color = strokeColorFor(style, isActive)
    return border(width.dp, color, shape)
}

@Composable
internal fun Modifier.modularSliderStroke(shape: Shape): Modifier {
    val custom = LocalModularQsCustomization.current
    val style = custom.sliderStrokeStyle
    val width = custom.sliderStrokeWidthDp.coerceIn(0, 4)
    if (style == ModularQsStrokeStyle.NONE || width <= 0) return this
    val color = strokeColorFor(style, isActive = true)
    return border(width.dp, color, shape)
}

@Composable
private fun strokeColorFor(style: ModularQsStrokeStyle, isActive: Boolean): Color =
    when (style) {
        ModularQsStrokeStyle.NONE -> Color.Transparent
        ModularQsStrokeStyle.ACCENT -> MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
        ModularQsStrokeStyle.WHITE -> Color.White.copy(alpha = if (isActive) 0.55f else 0.25f)
        ModularQsStrokeStyle.DYNAMIC ->
            if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    }

@Composable
internal fun Modifier.modularActiveTileGradient(shape: Shape, isActive: Boolean): Modifier {
    val custom = LocalModularQsCustomization.current
    if (!isActive || !custom.gradientEnabled || custom.gradientScope != ModularQsGradientScope.ALL) {
        return this
    }
    return background(modularGradientBrush(custom.gradientRotation), shape)
}

@Composable
internal fun modularSliderGradientBrush(): Brush? {
    val custom = LocalModularQsCustomization.current
    if (!custom.gradientEnabled) return null
    return modularGradientBrush(custom.gradientRotation)
}

@Composable
internal fun modularGradientBrush(rotationDegrees: Float): Brush {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val rad = rotationDegrees.toDouble() * PI / 180.0
    val dx = cos(rad).toFloat()
    val dy = sin(rad).toFloat()
    return Brush.linearGradient(
        colors = listOf(primary, tertiary),
        start = Offset(if (dx >= 0f) 0f else Float.POSITIVE_INFINITY, if (dy >= 0f) 0f else Float.POSITIVE_INFINITY),
        end = Offset(if (dx >= 0f) Float.POSITIVE_INFINITY else 0f, if (dy >= 0f) Float.POSITIVE_INFINITY else 0f),
    )
}
