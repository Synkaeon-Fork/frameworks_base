/*
 * Copyright (C) 2026 RisingOS Revived Android Project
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

package com.android.systemui.synkaeon.scene.lockscreen

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.annotation.IdRes
import androidx.annotation.LayoutRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.compose.animation.scene.ElementContentScope
import com.android.compose.animation.scene.MovableElementContentScope
import com.android.systemui.communal.domain.interactor.WidgetTrampolineInteractor
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.lockscreen.KeyguardWidgetHostController
import com.android.systemui.lockscreen.LockScreenWidgets
import com.android.systemui.lockscreen.WidgetViewport
import com.android.systemui.plugins.ActivityStarter
import com.android.systemui.plugins.FalsingManager
import com.android.systemui.plugins.keyguard.ui.composable.elements.BaseLockscreenElement
import com.android.systemui.plugins.keyguard.ui.composable.elements.BaseLockscreenElement.ElementSource
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElement
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElementProvider
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenScope
import com.android.systemui.plugins.keyguard.ui.composable.elements.MovableLockscreenElement
import com.android.systemui.res.R
import com.android.systemui.settings.UserTracker
import com.android.systemui.shade.ShadeDisplayAware
import com.android.systemui.statusbar.phone.SystemUIDialogFactory
import com.android.systemui.statusbar.policy.KeyguardStateController
import com.android.systemui.synkaeon.scene.SynkaeonLockscreenKeys
import javax.inject.Inject

/**
 * The AOD style, the OmniJaws weather, the info widgets and the lock screen widgets as lockscreen
 * elements. The views bind themselves when attached and handle their own visibility; the legacy
 * lockscreen adds them in AODStyleSection, KeyguardWeatherViewSection, InfoWidgetsSection and
 * KeyguardWidgetViewSection.
 */
@SysUISingleton
class LockscreenViewsElementProvider
@Inject
constructor(
    @param:ShadeDisplayAware private val context: Context,
    private val activityStarter: ActivityStarter,
    private val falsingManager: FalsingManager,
    private val userTracker: UserTracker,
    private val keyguardStateController: KeyguardStateController,
    private val trampolineInteractor: WidgetTrampolineInteractor,
    private val dialogFactory: SystemUIDialogFactory,
) : LockscreenElementProvider {
    override val elements: List<BaseLockscreenElement> by lazy {
        listOf(AodStyleElement(), WeatherElement(), InfoWidgetsElement(), WidgetsElement())
    }

    private inner class AodStyleElement : LockscreenElement {
        override val key = SynkaeonLockscreenKeys.AodStyle
        override val context = this@LockscreenViewsElementProvider.context
        override val source = ElementSource.STANDARD

        @Composable
        override fun LockscreenScope<ElementContentScope>.LockscreenElement() {
            SynkaeonLockscreenAndroidView(
                factory = { inflate(it, R.layout.keyguard_aod_style, R.id.aod_ls) },
                modifier = Modifier.fillMaxWidth().burnInAware(isClock = true),
            )
        }
    }

    private inner class WeatherElement : LockscreenElement {
        override val key = SynkaeonLockscreenKeys.Weather
        override val context = this@LockscreenViewsElementProvider.context
        override val source = ElementSource.STANDARD

        @Composable
        override fun LockscreenScope<ElementContentScope>.LockscreenElement() {
            SynkaeonLockscreenAndroidView(
                factory = {
                    inflate(it, R.layout.keyguard_weather_area, R.id.keyguard_weather_area)
                },
                modifier = Modifier.fillMaxWidth().burnInAware(isClock = false).nonAuthUI(),
            )
        }
    }

    private inner class InfoWidgetsElement : MovableLockscreenElement {
        override val key = SynkaeonLockscreenKeys.InfoWidgets
        override val context = this@LockscreenViewsElementProvider.context
        override val source = ElementSource.STANDARD

        @Composable
        override fun LockscreenScope<MovableElementContentScope>.LockscreenElement() {
            SynkaeonLockscreenAndroidView(
                factory = {
                    inflate(it, R.layout.keyguard_info_widgets, R.id.keyguard_info_widgets)
                },
                modifier = Modifier.fillMaxWidth().burnInAware(isClock = false).nonAuthUI(),
            )
        }
    }

    private inner class WidgetsElement : MovableLockscreenElement {
        override val key = SynkaeonLockscreenKeys.Widgets
        override val context = this@LockscreenViewsElementProvider.context
        override val source = ElementSource.STANDARD

        @Composable
        override fun LockscreenScope<MovableElementContentScope>.LockscreenElement() {
            SynkaeonLockscreenAndroidView(
                factory = { context -> WidgetsContainer(context) },
                onRelease = { container -> container.release() },
                modifier = Modifier.fillMaxWidth().burnInAware(isClock = false).nonAuthUI(),
            )
        }
    }

    /** [LockScreenWidgets] and the third-party app widgets viewport with its host controller. */
    private inner class WidgetsContainer(context: Context) : LinearLayout(context) {
        private val appWidgets =
            WidgetViewport(context).apply {
                id = R.id.keyguard_app_widgets
                visibility = View.GONE
                val padding = (16 * resources.displayMetrics.density).toInt()
                setPadding(padding, 0, padding, 0)
                clipToPadding = true
                val reserved = (96 * resources.displayMetrics.density).toInt()
                maximumHeightFor = { available ->
                    minOf(
                        (resources.displayMetrics.heightPixels * 0.45f).toInt(),
                        available - reserved,
                    )
                }
            }
        private val controller =
            KeyguardWidgetHostController(
                context,
                appWidgets,
                activityStarter,
                falsingManager,
                userTracker,
                keyguardStateController,
                trampolineInteractor,
                dialogFactory,
            )

        init {
            orientation = VERTICAL
            val parent = FrameLayout(context)
            addView(
                (LayoutInflater.from(context).inflate(R.layout.keyguard_clock_widgets, parent, false)
                        as LockScreenWidgets)
                    .apply { id = R.id.keyguard_widgets }
            )
            addView(appWidgets)
            controller.attach()
        }

        fun release() {
            controller.detach()
        }
    }

    /** Inflates with a parent, which the layouts need for their layout params. */
    private fun inflate(context: Context, @LayoutRes layout: Int, @IdRes id: Int): View =
        LayoutInflater.from(context).inflate(layout, FrameLayout(context), false).also {
            it.id = id
        }
}
