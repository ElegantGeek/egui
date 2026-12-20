// Copyright 2025, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.app

import App
import android.annotation.SuppressLint
import android.content.pm.ApplicationInfo
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowInsetsControllerCompat
import com.elegantgeek.egui.app.debug.EgDebugTrace
import com.elegantgeek.egui.app.log.initEgLog
import com.elegantgeek.egui.app.log.shutdownEgLog
import misc.VersionInfo
import org.lsposed.hiddenapibypass.HiddenApiBypass

class MainActivity : ComponentActivity() {
    private var colorModeState = 0
    private var languageState = 0
    private var predictiveBackEnabled = true
    private var lastEdgeToEdgeKey = Int.MIN_VALUE
    private var lastLocaleTag = ""
    override fun onCreate(savedInstanceState: Bundle?) {
        colorModeState = savedInstanceState?.getInt(KEY_COLOR_MODE, 0) ?: 0
        languageState = getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getInt(KEY_LANGUAGE, 0)
        lastLocaleTag = resources.configuration.locales[0].toLanguageTag()
        predictiveBackEnabled = savedInstanceState?.getBoolean(KEY_PREDICTIVE_BACK, true) ?: true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HiddenApiBypass.addHiddenApiExemptions(
                "Landroid/content/pm/ApplicationInfo;->setEnableOnBackInvokedCallback",
            )
            setEnableOnBackInvokedCallback(applicationInfo, predictiveBackEnabled)
        }
        super.onCreate(savedInstanceState)
        initEgLog(applicationContext, VersionInfo.VERSION_NAME)
        EgDebugTrace.event(
            "app.start",
            "start",
            "EGUI started",
            mapOf(
                "version" to VersionInfo.VERSION_NAME,
                "versionCode" to VersionInfo.VERSION_CODE,
                "sdk" to Build.VERSION.SDK_INT,
            ),
        )
        updateEdgeToEdge(colorModeState)

        setContent {
            var colorMode by remember { mutableIntStateOf(colorModeState) }
            val onColorModeChange = remember { { next: Int -> colorMode = next } }
            val onPredictiveBackChange: ((Boolean) -> Unit)? = remember {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    { enabled ->
                        predictiveBackEnabled = enabled
                        setEnableOnBackInvokedCallback(applicationInfo, enabled)
                        recreateWithoutTransition()
                    }
                } else {
                    null
                }
            }
            LaunchedEffect(colorMode) {
                if (colorModeState != colorMode) {
                    colorModeState = colorMode
                    updateEdgeToEdge(colorMode)
                }
            }

            val onLanguageChange = remember {
                { next: Int ->
                    languageState = next
                    getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit().putInt(KEY_LANGUAGE, next).apply()
                }
            }

            App(
                onColorModeChange = onColorModeChange,
                initialColorMode = colorModeState,
                initialPredictiveBack = predictiveBackEnabled,
                onPredictiveBackChange = onPredictiveBackChange,
                initialLanguage = languageState,
                onLanguageChange = onLanguageChange,
            )
        }
    }

    override fun onResume() {
        super.onResume()
        EgDebugTrace.event("app.resume", "start", "resumed")
        updateEdgeToEdge(colorModeState)
    }

    override fun onPause() {
        EgDebugTrace.event("app.pause", "end", "paused")
        super.onPause()
    }

    override fun onStop() {
        EgDebugTrace.event("app.stop", "end", "stopped")
        EgDebugTrace.flush()
        super.onStop()
    }

    override fun onDestroy() {
        EgDebugTrace.event("app.destroy", "end", "destroyed")
        shutdownEgLog()
        EgDebugTrace.flush()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) updateEdgeToEdge(colorModeState)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateEdgeToEdge(colorModeState)
        val localeTag = newConfig.locales[0].toLanguageTag()
        if (localeTag != lastLocaleTag) {
            lastLocaleTag = localeTag
            // Manifest handles locale changes without recreation; rebuild so Follow System re-resolves.
            if (languageState == 0) recreate()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_COLOR_MODE, colorModeState)
        outState.putBoolean(KEY_PREDICTIVE_BACK, predictiveBackEnabled)
    }

    private fun updateEdgeToEdge(colorMode: Int) {
        val systemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val isDark = when (colorMode) {
            2, 5 -> true
            1, 4 -> false
            else -> systemDark
        }
        val key = (colorMode shl 1) or if (systemDark) 1 else 0
        if (lastEdgeToEdgeKey != key) {
            lastEdgeToEdgeKey = key
            enableEdgeToEdge(
                statusBarStyle = systemBarStyle(colorMode),
                navigationBarStyle = systemBarStyle(colorMode),
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false // Xiaomi moment, this code must be here
            }
        }
        enforceSystemBarsAppearance(isDark)
        window.decorView.post {
            enforceSystemBarsAppearance(isDark)
        }
    }

    private fun systemBarStyle(colorMode: Int): SystemBarStyle = when (colorMode) {
        1, 4 -> SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)

        2, 5 -> SystemBarStyle.dark(Color.TRANSPARENT)

        else -> SystemBarStyle.auto(
            lightScrim = Color.TRANSPARENT,
            darkScrim = Color.TRANSPARENT,
            detectDarkMode = { resources ->
                (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            },
        )
    }

    private fun enforceSystemBarsAppearance(isDark: Boolean) {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = !isDark
            isAppearanceLightNavigationBars = !isDark
        }
    }

    @Suppress("DEPRECATION")
    private fun recreateWithoutTransition() {
        overridePendingTransition(0, 0)
        recreate()
        overridePendingTransition(0, 0)
    }

    private companion object {
        const val KEY_COLOR_MODE = "color_mode"
        const val PREFS_NAME = "egui_prefs"
        const val KEY_LANGUAGE = "egui_language"
        const val KEY_PREDICTIVE_BACK = "predictive_back"

        @SuppressLint("PrivateApi")
        fun setEnableOnBackInvokedCallback(appInfo: ApplicationInfo, enable: Boolean) {
            try {
                val method = ApplicationInfo::class.java.getDeclaredMethod(
                    "setEnableOnBackInvokedCallback",
                    Boolean::class.javaPrimitiveType,
                )
                method.isAccessible = true
                method.invoke(appInfo, enable)
            } catch (_: ReflectiveOperationException) {
                // Keep the platform default if the hidden method is unavailable or fails.
            } catch (_: SecurityException) {
                // The platform restricts access to this hidden API.
            }
        }
    }
}
