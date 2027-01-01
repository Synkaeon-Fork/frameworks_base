/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.widget

/** A [GroupSectionDividerMixin] that can also be a normal row of its section. */
interface OptionalSectionDividerMixin : GroupSectionDividerMixin {
    fun isSectionDivider(): Boolean
}
