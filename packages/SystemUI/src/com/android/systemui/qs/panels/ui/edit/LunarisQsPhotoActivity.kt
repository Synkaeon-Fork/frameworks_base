/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */
@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.android.systemui.qs.panels.ui.edit

import android.content.ActivityNotFoundException
import android.os.Bundle
import android.provider.Settings
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.compose.theme.PlatformTheme
import com.android.systemui.qs.panels.shared.model.AxQsLayout
import com.android.systemui.qs.panels.shared.model.LunarisQsPhotoFilter
import com.android.systemui.qs.panels.shared.model.LunarisQsPhotoFrame
import com.android.systemui.qs.panels.shared.model.ModularQsStyle
import com.android.systemui.qs.panels.shared.model.NothingQsPalette
import com.android.systemui.qs.panels.ui.compose.LunarisQsPhotoCard
import com.android.systemui.qs.panels.ui.compose.ModularQsTheme
import com.android.systemui.qs.panels.ui.viewmodel.LunarisQsPhotoEditorViewModel
import com.android.systemui.res.R
import kotlin.math.roundToInt

class LunarisQsPhotoActivity : ComponentActivity() {
    private val editor: LunarisQsPhotoEditorViewModel by viewModels()
    private val picker =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            editor.importPhoto(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        enableEdgeToEdge()
        val layout =
            AxQsLayout.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_LAYOUT) }
                ?: AxQsLayout.QS
        editor.init(layout)
        onBackPressedDispatcher.addCallback(this) { editor.cancel() }
        setContent {
            LaunchedEffect(editor.finished) { if (editor.finished) finish() }
            PlatformTheme {
                Surface(Modifier.fillMaxSize()) {
                    PhotoEditorContent(
                        photo = editor.photo,
                        busy = editor.busy,
                        onChange = editor::change,
                        onChoose = ::choosePhoto,
                        onSave = editor::save,
                        onCancel = editor::cancel,
                    )
                }
            }
        }
    }

    private fun choosePhoto() {
        try {
            picker.launch(arrayOf("image/*"))
        } catch (_: ActivityNotFoundException) {
        } catch (_: SecurityException) {
        }
    }

    companion object {
        const val EXTRA_LAYOUT = "layout"
    }
}

@Composable
private fun PhotoEditorContent(
    photo: LunarisQsPhotoFrame,
    busy: Boolean,
    onChange: (LunarisQsPhotoFrame) -> Unit,
    onChoose: () -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.modular_qs_photo),
            style = MaterialTheme.typography.headlineSmall,
        )
        val context = LocalContext.current
        val qsStyle =
            remember(context) {
                ModularQsStyle.fromSetting(
                    Settings.System.getIntForUser(
                        context.contentResolver,
                        Settings.System.QS_PANEL_STYLE,
                        0,
                        context.userId,
                    )
                ) ?: ModularQsStyle.AXION
            }
        val nothingPalette =
            remember(context) {
                NothingQsPalette.fromSetting(
                    Settings.System.getIntForUser(
                        context.contentResolver,
                        Settings.System.QS_NOTHING_COLOR_STYLE,
                        NothingQsPalette.FLAT.ordinal,
                        context.userId,
                    )
                )
            }
        Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
            ModularQsTheme(
                style = qsStyle,
                nothingPalette = nothingPalette,
                colorOsArtFill = false,
            ) {
                LunarisQsPhotoCard(
                    photo = photo,
                    playing = true,
                    onPositionChanged = { x, y ->
                        onChange(photo.copy(positionX = x, positionY = y))
                    },
                    modifier = Modifier.size(180.dp),
                )
            }
            if (busy) CircularProgressIndicator()
        }
        Button(onClick = onChoose, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.lunaris_qs_photo_pick))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LunarisQsPhotoFilter.entries.forEach { filter ->
                FilterChip(
                    selected = photo.filter == filter,
                    onClick = { onChange(photo.copy(filter = filter)) },
                    label = { Text(filter.name.lowercase().replaceFirstChar(Char::uppercase)) },
                )
            }
        }
        Text("Zoom: ${(photo.zoom * 100).roundToInt()}%")
        Slider(
            value = photo.zoom,
            onValueChange = { onChange(photo.copy(zoom = it)) },
            valueRange = 1f..3f,
        )
        Text("Corner radius: ${photo.cornerDp}dp")
        Slider(
            value = photo.cornerDp.toFloat(),
            onValueChange = { onChange(photo.copy(cornerDp = it.roundToInt())) },
            valueRange = 0f..48f,
        )
        Text("Border: ${photo.borderDp}dp")
        Slider(
            value = photo.borderDp.toFloat(),
            onValueChange = { onChange(photo.copy(borderDp = it.roundToInt())) },
            valueRange = 0f..15f,
        )
        Text("Dim: ${(photo.dim * 100).roundToInt()}%")
        Slider(
            value = photo.dim,
            onValueChange = { onChange(photo.copy(dim = it)) },
            valueRange = 0f..0.8f,
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onCancel, enabled = !busy) {
                Text(stringResource(android.R.string.cancel))
            }
            Button(onClick = onSave, enabled = !busy) {
                Text(stringResource(android.R.string.ok))
            }
        }
    }
}
