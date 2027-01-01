/*
 * Copyright (C) 2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.panels.shared.model

import androidx.compose.runtime.Immutable

/** Tile shape morphing modes compatible with every modular QS style. */
enum class ModularQsTileShape(val settingValue: Int) {
    /** Follows the active [ModularQsStyle] defaults. */
    DEFAULT(0),
    /** Always circular / pill-shaped. */
    PILL(1),
    /** Always rounded-square (squircle). */
    ROUNDED(2),
    /** Active tiles morph into circles/pills, inactive tiles are rounded squares. */
    DYNAMIC(3),
    /** Active tiles are rounded squares, inactive tiles are circles/pills. */
    DYNAMIC_INVERTED(4);

    companion object {
        fun fromSetting(value: Int): ModularQsTileShape =
            entries.firstOrNull { it.settingValue == value } ?: DEFAULT
    }
}

/** Border stroke styles for modular QS tiles and sliders. */
enum class ModularQsStrokeStyle(val settingValue: Int) {
    NONE(0),
    ACCENT(1),
    WHITE(2),
    DYNAMIC(3);

    companion object {
        fun fromSetting(value: Int): ModularQsStrokeStyle =
            entries.firstOrNull { it.settingValue == value } ?: NONE
    }
}

/** Where the active gradient fill is applied. */
enum class ModularQsGradientScope(val settingValue: Int) {
    ALL(0),
    SLIDERS(1);

    companion object {
        fun fromSetting(value: Int): ModularQsGradientScope =
            entries.firstOrNull { it.settingValue == value } ?: ALL
    }
}

/** Per-style resolved customization options for the modular Quick Settings panel. */
@Immutable
data class ModularQsCustomization(
    val tileShape: ModularQsTileShape = ModularQsTileShape.DEFAULT,
    val showSliderPercentages: Boolean = false,
    val showHeaderDataUsage: Boolean = false,
    val showHeaderWeather: Boolean = false,
    val splitQsPages: Boolean = false,
    val splitQsPageIndicatorOnLeft: Boolean = false,
    val tileStrokeStyle: ModularQsStrokeStyle = ModularQsStrokeStyle.NONE,
    val tileStrokeWidthDp: Int = 1,
    val sliderStrokeStyle: ModularQsStrokeStyle = ModularQsStrokeStyle.NONE,
    val sliderStrokeWidthDp: Int = 1,
    val gradientEnabled: Boolean = false,
    val gradientScope: ModularQsGradientScope = ModularQsGradientScope.ALL,
    val gradientRotation: Float = 45f,
)
