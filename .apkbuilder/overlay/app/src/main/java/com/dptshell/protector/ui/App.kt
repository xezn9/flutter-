package com.dptshell.protector.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.dptshell.protector.Settings

private enum class Screen { Home, Settings }

@Composable
fun App() {
    val context = LocalContext.current
    val settings = remember { Settings(context) }
    var screen by remember { mutableStateOf(if (settings.isConfigured) Screen.Home else Screen.Settings) }

    // زر الرجوع بالنظام من الإعدادات يرجع للواجهة الرئيسية بدل الخروج من التطبيق
    BackHandler(enabled = screen == Screen.Settings) { screen = Screen.Home }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { GlassRoot {
        when (screen) {
            Screen.Home -> HomeScreen(settings = settings, onOpenSettings = { screen = Screen.Settings })
            Screen.Settings -> SettingsScreen(settings = settings, onBack = { screen = Screen.Home })
        }
    } }
}
