/*
 * Copyright 2025-2026 AxionOS
 * Copyright (C) 2026 Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.panels.ui.viewmodel

import android.content.Context
import androidx.compose.runtime.getValue
import com.android.systemui.lifecycle.ExclusiveActivatable
import com.android.systemui.lifecycle.Hydrator
import com.android.systemui.qs.QSHost
import com.android.systemui.qs.panels.data.repository.AxQsSettingsRepository
import com.android.systemui.qs.panels.shared.model.AxQsControl
import com.android.systemui.qs.panels.shared.model.AxQsGridLayout
import com.android.systemui.qs.panels.shared.model.AxQsGridPosition
import com.android.systemui.qs.panels.shared.model.AxQsGridSection
import com.android.systemui.qs.panels.shared.model.AxQsLayout
import com.android.systemui.qs.panels.shared.model.AxQsSpan
import com.android.systemui.qs.panels.shared.model.AxQsVerticalSliderStyle
import com.android.systemui.qs.panels.shared.model.CONNECTIVITY_TILE_SPECS
import com.android.systemui.qs.panels.shared.model.LunarisQsPhotoFrame
import com.android.systemui.qs.panels.shared.model.LunarisQsTileFolder
import com.android.systemui.qs.panels.shared.model.LunarisQsTileFolderController
import com.android.systemui.qs.panels.shared.model.LunarisQsWidget
import com.android.systemui.qs.panels.shared.model.LunarisQsWidgetKey
import com.android.systemui.qs.panels.shared.model.ModularQsConfig
import com.android.systemui.qs.panels.shared.model.ModularQsCustomization
import com.android.systemui.qs.panels.shared.model.ModularQsGradientScope
import com.android.systemui.qs.panels.shared.model.ModularQsStrokeStyle
import com.android.systemui.qs.panels.shared.model.ModularQsStyle
import com.android.systemui.qs.panels.shared.model.ModularQsTileShape
import com.android.systemui.qs.panels.shared.model.NothingQsPalette
import com.android.systemui.shade.ShadeDisplayAware
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject

/** The layout of the modular Quick Settings panel in one [style]. */
class AxQsViewModel
@AssistedInject
constructor(
    @Assisted val style: ModularQsStyle,
    private val repository: AxQsSettingsRepository,
    @ShadeDisplayAware context: Context,
) : ExclusiveActivatable() {
    private val hydrator = Hydrator("AxQsViewModel")
    private val defaultTileIds = QSHost.getDefaultSpecs(context.resources)

    private val config: ModularQsConfig by
        hydrator.hydratedStateOf(
            traceName = "config",
            initialValue = repository.config.value,
            source = repository.config,
        )

    val nothingPalette: NothingQsPalette by
        hydrator.hydratedStateOf(
            traceName = "nothingPalette",
            initialValue = repository.nothingPalette.value,
            source = repository.nothingPalette,
        )

    val colorOsArtFill: Boolean by
        hydrator.hydratedStateOf(
            traceName = "colorOsArtFill",
            initialValue = repository.colorOsArtFill.value,
            source = repository.colorOsArtFill,
        )

    private val photoFrames: Map<AxQsLayout, LunarisQsPhotoFrame> by
        hydrator.hydratedStateOf(
            traceName = "photoFrames",
            initialValue = repository.photoFrames.value,
            source = repository.photoFrames,
        )

    private val appWidgets: Map<LunarisQsWidgetKey, LunarisQsWidget> by
        hydrator.hydratedStateOf(
            traceName = "appWidgets",
            initialValue = repository.appWidgets.value,
            source = repository.appWidgets,
        )

    val animationStyle: com.android.systemui.qs.panels.shared.model.LunarisQsAnimationStyle by
        hydrator.hydratedStateOf(
            traceName = "animationStyle",
            initialValue = repository.animationStyle.value,
            source = repository.animationStyle,
        )

    fun setAnimationStyle(
        style: com.android.systemui.qs.panels.shared.model.LunarisQsAnimationStyle
    ) = repository.setAnimationStyle(style)

    val miuiQsAnimation: Boolean by
        hydrator.hydratedStateOf(
            traceName = "miuiQsAnimation",
            initialValue = repository.miuiQsAnimation.value,
            source = repository.miuiQsAnimation,
        )

    fun setMiuiQsAnimation(enabled: Boolean) = repository.setMiuiQsAnimation(enabled)

    fun photoFrame(layout: AxQsLayout): LunarisQsPhotoFrame =
        photoFrames[layout] ?: LunarisQsPhotoFrame()

    fun appWidget(layout: AxQsLayout, control: AxQsControl): LunarisQsWidget =
        if (control.isAppWidget) appWidgets[LunarisQsWidgetKey(layout, control)] ?: LunarisQsWidget()
        else LunarisQsWidget()

    fun columns(layout: AxQsGridLayout): Int {
        val saved =
            if (layout.section == AxQsGridSection.CONTROLS) config.controlColumns
            else config.tileColumns
        return (saved ?: DEFAULT_COLUMNS).coerceIn(columnRange(layout))
    }

    fun columnRange(layout: AxQsGridLayout): IntRange =
        if (layout.section == AxQsGridSection.CONTROLS) 2..4 else 3..5

    fun showTileLabels(): Boolean = config.showTileLabels ?: style.showTileLabels

    fun setTileLabels(show: Boolean) = repository.setTileLabels(show)

    fun customization(): ModularQsCustomization {
        val d = style.defaultCustomization
        return ModularQsCustomization(
            tileShape = config.tileShape ?: d.tileShape,
            showSliderPercentages = config.showSliderPercentages ?: d.showSliderPercentages,
            showHeaderDataUsage = config.showHeaderDataUsage ?: d.showHeaderDataUsage,
            showHeaderWeather = config.showHeaderWeather ?: d.showHeaderWeather,
            splitQsPages = config.splitQsPages ?: d.splitQsPages,
            splitQsPageIndicatorOnLeft =
                config.splitQsPageIndicatorOnLeft ?: d.splitQsPageIndicatorOnLeft,
            tileStrokeStyle = config.tileStrokeStyle ?: d.tileStrokeStyle,
            tileStrokeWidthDp = config.tileStrokeWidthDp ?: d.tileStrokeWidthDp,
            sliderStrokeStyle = config.sliderStrokeStyle ?: d.sliderStrokeStyle,
            sliderStrokeWidthDp = config.sliderStrokeWidthDp ?: d.sliderStrokeWidthDp,
            gradientEnabled = config.gradientEnabled ?: d.gradientEnabled,
            gradientScope = config.gradientScope ?: d.gradientScope,
            gradientRotation = config.gradientRotation ?: d.gradientRotation,
        )
    }

    fun setTileShape(shape: ModularQsTileShape) = repository.setTileShape(shape)

    fun setShowSliderPercentages(show: Boolean) = repository.setShowSliderPercentages(show)

    fun setShowHeaderDataUsage(show: Boolean) = repository.setShowHeaderDataUsage(show)

    fun setShowHeaderWeather(show: Boolean) = repository.setShowHeaderWeather(show)

    fun setSplitQsPages(enabled: Boolean) = repository.setSplitQsPages(enabled)

    fun setSplitQsPageIndicatorOnLeft(onLeft: Boolean) =
        repository.setSplitQsPageIndicatorOnLeft(onLeft)

    fun setTileStrokeStyle(strokeStyle: ModularQsStrokeStyle) =
        repository.setTileStrokeStyle(strokeStyle)

    fun setTileStrokeWidthDp(widthDp: Int) = repository.setTileStrokeWidthDp(widthDp)

    fun setSliderStrokeStyle(strokeStyle: ModularQsStrokeStyle) =
        repository.setSliderStrokeStyle(strokeStyle)

    fun setSliderStrokeWidthDp(widthDp: Int) = repository.setSliderStrokeWidthDp(widthDp)

    fun setGradientEnabled(enabled: Boolean) = repository.setGradientEnabled(enabled)

    fun setGradientScope(scope: ModularQsGradientScope) = repository.setGradientScope(scope)

    fun setGradientRotation(degrees: Float) = repository.setGradientRotation(degrees)

    /**
     * The controls or tiles to show, in order. The panel above the notifications of the combined
     * shade shows the first rows of the open one, unless that one was never changed: then it has
     * the default the style has for it.
     */
    fun orderedIds(
        layout: AxQsLayout,
        section: AxQsGridSection,
        availableIds: List<String>,
        defaultIds: List<String>,
    ): List<String> {
        val available = availableIds.toSet()
        if (layout == AxQsLayout.QS_NETWORK) {
            if (section != AxQsGridSection.CONTROLS) return emptyList()
            val saved = config.networkControls
            if (saved != null) return saved.filter(available::contains)
            return DEFAULT_NETWORK_CONTROLS.filter(available::contains)
        }
        if (layout == AxQsLayout.QS_CUSTOM) {
            if (section != AxQsGridSection.CONTROLS) return emptyList()
            val saved = config.customControls
            if (saved != null) return saved.filter(available::contains)
            return DEFAULT_CUSTOM_CONTROLS.filter(available::contains)
        }
        order(section, layout)?.let { order ->
            return order.filter(available::contains)
        }
        if (layout == AxQsLayout.QQS && section == AxQsGridSection.CONTROLS) {
            return style.compactControls.available(available)
        }
        // Everything that is not a control by default is a tile, also when only the tiles were
        // never changed.
        val controls = config.controls ?: style.controls
        if (section == AxQsGridSection.CONTROLS) return controls.available(available)
        val taken =
            if (AxQsControl.CONNECTIVITY.id in controls) controls + CONNECTIVITY_TILE_SPECS
            else controls
        return (defaultIds + defaultTileIds).distinct().filter { it in available && it !in taken }
    }

    private fun List<String>.available(ids: Set<String>): List<String> {
        val network = NETWORK_TILE_IDS.firstOrNull(ids::contains)
        return filter { it in ids && (it !in NETWORK_TILE_IDS || it == network) }
    }

    /** The saved order of a section, null when it was never changed. */
    fun order(section: AxQsGridSection, layout: AxQsLayout = AxQsLayout.QS): List<String>? =
        when (layout) {
            AxQsLayout.QS_NETWORK ->
                if (section == AxQsGridSection.CONTROLS) config.networkControls else emptyList()
            AxQsLayout.QS_CUSTOM ->
                if (section == AxQsGridSection.CONTROLS) config.customControls else emptyList()
            else ->
                if (section == AxQsGridSection.CONTROLS) config.controls else config.tiles
        }

    fun setOrder(
        order: List<String>,
        section: AxQsGridSection,
        layout: AxQsLayout = AxQsLayout.QS,
    ) = repository.setOrder(order, section, layout)

    fun spans(layout: AxQsLayout = AxQsLayout.QS): Map<String, AxQsSpan> =
        when (layout) {
            AxQsLayout.QS_NETWORK -> DEFAULT_NETWORK_SPANS + config.networkSpans
            AxQsLayout.QS_CUSTOM -> DEFAULT_CUSTOM_SPANS + config.customSpans
            else -> style.spans + config.spans
        }

    fun span(id: String, default: AxQsSpan, layout: AxQsLayout = AxQsLayout.QS): AxQsSpan =
        spans(layout)[id] ?: default

    fun setSpan(
        id: String,
        span: AxQsSpan,
        columns: Int,
        layout: AxQsLayout = AxQsLayout.QS,
    ) {
        val control = AxQsControl.entries.firstOrNull { it.id == id }
        val coerced =
            when {
                control != null -> control.coerceSpan(span, columns)
                LunarisQsTileFolderController.isFolderId(id) ->
                    LunarisQsTileFolderController.coerceSpan(span, columns)
                else -> span.coerceForControlTile(columns)
            }
        repository.setSpan(id, coerced, layout)
    }

    fun folders(): Map<String, LunarisQsTileFolder> = config.folders

    fun setFolder(id: String, folder: LunarisQsTileFolder) {
        if (!LunarisQsTileFolderController.isFolderId(id)) return
        repository.setFolders(config.folders + (id to folder))
    }

    fun removeFolder(id: String) {
        if (id !in config.folders) return
        repository.setFolders(config.folders - id)
    }

    fun setFolderTileSpan(id: String, spec: String, span: AxQsSpan) {
        val folder = config.folders[id] ?: return
        if (spec !in folder.tileSpecs) return
        repository.setFolders(
            config.folders +
                (id to folder.copy(tileSpans = folder.tileSpans + (spec to span.coerceForControlTile(4))))
        )
    }

    fun controlPositions(layout: AxQsLayout = AxQsLayout.QS): Map<String, AxQsGridPosition> =
        when (layout) {
            AxQsLayout.QS_NETWORK -> config.networkPositions
            AxQsLayout.QS_CUSTOM -> config.customPositions
            else -> config.positions
        }

    fun setControlPositions(
        positions: Map<String, AxQsGridPosition>,
        layout: AxQsLayout = AxQsLayout.QS,
    ) = repository.setPositions(positions, layout)

    fun verticalSliderStyle(control: AxQsControl): AxQsVerticalSliderStyle =
        config.sliderStyles[control] ?: style.sliderStyle

    fun setVerticalSliderStyle(control: AxQsControl, sliderStyle: AxQsVerticalSliderStyle) =
        repository.setSliderStyle(control, sliderStyle)

    fun setColumns(layout: AxQsGridLayout, columns: Int) =
        repository.setColumns(layout.section, columns.coerceIn(columnRange(layout)))

    fun resetLayout() = repository.resetLayout()

    override suspend fun onActivated(): Nothing = hydrator.activate()

    @AssistedFactory
    interface Factory {
        fun create(style: ModularQsStyle): AxQsViewModel
    }

    private companion object {
        const val DEFAULT_COLUMNS = 4
        val NETWORK_TILE_IDS = listOf("wifi", "internet")
        val DEFAULT_NETWORK_CONTROLS =
            listOf(
                AxQsControl.CONNECTIVITY.id,
                AxQsControl.DATA_USAGE.id,
                AxQsControl.DEVICES.id,
            )
        val DEFAULT_NETWORK_SPANS =
            mapOf(
                AxQsControl.CONNECTIVITY.id to AxQsSpan(4, 3),
                AxQsControl.DATA_USAGE.id to AxQsSpan(4, 2),
                AxQsControl.DEVICES.id to AxQsSpan(2, 1),
            )
        val DEFAULT_CUSTOM_CONTROLS =
            listOf(
                AxQsControl.APP_WIDGET.id,
                AxQsControl.PHOTO.id,
                AxQsControl.DATA_USAGE.id,
            )
        val DEFAULT_CUSTOM_SPANS =
            mapOf(
                AxQsControl.APP_WIDGET.id to AxQsSpan(4, 2),
                AxQsControl.PHOTO.id to AxQsSpan(2, 2),
                AxQsControl.DATA_USAGE.id to AxQsSpan(2, 2),
            )
    }
}
