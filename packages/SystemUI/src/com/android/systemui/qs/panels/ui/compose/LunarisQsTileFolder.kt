/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.systemui.qs.panels.ui.compose

import android.service.quicksettings.Tile.STATE_ACTIVE
import android.service.quicksettings.Tile.STATE_UNAVAILABLE
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.compose.animation.scene.ContentScope
import com.android.systemui.haptics.msdl.qs.TileHapticsViewModel
import com.android.systemui.qs.panels.shared.model.AxQsGridItem
import com.android.systemui.qs.panels.shared.model.AxQsSpan
import com.android.systemui.qs.panels.shared.model.LunarisQsTileFolder
import com.android.systemui.qs.panels.shared.model.LunarisQsTileFolderController
import com.android.systemui.qs.panels.ui.compose.infinitegrid.SmallTileContent
import com.android.systemui.qs.panels.ui.viewmodel.DetailsViewModel
import com.android.systemui.qs.panels.ui.viewmodel.TileViewModel
import com.android.systemui.qs.panels.ui.viewmodel.toIconProvider
import com.android.systemui.qs.panels.ui.viewmodel.toUiState
import com.android.systemui.res.R
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
internal fun ContentScope.LunarisQsTileFolder(
    id: String,
    folder: LunarisQsTileFolder,
    span: AxQsSpan,
    tiles: List<TileViewModel>,
    tileHapticsViewModelFactory: TileHapticsViewModel.Factory,
    detailsViewModel: DetailsViewModel?,
    listening: () -> Boolean,
    modifier: Modifier = Modifier,
) {
    val bySpec = remember(tiles) { tiles.associateBy { it.spec.spec } }
    val directCount = LunarisQsTileFolderController.directTileCount(span, folder.tileSpecs.size)
    var open by remember(id) { mutableStateOf(false) }
    val openLabel = stringResource(R.string.lunaris_qs_folder_open)
    val countLabel =
        stringResource(
            R.string.lunaris_qs_folder_count,
            folder.tileSpecs.size,
            LunarisQsTileFolderController.MAX_TILES,
        )
    val currentListening by rememberUpdatedState(listening)
    LaunchedEffect(Unit) {
        snapshotFlow { currentListening() }
            .distinctUntilChanged()
            .collect { isListening -> if (!isListening) open = false }
    }

    if (open) {
        Dialog(
            onDismissRequest = { open = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(0.92f).heightIn(max = 640.dp),
            ) {
                LunarisFolderScreen(
                    folder = folder,
                    tiles = tiles,
                    tileHapticsViewModelFactory = tileHapticsViewModelFactory,
                    detailsViewModel = detailsViewModel,
                    onDismiss = { open = false },
                )
            }
        }
    }

    LunarisFolderPreview(
        specs = folder.tileSpecs,
        span = span,
        modifier =
            modifier.semantics {
                role = Role.Button
                contentDescription = openLabel
                stateDescription = countLabel
            },
        onClick = { open = true },
        onClickLabel = openLabel,
        tileContent = { spec, index ->
            val tile = bySpec[spec]
            if (tile == null) {
                LunarisFolderUnavailableTile(ModularQsColors.chip())
            } else if (index < directCount) {
                LunarisFolderDirectTile(
                    tile = tile,
                    listening = listening,
                    tileHapticsViewModelFactory = tileHapticsViewModelFactory,
                    detailsViewModel = detailsViewModel,
                )
            } else {
                LunarisFolderSmallTile(tile)
            }
        },
    )
}

