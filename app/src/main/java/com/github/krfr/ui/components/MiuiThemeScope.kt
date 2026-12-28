package com.github.krfr.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.github.krfr.ui.theme.isDarkSurface
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

/** 把子树包进 MiuiX 官方主题，供 MIUI 版式下的组件使用 */
@Composable
fun MiuiThemeScope(content: @Composable () -> Unit) {
    val dark = isDarkSurface()
    val controller = remember(dark) {
        ThemeController(if (dark) ColorSchemeMode.Dark else ColorSchemeMode.Light)
    }
    MiuixTheme(controller = controller) {
        content()
    }
}
