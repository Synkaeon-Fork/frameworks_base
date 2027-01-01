/*
 * Copyright (C) 2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.quickactions.popups.ui.model

import com.android.systemui.common.shared.model.ContentDescription
import com.android.systemui.statusbar.quickactions.popups.shared.model.PopupActionRole
import com.android.systemui.statusbar.quickactions.shared.model.PopupChipContent
import com.android.systemui.statusbar.quickactions.shared.model.PopupContentModel
import com.android.systemui.statusbar.quickactions.shared.model.QuickActionChipModel
import com.android.systemui.statusbar.quickactions.shared.model.SystemEventKind
import com.android.systemui.statusbar.quickactions.shared.model.chipText

internal val QuickActionChipModel.PopupChip.sourceAppName: String?
    get() =
        when (val content = popupContent) {
            is PopupContentModel.SystemEvent -> content.appName
            is PopupContentModel.LiveScore -> content.model.appName
            else -> null
        }

internal fun QuickActionChipModel.PopupChip.redacted(hiddenText: String): QuickActionChipModel.PopupChip =
    when (val content = popupContent) {
        is PopupContentModel.SystemEvent -> redactedEvent(content, hiddenText)
        is PopupContentModel.LiveScore ->
            copy(
                chipContent = null,
                contentDescription = ContentDescription.Loaded(content.model.appName),
                popupContent =
                    content.copy(
                        model =
                            content.model.copy(
                                title = content.model.appName,
                                score = "",
                                subtitle = hiddenText,
                            )
                    ),
            )
        is PopupContentModel.Alarm -> {
            val title = content.model.title
            copy(
                chipContent = PopupChipContent.Text(title),
                contentDescription = ContentDescription.Loaded(title),
                popupContent =
                    content.copy(
                        model =
                            content.model.copy(
                                chipTimeText = title,
                                fullTimeText = title,
                                dayText = "",
                            )
                    ),
            )
        }
        else -> this
    }

private fun QuickActionChipModel.PopupChip.redactedEvent(
    content: PopupContentModel.SystemEvent,
    hiddenText: String,
): QuickActionChipModel.PopupChip {
    val appName = content.appName.orEmpty()
    return when (content.kind) {
        SystemEventKind.Notification,
        SystemEventKind.Ongoing ->
            copy(
                chipContent =
                    (if (content.kind == SystemEventKind.Notification) chipText
                    else content.progress?.let { "${(it * 100).toInt()}%" })
                        ?.let { PopupChipContent.Text(it) },
                contentDescription = ContentDescription.Loaded("$appName: $hiddenText"),
                popupContent =
                    content.copy(
                        title = appName,
                        text = hiddenText,
                        actions = content.actions.filter { it.role == PopupActionRole.OpenApp },
                        icon = icons.firstOrNull()?.icon,
                        hasTransferIcon = false,
                        prominentText = null,
                        image = null,
                        reply = null,
                        live = null,
                    ),
            )
        SystemEventKind.Call ->
            copy(
                contentDescription =
                    ContentDescription.Loaded(
                        listOfNotNull(appName, content.prominentText).joinToString(": ")
                    ),
                popupContent =
                    content.copy(
                        title = appName,
                        text = "",
                        actions = content.actions.filter { it.role != PopupActionRole.CallMessage },
                        icon = content.appIcon,
                        appName = null,
                        callPhoneNumber = null,
                        callContactUri = null,
                        callHasRealPhoto = false,
                        callHasCallerImage = false,
                    ),
            )
        SystemEventKind.Timer ->
            copy(
                contentDescription = ContentDescription.Loaded(content.title),
                popupContent = content.copy(text = ""),
            )
        SystemEventKind.Recording ->
            copy(
                contentDescription =
                    ContentDescription.Loaded(content.prominentText ?: content.title),
                popupContent =
                    content.copy(
                        text = "",
                        actions = content.actions.filter { it.role in RECORDING_CONTROLS },
                    ),
            )
        else -> this
    }
}

internal fun QuickActionChipModel.PopupChip.withoutContent(contentDescription: String?): QuickActionChipModel.PopupChip =
    copy(
        chipContent = notificationCount?.coerceAtLeast(1)?.toString()?.let { PopupChipContent.Text(it) },
        contentDescription = contentDescription?.let { ContentDescription.Loaded(it) },
        popupContent = PopupContentModel.None,
        isPopupShown = false,
        isPopupStacked = false,
        showPopup = {},
        showStackedPopup = {},
        hidePopup = {},
        autoPopupRequest = null,
        autoPopupDurationMs = 0L,
        dismissNotification = null,
    )

private val RECORDING_CONTROLS =
    setOf(
        PopupActionRole.PauseRecording,
        PopupActionRole.ResumeRecording,
        PopupActionRole.StopRecording,
    )
