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

package com.android.systemui.statusbar.quickactions.ui.compose

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.android.internal.graphics.drawable.BackgroundBlurDrawable
import com.android.axion.blur.LocalAxBlurEnabled
import kotlin.math.roundToInt

internal class PopupBlurHost(context: Context) : View(context) {
    private val bounds = RectF()
    private val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val overlayPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var blurDrawable: BackgroundBlurDrawable? = null
    private var blurEnabled = false
    private var shape: Shape? = null
    private var shapeDensity = Density(context.resources.displayMetrics.density)
    private var shapeLayoutDirection = LayoutDirection.Ltr
    private var clipPath: AndroidPath? = null
    private var cornerRadiusPx = 0f
    private var overlayColor = 0
    private var blurAlpha = 255
    private val blurRadiusPx = (32f * context.resources.displayMetrics.density).roundToInt()

    fun updateAppearance(
        shape: Shape,
        density: Density,
        layoutDirection: LayoutDirection,
        overlayColor: Int,
        fallbackColor: Int,
        enabled: Boolean,
        blurAlpha: Int,
    ) {
        if (
            this.shape != shape ||
                shapeDensity != density ||
                shapeLayoutDirection != layoutDirection
        ) {
            this.shape = shape
            shapeDensity = density
            shapeLayoutDirection = layoutDirection
            clipPath = null
        }
        this.overlayColor = overlayColor
        this.blurAlpha = blurAlpha
        this.blurEnabled = enabled
        fallbackPaint.color = fallbackColor
        overlayPaint.color = overlayColor
        updateBlurDrawable()
        invalidate()
    }

    private fun updateBlurDrawable() {
        val drawable = blurDrawable ?: return
        if (blurEnabled && width > 0 && height > 0 && blurAlpha > 0) {
            drawable.setBlurRadius((blurRadiusPx * (blurAlpha / 255f)).roundToInt())
            drawable.setCornerRadius(cornerRadiusPx)
            drawable.setBounds(0, 0, width, height)
            drawable.setColor(0)
        } else {
            drawable.setBlurRadius(0)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        bounds.set(0f, 0f, w.toFloat(), h.toFloat())
        clipPath = null
        updateBlurDrawable()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        blurDrawable =
            try {
                viewRootImpl?.createBackgroundBlurDrawable()?.also { it.callback = this }
            } catch (_: Throwable) {
                null
            }
        updateBlurDrawable()
        (parent as? ViewGroup)?.layoutTransition = null
    }

    override fun onDetachedFromWindow() {
        blurDrawable?.setBlurRadius(0)
        blurDrawable?.callback = null
        blurDrawable = null
        super.onDetachedFromWindow()
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (!isVisible) {
            blurDrawable?.setBlurRadius(0)
        } else {
            updateBlurDrawable()
        }
    }

    override fun verifyDrawable(who: Drawable): Boolean =
        who == blurDrawable || super.verifyDrawable(who)

    override fun draw(canvas: Canvas) {
        if (width <= 0 || height <= 0 || blurAlpha == 0) return
        val currentShape = shape ?: return
        val path =
            clipPath
                ?: run {
                    val outline =
                        currentShape.createOutline(
                            Size(width.toFloat(), height.toFloat()),
                            shapeLayoutDirection,
                            shapeDensity,
                        )
                    cornerRadiusPx =
                        when (outline) {
                            is Outline.Rounded -> outline.roundRect.topLeftCornerRadius.x
                            is Outline.Generic ->
                                if (currentShape is LunarisBarSquircle)
                                    minOf(
                                        with(shapeDensity) { currentShape.radius.toPx() },
                                        width / 2f,
                                        height / 2f,
                                    )
                                else 0f
                            is Outline.Rectangle -> 0f
                        }
                    Path()
                        .apply {
                            when (outline) {
                                is Outline.Generic -> addPath(outline.path)
                                is Outline.Rounded -> addRoundRect(outline.roundRect)
                                is Outline.Rectangle -> addRect(outline.rect)
                            }
                        }
                        .asAndroidPath()
                        .also { clipPath = it }
                }
        val drawable = blurDrawable
        if (blurEnabled && drawable != null) {
            drawable.setCornerRadius(cornerRadiusPx)
            drawable.setBounds(0, 0, width, height)
            drawable.setBlurRadius((blurRadiusPx * (blurAlpha / 255f)).roundToInt())
            val save = canvas.save()
            canvas.clipPath(path)
            drawable.draw(canvas)
            overlayPaint.color = overlayColor
            overlayPaint.alpha =
                ((android.graphics.Color.alpha(overlayColor) * blurAlpha) / 255).coerceIn(0, 255)
            canvas.drawRect(bounds, overlayPaint)
            canvas.restoreToCount(save)
        } else {
            canvas.drawPath(path, fallbackPaint)
        }
    }
}

@Composable
internal fun PopupBlurBackground(
    shape: Shape,
    overlayColor: Int,
    fallbackColor: Int,
    modifier: Modifier = Modifier,
    blurAlpha: Float = 1f,
) {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val enabled = LocalAxBlurEnabled.current
    AndroidView(
        factory = { PopupBlurHost(it) },
        update = { view ->
            view.updateAppearance(
                shape,
                density,
                layoutDirection,
                overlayColor,
                fallbackColor,
                enabled,
                (blurAlpha.coerceIn(0f, 1f) * 255).roundToInt(),
            )
        },
        modifier = modifier.clip(shape),
    )
}

@Composable
internal fun RedesignedMediaPopupBackground(shape: Shape) {
    PopupBlurBackground(
        shape = shape,
        overlayColor = 0x750E0E10,
        fallbackColor = 0xE6141416.toInt(),
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
fun PopupSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    shadowElevation: Dp = 12.dp,
    animateContentAsUnit: Boolean = true,
    content: @Composable () -> Unit,
) {
    val animatedContent: @Composable () -> Unit = {
        if (animateContentAsUnit && LocalLunarisBarState.current.alternativeAnimation) {
            Box(Modifier.islandPopupRow(0), propagateMinConstraints = true) { content() }
        } else content()
    }
    if (LocalIslandPopupContentOnly.current) {
        CompositionLocalProvider(LocalContentColor provides LocalLunarisBarColors.current.content) {
            Box(modifier, propagateMinConstraints = true) { animatedContent() }
        }
    } else {
        LunarisBarSurface(modifier = modifier, shape = shape) { animatedContent() }
    }
}
