/*
 * SPDX-FileCopyrightText: Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.systemui.clocks

import android.graphics.Matrix
import android.view.View

/**
 * Lightweight transform helper used by HyperClockView and ClockStyle to compute global
 * screen matrices and apply 3D tilt/rotation without depending on external clockmaker modules.
 */
internal object ClockViewTransform {
    fun cameraDistance(width: Int, height: Int, density: Float): Float {
        val extent = maxOf(width, height)
        return maxOf(extent * 4f, 1280f * density)
    }

    fun applyClockTransform(view: View, rotation: Int, tiltX: Int, tiltY: Int) {
        view.pivotX = view.width / 2f
        view.pivotY = view.height / 2f
        if (view.width > 0 && view.height > 0) {
            view.cameraDistance = cameraDistance(
                view.width,
                view.height,
                view.resources.displayMetrics.density,
            )
        }
        view.rotation = rotation.coerceIn(-180, 180).toFloat()
        view.rotationX = tiltX.coerceIn(-75, 75).toFloat()
        view.rotationY = tiltY.coerceIn(-75, 75).toFloat()
    }

    fun toGlobal(view: View, matrix: Matrix): Boolean {
        matrix.reset()
        return append(view, matrix)
    }

    private fun append(view: View, matrix: Matrix): Boolean {
        val parent = view.parent as? View
        if (parent != null) {
            if (!append(parent, matrix)) return false
            matrix.preTranslate(-parent.scrollX.toFloat(), -parent.scrollY.toFloat())
        } else {
            view.transformMatrixToGlobal(matrix)
            if (!view.matrix.isIdentity) {
                val inverse = Matrix()
                if (!view.matrix.invert(inverse)) return false
                matrix.preConcat(inverse)
            }
            matrix.preTranslate(-view.left.toFloat(), -view.top.toFloat())
        }
        matrix.preTranslate(view.left.toFloat(), view.top.toFloat())
        view.animationMatrix?.let { matrix.preConcat(it) }
        matrix.preConcat(view.matrix)
        return true
    }
}
