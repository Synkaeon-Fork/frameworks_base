/*
 * Copyright (C) 2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.panels.ui.compose

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.android.systemui.qs.panels.shared.model.AxQsSpan
import com.android.systemui.qs.panels.ui.media.AxMediaPanel
import com.android.systemui.qs.panels.ui.viewmodel.AxMediaViewModel
import com.android.systemui.qs.panels.ui.viewmodel.TileViewModel
import com.android.systemui.media.remedia.ui.viewmodel.MediaViewModel

private data class SplitQsPageTab(val icon: ImageVector, val label: String)

private val SplitQsTabs =
    listOf(
        SplitQsPageTab(Icons.Rounded.Favorite, "Main"),
        SplitQsPageTab(Icons.Rounded.MusicNote, "Media"),
        SplitQsPageTab(Icons.Rounded.Wifi, "Network"),
        SplitQsPageTab(Icons.Rounded.Circle, "Custom"),
    )

@Composable
internal fun ModularSplitQsHost(
    indicatorOnLeft: Boolean,
    mediaViewModel: AxMediaViewModel,
    mediaViewModelFactory: MediaViewModel.Factory,
    connectivityTiles: List<TileViewModel>,
    networkPage: @Composable () -> Unit,
    customPage: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    mainPage: @Composable () -> Unit,
) {
    var selectedPage by remember { mutableIntStateOf(0) }
    val rail: @Composable () -> Unit = {
        Column(
            modifier = Modifier.width(28.dp).padding(vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SplitQsTabs.forEachIndexed { index, tab ->
                val selected = index == selectedPage
                val alpha by animateFloatAsState(if (selected) 0.95f else 0.35f, label = "SplitTabAlpha")
                val scale by animateFloatAsState(if (selected) 1.15f else 0.9f, label = "SplitTabScale")
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.label,
                    tint = ModularQsColors.onPanel(),
                    modifier =
                        Modifier.size(if (index == 3) 14.dp else 18.dp)
                            .graphicsLayer {
                                this.alpha = alpha
                                scaleX = scale
                                scaleY = scale
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { selectedPage = index },
                            ),
                )
            }
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (indicatorOnLeft) rail()
        Box(Modifier.weight(1f)) {
            AnimatedContent(
                targetState = selectedPage,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "ModularSplitQsPage",
            ) { page ->
                when (page) {
                    1 ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            AxMediaPanel(
                                viewModel = mediaViewModel,
                                span = AxQsSpan(4, 2),
                                mediaViewModelFactory = mediaViewModelFactory,
                                modifier = Modifier.fillMaxWidth().height(180.dp),
                                showPlaceholder = true,
                            )
                            ModularDataUsageCard(
                                span = AxQsSpan(4, 1),
                                modifier = Modifier.fillMaxWidth().height(76.dp),
                            )
                        }
                    2 -> networkPage()
                    3 -> customPage()
                    else -> mainPage()
                }
            }
        }
        if (!indicatorOnLeft) rail()
    }
}
