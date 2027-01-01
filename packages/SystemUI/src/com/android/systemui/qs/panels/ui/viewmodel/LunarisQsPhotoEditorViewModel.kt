/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.systemui.qs.panels.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.android.systemui.qs.panels.data.repository.LunarisQsPhotoStorage
import com.android.systemui.qs.panels.shared.model.AxQsLayout
import com.android.systemui.qs.panels.shared.model.LunarisQsPhotoFrame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LunarisQsPhotoEditorViewModel(application: Application) : AndroidViewModel(application) {
    private var layout: AxQsLayout = AxQsLayout.QS
    private var initialPhoto: LunarisQsPhotoFrame = LunarisQsPhotoFrame()
    private var initialized = false

    var photo by mutableStateOf(LunarisQsPhotoFrame())
        private set

    var busy by mutableStateOf(false)
        private set

    var finished by mutableStateOf(false)
        private set

    fun init(targetLayout: AxQsLayout) {
        if (initialized) return
        initialized = true
        layout = targetLayout
        val context = getApplication<Application>()
        val userId = context.userId
        val loaded =
            LunarisQsPhotoFrame.fromJson(
                Settings.Secure.getStringForUser(
                    context.contentResolver,
                    LunarisQsPhotoFrame.settingKey(layout),
                    userId,
                ),
                userId,
            )
        initialPhoto = loaded
        photo = loaded
        viewModelScope.launch { LunarisQsPhotoStorage.prune(context, userId, loaded.fileName) }
    }

    fun change(updated: LunarisQsPhotoFrame) {
        photo = updated
    }

    fun importPhoto(uri: Uri?) {
        if (uri == null || busy) return
        val context = getApplication<Application>()
        val userId = context.userId
        val previousDraft = photo
        busy = true
        viewModelScope.launch {
            try {
                val fileName = LunarisQsPhotoStorage.importPhoto(context, uri, layout, userId)
                photo = photo.copy(userId = userId, fileName = fileName, positionX = .5f, positionY = .5f, zoom = 1f)
                if (previousDraft.fileName != initialPhoto.fileName) {
                    LunarisQsPhotoStorage.deleteDraft(context, previousDraft)
                }
            } catch (_: Throwable) {
                // Keep previous photo on import error
            } finally {
                busy = false
            }
        }
    }

    fun save() {
        if (busy) return
        val context = getApplication<Application>()
        val userId = context.userId
        val toSave = photo.copy(userId = userId)
        val oldPhoto = initialPhoto
        busy = true
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                Settings.Secure.putStringForUser(
                    context.contentResolver,
                    LunarisQsPhotoFrame.settingKey(layout),
                    toSave.toJson(),
                    userId,
                )
                if (oldPhoto.fileName != null && oldPhoto.fileName != toSave.fileName) {
                    LunarisQsPhotoStorage.deleteDraft(context, oldPhoto)
                }
            }
            busy = false
            finished = true
        }
    }

    fun cancel() {
        if (busy) return
        val context = getApplication<Application>()
        val draft = photo
        busy = true
        viewModelScope.launch {
            if (draft.fileName != initialPhoto.fileName) {
                LunarisQsPhotoStorage.deleteDraft(context, draft)
            }
            busy = false
            finished = true
        }
    }
}
