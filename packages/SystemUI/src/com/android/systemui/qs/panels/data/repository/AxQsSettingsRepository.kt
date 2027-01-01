/*
 * Copyright 2025-2026 AxionOS
 * Copyright (C) 2026 Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.panels.data.repository

import android.provider.Settings
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.qs.panels.shared.model.AxQsControl
import com.android.systemui.qs.panels.shared.model.AxQsGridPosition
import com.android.systemui.qs.panels.shared.model.AxQsGridSection
import com.android.systemui.qs.panels.shared.model.AxQsLayout
import com.android.systemui.qs.panels.shared.model.AxQsSpan
import com.android.systemui.qs.panels.shared.model.AxQsVerticalSliderStyle
import com.android.systemui.qs.panels.shared.model.LunarisQsPhotoFrame
import com.android.systemui.qs.panels.shared.model.LunarisQsTileFolder
import com.android.systemui.qs.panels.shared.model.LunarisQsTileFolderController
import com.android.systemui.qs.panels.shared.model.LunarisQsWidget
import com.android.systemui.qs.panels.shared.model.LunarisQsWidgetKey
import com.android.systemui.qs.panels.shared.model.ModularQsConfig
import com.android.systemui.qs.panels.shared.model.ModularQsGradientScope
import com.android.systemui.qs.panels.shared.model.ModularQsStrokeStyle
import com.android.systemui.qs.panels.shared.model.ModularQsStyle
import com.android.systemui.qs.panels.shared.model.ModularQsTileShape
import com.android.systemui.qs.panels.shared.model.NothingQsPalette
import com.android.systemui.user.data.repository.UserRepository
import com.android.systemui.util.settings.SecureSettings
import com.android.systemui.util.settings.SettingsProxyExt.observerFlow
import com.android.systemui.util.settings.SystemSettings
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The style of the modular Quick Settings panel, and the layout the user gave to it. */
@OptIn(ExperimentalCoroutinesApi::class)
@SysUISingleton
class AxQsSettingsRepository
@Inject
constructor(
    private val systemSettings: SystemSettings,
    private val secureSettings: SecureSettings,
    private val userRepository: UserRepository,
    @Application private val applicationScope: CoroutineScope,
    @Background private val backgroundDispatcher: CoroutineDispatcher,
) {
    /** The style to draw, null for the AOSP panel. */
    val style: StateFlow<ModularQsStyle?> =
        systemSetting(Settings.System.QS_PANEL_STYLE, 0)
            .map { ModularQsStyle.fromSetting(it) }
            .distinctUntilChanged()
            .stateIn(applicationScope, SharingStarted.Eagerly, null)

    val nothingPalette: StateFlow<NothingQsPalette> =
        systemSetting(Settings.System.QS_NOTHING_COLOR_STYLE, NothingQsPalette.FLAT.ordinal)
            .map { NothingQsPalette.fromSetting(it) }
            .distinctUntilChanged()
            .stateIn(applicationScope, SharingStarted.Eagerly, NothingQsPalette.FLAT)

    /** Whether the album art fills the media card of ColorOS instead of its corner. */
    val colorOsArtFill: StateFlow<Boolean> =
        systemSetting(COLOROS_ART_FILL, 0)
            .map { it != 0 }
            .distinctUntilChanged()
            .stateIn(applicationScope, SharingStarted.Eagerly, false)

    val photoFrames: StateFlow<Map<AxQsLayout, LunarisQsPhotoFrame>> =
        userRepository.selectedUserInfo
            .flatMapLatest { user ->
                secureSettings
                    .observerFlow(
                        user.id,
                        *AxQsLayout.entries.map(LunarisQsPhotoFrame::settingKey).toTypedArray(),
                    )
                    .onStart { emit(Unit) }
                    .map {
                        AxQsLayout.entries.associateWith { layout ->
                            LunarisQsPhotoFrame.fromJson(
                                secureSettings.getStringForUser(
                                    LunarisQsPhotoFrame.settingKey(layout),
                                    user.id,
                                ),
                                user.id,
                            )
                        }
                    }
            }
            .flowOn(backgroundDispatcher)
            .stateIn(applicationScope, SharingStarted.Eagerly, emptyMap())

    val appWidgets: StateFlow<Map<LunarisQsWidgetKey, LunarisQsWidget>> =
        userRepository.selectedUserInfo
            .flatMapLatest { user ->
                secureSettings
                    .observerFlow(
                        user.id,
                        *LunarisQsWidgetKey.entries.map(LunarisQsWidgetKey::settingKey).toTypedArray(),
                    )
                    .onStart { emit(Unit) }
                    .map {
                        LunarisQsWidgetKey.entries.associateWith { widgetKey ->
                            LunarisQsWidget.fromJson(
                                secureSettings.getStringForUser(widgetKey.settingKey, user.id),
                                user.id,
                            )
                        }
                    }
            }
            .flowOn(backgroundDispatcher)
            .stateIn(applicationScope, SharingStarted.Eagerly, emptyMap())

    val config: StateFlow<ModularQsConfig> =
        combine(userRepository.selectedUserInfo, style) { user, style -> user.id to style }
            .distinctUntilChanged()
            .flatMapLatest { (userId, style) ->
                if (style == null) {
                    flowOf(ModularQsConfig())
                } else {
                    val keys = ALL_FIELDS.map { key(style, it) }.toTypedArray()
                    secureSettings
                        .observerFlow(userId, *keys)
                        .onStart { emit(Unit) }
                        .map { readConfig(style, userId) }
                }
            }
            .distinctUntilChanged()
            .flowOn(backgroundDispatcher)
            .stateIn(applicationScope, SharingStarted.Eagerly, ModularQsConfig())

    fun setOrder(
        order: List<String>,
        section: AxQsGridSection,
        layout: AxQsLayout = AxQsLayout.QS,
    ) {
        if (layout.isSplitSubPage) {
            if (section != AxQsGridSection.CONTROLS) return
            val field = if (layout == AxQsLayout.QS_NETWORK) NETWORK_CONTROLS else CUSTOM_CONTROLS
            write { style, userId ->
                put(style, userId, field, order.distinct().joinToString(",").ifEmpty { NONE })
            }
            return
        }
        val field = if (section == AxQsGridSection.CONTROLS) CONTROLS else TILES
        write { style, userId ->
            put(style, userId, field, order.distinct().joinToString(",").ifEmpty { NONE })
        }
    }

    fun setSpan(id: String, span: AxQsSpan, layout: AxQsLayout = AxQsLayout.QS) =
        write { style, userId ->
            when (layout) {
                AxQsLayout.QS_NETWORK -> {
                    put(
                        style,
                        userId,
                        NETWORK_SPANS,
                        (readConfig(style, userId).networkSpans + (id to span)).serialize(),
                    )
                }
                AxQsLayout.QS_CUSTOM -> {
                    put(
                        style,
                        userId,
                        CUSTOM_SPANS,
                        (readConfig(style, userId).customSpans + (id to span)).serialize(),
                    )
                }
                else -> {
                    put(
                        style,
                        userId,
                        SPANS,
                        (readConfig(style, userId).spans + (id to span)).serialize(),
                    )
                }
            }
        }

    fun setPositions(
        positions: Map<String, AxQsGridPosition>,
        layout: AxQsLayout = AxQsLayout.QS,
    ) = write { style, userId ->
        val field =
            when (layout) {
                AxQsLayout.QS_NETWORK -> NETWORK_POSITIONS
                AxQsLayout.QS_CUSTOM -> CUSTOM_POSITIONS
                else -> POSITIONS
            }
        put(style, userId, field, positions.serialize())
    }

    fun setSliderStyle(control: AxQsControl, sliderStyle: AxQsVerticalSliderStyle) =
        write { style, userId ->
            val field = SLIDER_FIELDS[control] ?: return@write
            put(style, userId, field, sliderStyle.settingValue.toString())
        }

    fun setColumns(section: AxQsGridSection, columns: Int) = write { style, userId ->
        val field = if (section == AxQsGridSection.CONTROLS) CONTROL_COLUMNS else TILE_COLUMNS
        put(style, userId, field, columns.toString())
    }

    val animationStyle: StateFlow<com.android.systemui.qs.panels.shared.model.LunarisQsAnimationStyle> =
        userRepository.selectedUserInfo
            .flatMapLatest { user ->
                secureSettings
                    .observerFlow(user.id, QS_PANEL_ANIMATION_STYLE, MIUI_QS_ANIMATION)
                    .onStart { emit(Unit) }
                    .map {
                        val raw = secureSettings.getIntForUser(QS_PANEL_ANIMATION_STYLE, -1, user.id)
                        if (raw >= 0) {
                            com.android.systemui.qs.panels.shared.model.LunarisQsAnimationStyle.fromSetting(raw)
                        } else if (secureSettings.getIntForUser(MIUI_QS_ANIMATION, 0, user.id) != 0) {
                            com.android.systemui.qs.panels.shared.model.LunarisQsAnimationStyle.MIUI
                        } else {
                            com.android.systemui.qs.panels.shared.model.LunarisQsAnimationStyle.DEFAULT
                        }
                    }
            }
            .distinctUntilChanged()
            .flowOn(backgroundDispatcher)
            .stateIn(
                applicationScope,
                SharingStarted.Eagerly,
                com.android.systemui.qs.panels.shared.model.LunarisQsAnimationStyle.DEFAULT,
            )

    val miuiQsAnimation: StateFlow<Boolean> =
        animationStyle
            .map { it.animatesElements }
            .distinctUntilChanged()
            .stateIn(applicationScope, SharingStarted.Eagerly, false)

    fun setAnimationStyle(style: com.android.systemui.qs.panels.shared.model.LunarisQsAnimationStyle) {
        val userId = userRepository.getSelectedUserInfo().id
        applicationScope.launch(writeDispatcher) {
            secureSettings.putIntForUser(QS_PANEL_ANIMATION_STYLE, style.settingValue, userId)
            secureSettings.putIntForUser(
                MIUI_QS_ANIMATION,
                if (style.animatesElements) 1 else 0,
                userId,
            )
        }
    }

    fun setMiuiQsAnimation(enabled: Boolean) {
        setAnimationStyle(
            if (enabled) com.android.systemui.qs.panels.shared.model.LunarisQsAnimationStyle.MIUI
            else com.android.systemui.qs.panels.shared.model.LunarisQsAnimationStyle.DEFAULT
        )
    }

    fun setTileLabels(show: Boolean) = write { style, userId ->
        put(style, userId, LABELS, if (show) "1" else "0")
    }

    fun setFolders(folders: Map<String, LunarisQsTileFolder>) = write { style, userId ->
        put(
            style,
            userId,
            FOLDERS,
            if (folders.isEmpty()) "" else LunarisQsTileFolderController.encode(folders),
        )
    }

    fun setTileShape(shape: ModularQsTileShape) = write { style, userId ->
        put(style, userId, TILE_SHAPE, shape.settingValue.toString())
    }

    fun setShowSliderPercentages(show: Boolean) = write { style, userId ->
        put(style, userId, SLIDER_PERCENTAGES, if (show) "1" else "0")
    }

    fun setShowHeaderDataUsage(show: Boolean) = write { style, userId ->
        put(style, userId, HEADER_DATA_USAGE, if (show) "1" else "0")
    }

    fun setShowHeaderWeather(show: Boolean) = write { style, userId ->
        put(style, userId, HEADER_WEATHER, if (show) "1" else "0")
    }

    fun setSplitQsPages(enabled: Boolean) = write { style, userId ->
        put(style, userId, SPLIT_QS_PAGES, if (enabled) "1" else "0")
    }

    fun setSplitQsPageIndicatorOnLeft(onLeft: Boolean) = write { style, userId ->
        put(style, userId, SPLIT_QS_INDICATOR_LEFT, if (onLeft) "1" else "0")
    }

    fun setTileStrokeStyle(strokeStyle: ModularQsStrokeStyle) = write { style, userId ->
        put(style, userId, TILE_STROKE_STYLE, strokeStyle.settingValue.toString())
    }

    fun setTileStrokeWidthDp(widthDp: Int) = write { style, userId ->
        put(style, userId, TILE_STROKE_WIDTH, widthDp.coerceIn(0, 4).toString())
    }

    fun setSliderStrokeStyle(strokeStyle: ModularQsStrokeStyle) = write { style, userId ->
        put(style, userId, SLIDER_STROKE_STYLE, strokeStyle.settingValue.toString())
    }

    fun setSliderStrokeWidthDp(widthDp: Int) = write { style, userId ->
        put(style, userId, SLIDER_STROKE_WIDTH, widthDp.coerceIn(0, 4).toString())
    }

    fun setGradientEnabled(enabled: Boolean) = write { style, userId ->
        put(style, userId, GRADIENT_ENABLED, if (enabled) "1" else "0")
    }

    fun setGradientScope(scope: ModularQsGradientScope) = write { style, userId ->
        put(style, userId, GRADIENT_SCOPE, scope.settingValue.toString())
    }

    fun setGradientRotation(degrees: Float) = write { style, userId ->
        put(style, userId, GRADIENT_ROTATION, degrees.coerceIn(0f, 360f).toInt().toString())
    }

    /** Goes back to the default layout of the current style. The other styles keep theirs. */
    fun resetLayout() = write { style, userId -> ALL_FIELDS.forEach { put(style, userId, it, "") } }

    private fun readConfig(style: ModularQsStyle, userId: Int): ModularQsConfig {
        fun get(field: String): String? =
            secureSettings.getStringForUser(key(style, field), userId)?.takeIf(String::isNotBlank)
        return ModularQsConfig(
            controls = get(CONTROLS)?.toOrder(),
            tiles = get(TILES)?.toOrder(),
            spans = get(SPANS).toMap { AxQsSpan.parse(it) },
            positions = get(POSITIONS).toMap { AxQsGridPosition.parse(it) },
            sliderStyles =
                buildMap {
                    SLIDER_FIELDS.forEach { (control, field) ->
                        get(field)?.toIntOrNull()?.let {
                            put(control, AxQsVerticalSliderStyle.fromSetting(it))
                        }
                    }
                },
            controlColumns = get(CONTROL_COLUMNS)?.toIntOrNull(),
            tileColumns = get(TILE_COLUMNS)?.toIntOrNull(),
            showTileLabels = get(LABELS)?.let { it == "1" },
            folders = LunarisQsTileFolderController.decode(get(FOLDERS)),
            tileShape = get(TILE_SHAPE)?.toIntOrNull()?.let(ModularQsTileShape::fromSetting),
            showSliderPercentages = get(SLIDER_PERCENTAGES)?.let { it == "1" },
            showHeaderDataUsage = get(HEADER_DATA_USAGE)?.let { it == "1" },
            showHeaderWeather = get(HEADER_WEATHER)?.let { it == "1" },
            splitQsPages = get(SPLIT_QS_PAGES)?.let { it == "1" },
            splitQsPageIndicatorOnLeft = get(SPLIT_QS_INDICATOR_LEFT)?.let { it == "1" },
            tileStrokeStyle =
                get(TILE_STROKE_STYLE)?.toIntOrNull()?.let(ModularQsStrokeStyle::fromSetting),
            tileStrokeWidthDp = get(TILE_STROKE_WIDTH)?.toIntOrNull()?.coerceIn(0, 4),
            sliderStrokeStyle =
                get(SLIDER_STROKE_STYLE)?.toIntOrNull()?.let(ModularQsStrokeStyle::fromSetting),
            sliderStrokeWidthDp = get(SLIDER_STROKE_WIDTH)?.toIntOrNull()?.coerceIn(0, 4),
            gradientEnabled = get(GRADIENT_ENABLED)?.let { it == "1" },
            gradientScope =
                get(GRADIENT_SCOPE)?.toIntOrNull()?.let(ModularQsGradientScope::fromSetting),
            gradientRotation = get(GRADIENT_ROTATION)?.toFloatOrNull()?.coerceIn(0f, 360f),
            networkControls = get(NETWORK_CONTROLS)?.toOrder(),
            networkSpans = get(NETWORK_SPANS).toMap { AxQsSpan.parse(it) },
            networkPositions = get(NETWORK_POSITIONS).toMap { AxQsGridPosition.parse(it) },
            customControls = get(CUSTOM_CONTROLS)?.toOrder(),
            customSpans = get(CUSTOM_SPANS).toMap { AxQsSpan.parse(it) },
            customPositions = get(CUSTOM_POSITIONS).toMap { AxQsGridPosition.parse(it) },
        )
    }

    private fun write(block: (ModularQsStyle, Int) -> Unit) {
        val style = this.style.value ?: return
        val userId = userRepository.getSelectedUserInfo().id
        applicationScope.launch(writeDispatcher) { block(style, userId) }
    }

    /** One write at a time, since [setSpan] adds to what is stored. */
    private val writeDispatcher = backgroundDispatcher.limitedParallelism(1)

    private fun put(style: ModularQsStyle, userId: Int, field: String, value: String) {
        secureSettings.putStringForUser(key(style, field), value, userId)
    }

    private fun systemSetting(key: String, default: Int): Flow<Int> =
        userRepository.selectedUserInfo
            .flatMapLatest { user ->
                systemSettings
                    .observerFlow(user.id, key)
                    .onStart { emit(Unit) }
                    .map { systemSettings.getIntForUser(key, default, user.id) }
            }
            .flowOn(backgroundDispatcher)

    private fun String.toOrder(): List<String> =
        if (this == NONE) {
            emptyList()
        } else {
            split(',').map(String::trim).filter(String::isNotEmpty).distinct()
        }

    private fun <V : Any> String?.toMap(parse: (String) -> V?): Map<String, V> = buildMap {
        this@toMap?.split(',')?.forEach { entry ->
            val id = entry.substringBeforeLast('=', "").trim()
            val value = parse(entry.substringAfterLast('=').trim())
            if (id.isNotEmpty() && value != null) put(id, value)
        }
    }

    private fun Map<String, Any>.serialize(): String =
        entries.sortedBy { it.key }.joinToString(",") { "${it.key}=${it.value}" }

    private companion object {
        const val COLOROS_ART_FILL = "qs_coloros_media_art_fill"
        const val MIUI_QS_ANIMATION = "modular_qs_miui_animation"
        const val QS_PANEL_ANIMATION_STYLE = "qs_panel_animation_style"
        const val NONE = "none"
        const val CONTROLS = "controls"
        const val TILES = "tiles"
        const val SPANS = "spans"
        const val POSITIONS = "positions"
        const val CONTROL_COLUMNS = "control_columns"
        const val TILE_COLUMNS = "tile_columns"
        const val LABELS = "tile_labels"
        const val FOLDERS = "folders"
        const val TILE_SHAPE = "tile_shape"
        const val SLIDER_PERCENTAGES = "slider_percentages"
        const val HEADER_DATA_USAGE = "header_data_usage"
        const val HEADER_WEATHER = "header_weather"
        const val SPLIT_QS_PAGES = "split_qs_pages"
        const val SPLIT_QS_INDICATOR_LEFT = "split_qs_indicator_left"
        const val TILE_STROKE_STYLE = "tile_stroke_style"
        const val TILE_STROKE_WIDTH = "tile_stroke_width"
        const val SLIDER_STROKE_STYLE = "slider_stroke_style"
        const val SLIDER_STROKE_WIDTH = "slider_stroke_width"
        const val GRADIENT_ENABLED = "gradient_enabled"
        const val GRADIENT_SCOPE = "gradient_scope"
        const val GRADIENT_ROTATION = "gradient_rotation"
        const val NETWORK_CONTROLS = "network_controls"
        const val NETWORK_SPANS = "network_spans"
        const val NETWORK_POSITIONS = "network_positions"
        const val CUSTOM_CONTROLS = "custom_controls"
        const val CUSTOM_SPANS = "custom_spans"
        const val CUSTOM_POSITIONS = "custom_positions"
        val SLIDER_FIELDS =
            mapOf(
                AxQsControl.BRIGHTNESS to "brightness_slider_style",
                AxQsControl.VOLUME to "volume_slider_style",
            )
        val ALL_FIELDS =
            listOf(
                CONTROLS,
                TILES,
                SPANS,
                POSITIONS,
                CONTROL_COLUMNS,
                TILE_COLUMNS,
                LABELS,
                FOLDERS,
                TILE_SHAPE,
                SLIDER_PERCENTAGES,
                HEADER_DATA_USAGE,
                HEADER_WEATHER,
                SPLIT_QS_PAGES,
                SPLIT_QS_INDICATOR_LEFT,
                TILE_STROKE_STYLE,
                TILE_STROKE_WIDTH,
                SLIDER_STROKE_STYLE,
                SLIDER_STROKE_WIDTH,
                GRADIENT_ENABLED,
                GRADIENT_SCOPE,
                GRADIENT_ROTATION,
                NETWORK_CONTROLS,
                NETWORK_SPANS,
                NETWORK_POSITIONS,
                CUSTOM_CONTROLS,
                CUSTOM_SPANS,
                CUSTOM_POSITIONS,
            ) + SLIDER_FIELDS.values

        fun key(style: ModularQsStyle, field: String) = "modular_qs_${style.id}_$field"
    }
}
