package com.github.krfr.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.github.krfr.ui.theme.isDarkSurface
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

/**
 * MIUI 版式底部导航栏 —— 直接使用小米官方开源组件 MiuiX（Apache-2.0）的 NavigationBar，
 * 选中态、着色、动画全部由官方组件负责，不是自绘。
 */
@Composable
fun MiuiBottomBar(
    selected: MainTab,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = isDarkSurface()
    val controller = remember(dark) {
        ThemeController(if (dark) ColorSchemeMode.Dark else ColorSchemeMode.Light)
    }
    MiuixTheme(controller = controller) {
        NavigationBar(modifier = modifier) {
            MainTab.entries.forEach { tab ->
                NavigationBarItem(
                    selected = tab == selected,
                    onClick = { onSelect(tab) },
                    icon = if (tab == selected) tab.selectedIcon else tab.unselectedIcon,
                    label = stringResource(tab.labelRes)
                )
            }
        }
    }
}
