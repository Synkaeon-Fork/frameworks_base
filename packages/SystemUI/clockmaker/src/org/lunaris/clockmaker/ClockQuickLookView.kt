/*
 * SPDX-FileCopyrightText: Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.clockmaker

import android.content.Context
import android.widget.TextView

internal class ClockQuickLookView(context: Context) : TextView(context) {
    private var displayText = ""

    init {
        isClickable = false
    }

    fun setAodProgress(@Suppress("UNUSED_PARAMETER") progress: Float) {}

    fun bind(
        content: ClockQuickLookContent,
        @Suppress("UNUSED_PARAMETER") dozing: Boolean,
        @Suppress("UNUSED_PARAMETER") onAction: ((Any) -> Unit)?,
    ) {
        if (displayText != content.text) {
            displayText = content.text
            text = displayText
        }
    }
}