@Composable
internal fun LunarisFolderPreview(
    specs: List<String>,
    modifier: Modifier = Modifier,
    span: AxQsSpan = LunarisQsTileFolderController.Span,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    tileContent: @Composable (String, Int) -> Unit,
) {
    val look = LocalModularQsLook.current
    val shape = if (span.rows == 1) look.pillShape else look.cardShape
    val clickModifier =
        if (onClick != null) {
            Modifier.clickable(
                onClickLabel = onClickLabel,
                role = Role.Button,
                onClick = onClick,
            )
        } else {
            Modifier
        }
    Box(
        modifier
            .fillMaxSize()
            .modularSurface(shape)
            .clip(shape)
            .background(AxTileDefaults.backgroundColor())
            .then(clickModifier),
        contentAlignment = Alignment.Center,
    ) {
        if (specs.isEmpty()) {
            Icon(
                Icons.Filled.Folder,
                stringResource(R.string.lunaris_qs_tile_folder),
                modifier = Modifier.size(36.dp),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        } else {
            val members = LunarisQsTileFolderController.previewSpecs(specs, span)
            Layout(
                modifier = Modifier.fillMaxSize(),
                content = {
                    members.forEachIndexed { index, spec ->
                        key(spec) { Box(Modifier.fillMaxSize()) { tileContent(spec, index) } }
                    }
                },
            ) { measurables, constraints ->
                val width = constraints.maxWidth
                val height = constraints.maxHeight
                val side = minOf(width, height)
                val singleCell = span == AxQsSpan.TileDefault
                val vertical = span.columns == 1 && span.rows > 1
                val compact = span.rows == 1 || vertical
                val compactLength = if (vertical) height else width
                val compactThickness = if (vertical) width else height
                val directCount = LunarisQsTileFolderController.directTileCount(span, specs.size)
                val smallCount = (members.size - directCount).coerceAtLeast(0)
                val smallRows = ((smallCount + 1) / 2).coerceAtLeast(1)
                val smallCenters =
                    if (singleCell) {
                        listOf(
                            0.32f to 0.32f,
                            0.68f to 0.32f,
                            0.32f to 0.68f,
                            0.68f to 0.68f,
                        )
                    } else if (compact) {
                        (0 until smallCount).map { index ->
                            val x =
                                if (smallCount == 1) 0.80f
                                else if (index % 2 == 0) 0.73f
                                else 0.87f
                            val y =
                                when (smallRows) {
                                    1 -> 0.5f
                                    2 -> 0.33f + (index / 2) * 0.34f
                                    else -> 0.23f + (index / 2) * 0.27f
                                }
                            x to y
                        }
                    } else {
                        when (smallCount) {
                            0 -> emptyList()
                            1 -> listOf(0.75f to 0.75f)
                            2 -> listOf(0.64f to 0.75f, 0.85f to 0.75f)
                            3 -> listOf(0.64f to 0.64f, 0.85f to 0.64f, 0.75f to 0.85f)
                            4 ->
                                listOf(
                                    0.64f to 0.64f,
                                    0.85f to 0.64f,
                                    0.64f to 0.85f,
                                    0.85f to 0.85f,
                                )
                            else ->
                                listOf(
                                    0.65f to 0.64f,
                                    0.84f to 0.64f,
                                    0.59f to 0.84f,
                                    0.75f to 0.84f,
                                    0.91f to 0.84f,
                                )
                        }
                    }
                val largeCenters =
                    if (compact) {
                        listOf(0.18f to 0.5f, 0.50f to 0.5f, 0.82f to 0.5f)
                    } else {
                        listOf(
                            0.26f to 0.26f,
                            0.74f to 0.26f,
                            0.26f to 0.74f,
                            0.74f to 0.74f,
                        )
                    }
                val centers = largeCenters.take(directCount) + smallCenters
                val placeables =
                    measurables.mapIndexed { index, measurable ->
                        val size =
                            if (singleCell) {
                                side * 0.30f
                            } else if (compact) {
                                if (index < directCount)
                                    minOf(compactThickness * 0.62f, compactLength * 0.24f)
                                else
                                    minOf(
                                        compactLength * 0.105f,
                                        compactThickness * if (smallRows == 3) 0.21f else 0.26f,
                                    )
                            } else {
                                side * if (index < directCount) 0.39f else 0.18f
                            }
                        measurable.measure(Constraints.fixed(size.roundToInt(), size.roundToInt()))
                    }
                layout(width, height) {
                    placeables.forEachIndexed { index, placeable ->
                        val (x, y) = centers[index]
                        placeable.placeRelative(
                            (width * (if (vertical) y else x) - placeable.width / 2f).roundToInt(),
                            (height * (if (vertical) x else y) - placeable.height / 2f)
                                .roundToInt(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun LunarisFolderUnavailableTile(color: Color) {
    Box(Modifier.fillMaxSize().clip(CircleShape).background(color))
}

@Composable
private fun ContentScope.LunarisFolderDirectTile(
    tile: TileViewModel,
    listening: () -> Boolean,
    tileHapticsViewModelFactory: TileHapticsViewModel.Factory,
    detailsViewModel: DetailsViewModel?,
) {
    val coroutineScope = rememberCoroutineScope()
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        this@LunarisFolderDirectTile.AxTile(
            tile = tile,
            iconOnly = true,
            span = AxQsSpan.TileDefault,
            fillHeight = true,
            compactIconSize = axQsTileIconSize(minOf(maxWidth, maxHeight)),
            tileShapeOverride = CircleShape,
            squishiness = { 1f },
            coroutineScope = coroutineScope,
            bounceableInfo = null,
            tileHapticsViewModelFactory = tileHapticsViewModelFactory,
            interactionSource = null,
            modifier = Modifier.fillMaxSize(),
            isVisible = listening,
            detailsViewModel = detailsViewModel,
        )
    }
}

@Composable
private fun LunarisFolderSmallTile(tile: TileViewModel) {
    val state by tile.state.collectAsStateWithLifecycle(tile.currentState)
    val resources = LocalResources.current
    val uiState = remember(state, resources) { state.toUiState(resources) }
    val active = uiState.visualState == STATE_ACTIVE
    val unavailable = uiState.visualState == STATE_UNAVAILABLE
    val background by
        animateColorAsState(
            targetValue =
                when {
                    active -> MaterialTheme.colorScheme.primary
                    unavailable -> ModularQsColors.unavailableSurface()
                    else -> ModularQsColors.chip()
                },
            label = "FolderSmallTileBg",
        )
    val tint by
        animateColorAsState(
            targetValue =
                when {
                    active -> MaterialTheme.colorScheme.onPrimary
                    unavailable -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    else -> MaterialTheme.colorScheme.onSurface
                },
            label = "FolderSmallTileTint",
        )
    val iconProvider = remember(state) { state.toIconProvider() }
    BoxWithConstraints(
        Modifier.fillMaxSize().clip(CircleShape).background(background).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        SmallTileContent(
            iconProvider = { getAxTileIcon(iconProvider) },
            color = tint,
            size = { minOf(maxWidth, maxHeight) * 0.55f },
        )
    }
}

@Composable
private fun ContentScope.LunarisFolderScreen(
    folder: LunarisQsTileFolder,
    tiles: List<TileViewModel>,
    tileHapticsViewModelFactory: TileHapticsViewModel.Factory,
    detailsViewModel: DetailsViewModel?,
    onDismiss: () -> Unit,
) {
    val bySpec = remember(tiles) { tiles.associateBy { it.spec.spec } }
    val memberTiles = remember(folder.tileSpecs, bySpec) { folder.tileSpecs.mapNotNull(bySpec::get) }
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val title = stringResource(R.string.lunaris_qs_tile_folder)

    Column(
        Modifier.fillMaxWidth().padding(16.dp).semantics { paneTitle = title },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onDismiss) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.accessibility_back),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            )
        }
        val items =
            memberTiles.map { tile ->
                val span = folder.tileSpans[tile.spec.spec] ?: AxQsSpan.TileDefault
                AxQsGridItem(
                    id = tile.spec.spec,
                    span = span,
                    minSpan = AxQsSpan.TileDefault,
                    maxSpan = AxQsSpan.controlTileMax(4),
                    value = tile,
                )
            }
        val scale = LocalTileScale.current
        Box(Modifier.fillMaxWidth().verticalScroll(scrollState)) {
            AxQsGrid(
                items = items,
                columns = 4,
                rowHeight = AxTileDefaults.TileHeight * scale,
                spacing = AxTileDefaults.TileSpacing * scale,
                squareCells = true,
                modifier = Modifier.fillMaxWidth(),
            ) { item ->
                BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val shape =
                        if (item.span.rows == 1) LocalModularQsLook.current.pillShape
                        else LocalModularQsLook.current.cardShape
                    this@LunarisFolderScreen.AxTile(
                        tile = item.value,
                        iconOnly = item.span.columns == 1,
                        span = item.span,
                        fillHeight = true,
                        compactIconSize = axQsTileIconSize(minOf(maxWidth, maxHeight)),
                        tileShapeOverride = shape,
                        squishiness = { 1f },
                        coroutineScope = coroutineScope,
                        bounceableInfo = null,
                        tileHapticsViewModelFactory = tileHapticsViewModelFactory,
                        interactionSource = null,
                        modifier = Modifier.fillMaxSize(),
                        isVisible = { true },
                        detailsViewModel = detailsViewModel,
                    )
                }
            }
        }
    }
}
