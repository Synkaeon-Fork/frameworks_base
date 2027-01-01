/*
 * SPDX-FileCopyrightText: Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.clockmaker

import android.content.Context

internal class ClockQuickLook(
    @Suppress("UNUSED_PARAMETER") context: Context,
    @Suppress("UNUSED_PARAMETER") onChange: () -> Unit,
) {
    val targets: List<Any> = emptyList()

    fun update(@Suppress("UNUSED_PARAMETER") active: Boolean, @Suppress("UNUSED_PARAMETER") userId: Int) {}
}

internal data class ClockQuickLookContent(
    val text: String,
    val isMedia: Boolean = false,
) {
    companion object {
        fun create(
            @Suppress("UNUSED_PARAMETER") targets: List<Any>,
            date: String,
            dateFallback: Boolean,
            weather: ClockWeather?,
            @Suppress("UNUSED_PARAMETER") allowSensitive: Boolean,
        ): ClockQuickLookContent {
            val parts = buildList {
                if (dateFallback && date.isNotBlank()) add(date)
                val w = weather?.let {
                    listOfNotNull(
                        it.temperature.takeIf { s -> s.isNotBlank() },
                        it.condition.takeIf { s -> s.isNotBlank() },
                    ).joinToString(" · ")
                }
                if (!w.isNullOrBlank()) add(w)
            }
            return ClockQuickLookContent(text = parts.joinToString("  •  "))
        }
    }
}
