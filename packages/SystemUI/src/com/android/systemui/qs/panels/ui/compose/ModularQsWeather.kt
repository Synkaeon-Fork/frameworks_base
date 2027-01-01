/*
 * Copyright (C) 2026 Synkaeon / RisingOS Revived
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.panels.ui.compose

import android.content.Intent
import android.database.ContentObserver
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.android.systemui.Dependency
import com.android.systemui.plugins.ActivityStarter
import org.omnirom.omnijaws.client.OmniJawsClient

/**
 * Compact OmniJaws weather indicator for the modular Quick Settings header toolbar.
 * Hidden automatically when OmniJaws is disabled or has no valid weather data.
 */
@Composable
internal fun ModularQsWeather(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var weatherInfo by remember { mutableStateOf<OmniJawsClient.WeatherInfo?>(null) }
    var weatherIcon by remember { mutableStateOf<Drawable?>(null) }

    DisposableEffect(context) {
        val client = OmniJawsClient.get()

        fun readWeather() {
            try {
                val info = client.weatherInfo.takeIf { client.isOmniJawsEnabled(context) }
                weatherInfo = info
                weatherIcon =
                    if (info != null) {
                        client.getWeatherConditionImage(context, info.conditionCode)
                    } else {
                        null
                    }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to read OmniJaws weather", e)
                weatherInfo = null
                weatherIcon = null
            }
        }

        fun requestWeather() {
            try {
                if (client.isOmniJawsEnabled(context)) {
                    client.queryWeather(context)
                } else {
                    weatherInfo = null
                    weatherIcon = null
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to query OmniJaws weather", e)
                weatherInfo = null
                weatherIcon = null
            }
        }

        val observer =
            object : OmniJawsClient.OmniJawsObserver {
                override fun weatherUpdated() {
                    requestWeather()
                    readWeather()
                }

                override fun weatherError(errorReason: Int) {
                    if (errorReason == OmniJawsClient.EXTRA_ERROR_DISABLED) {
                        weatherInfo = null
                        weatherIcon = null
                    }
                }

                override fun updateSettings() {
                    requestWeather()
                    readWeather()
                }
            }

        val contentObserver =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean, uri: Uri?) {
                    requestWeather()
                    readWeather()
                }
            }

        try {
            context.contentResolver.registerContentObserver(
                OmniJawsClient.WEATHER_URI,
                true,
                contentObserver,
            )
            context.contentResolver.registerContentObserver(
                OmniJawsClient.SETTINGS_URI,
                true,
                contentObserver,
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register OmniJaws ContentObserver", e)
        }

        client.addObserver(context, observer)
        requestWeather()
        readWeather()

        onDispose {
            try {
                context.contentResolver.unregisterContentObserver(contentObserver)
            } catch (_: Exception) {}
            client.removeObserver(context, observer)
        }
    }

    val info = weatherInfo ?: return
    if (info.temp.isNullOrEmpty() || info.temp == "-") return

    val tempUnits = info.tempUnits ?: "°C"
    val condition =
        info.condition
            ?.takeIf { it.isNotEmpty() }
            ?.split(" ")
            ?.joinToString(" ") { word -> word.replaceFirstChar { it.uppercaseChar() } }
    val weatherText =
        if (condition != null) "${info.temp}$tempUnits · $condition" else "${info.temp}$tempUnits"
    val iconBitmap =
        remember(weatherIcon) {
            runCatching { weatherIcon?.toBitmap(width = 48, height = 48)?.asImageBitmap() }
                .getOrNull()
        }
    val tintColor = ModularQsColors.onPanel().copy(alpha = 0.85f)

    Row(
        modifier =
            modifier
                .clip(CircleShape)
                .clickable {
                    val intent =
                        Intent(Intent.ACTION_MAIN).apply {
                            setClassName(
                                OmniJawsClient.SERVICE_PACKAGE,
                                "${OmniJawsClient.SERVICE_PACKAGE}.WeatherActivity",
                            )
                        }
                    runCatching {
                        Dependency.get(ActivityStarter::class.java)
                            .postStartActivityDismissingKeyguard(intent, 0)
                    }
                },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        iconBitmap?.let { bitmap ->
            Image(
                bitmap = bitmap,
                contentDescription = condition,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = weatherText,
            color = tintColor,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private const val TAG = "ModularQsWeather"
