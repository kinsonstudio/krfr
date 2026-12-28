package com.github.krfr.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SimCard
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.github.krfr.R
import com.github.krfr.ui.glass.GlassBackdropImage
import com.github.krfr.ui.glass.LocalGlassBackdrop
import com.github.krfr.ui.glass.glassBaseColor
import com.github.krfr.ui.screens.ConfigScreen
import com.github.krfr.ui.screens.PersonalizeScreen
import com.github.krfr.ui.screens.QuickPresetScreen
import com.github.krfr.ui.screens.SettingsScreen
import com.github.krfr.ui.screens.SimStatusScreen
import com.github.krfr.ui.theme.KrfrAdaptive
import com.github.krfr.ui.theme.LiquidGlassBackground
import com.github.krfr.ui.theme.LocalUiStyle
import com.github.krfr.ui.theme.ThemeMode
import com.github.krfr.ui.theme.ThemeStyle
import com.github.krfr.ui.theme.UiStyle
import com.github.krfr.ui.theme.isDarkSurface
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/** 底部导航五个主页面 */
enum class MainTab(
    @androidx.annotation.StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    CONFIG(R.string.tab_config, Icons.Filled.Tune, Icons.Outlined.Tune),
    STATUS(R.string.tab_status, Icons.Filled.SimCard, Icons.Outlined.SimCard),
    QUICK(R.string.tab_quick, Icons.Filled.Bolt, Icons.Outlined.Bolt),
    PERSONALIZE(R.string.tab_personalize, Icons.Filled.Palette, Icons.Outlined.Palette),
    SETTINGS(R.string.tab_settings, Icons.Filled.Settings, Icons.Outlined.Settings)
}

@Composable
fun MainScaffold(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    themeStyle: ThemeStyle,
    onThemeStyleChange: (ThemeStyle) -> Unit,
    uiStyle: UiStyle,
    onUiStyleChange: (UiStyle) -> Unit,
    backgroundPath: String?,
    onBackgroundPathChange: (String?) -> Unit,
    appLang: String?,
    onLangChange: (String) -> Unit,
    onShowAbout: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableStateOf(MainTab.CONFIG) }
    val darkBg = isDarkSurface()

    val state = rememberSaveableStateHolder()
    val glass = uiStyle == UiStyle.LIQUID_GLASS
    val base = glassBaseColor(darkBg)
    val background = rememberLayerBackdrop { drawRect(base); drawContent() }
    val page = rememberLayerBackdrop { drawRect(base); drawContent() }
    val choose: (MainTab) -> Unit = { selectedTab = it }

    // Keep one content tree during style changes. Only glass records sampling layers.
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().then(if (glass) Modifier.layerBackdrop(page) else Modifier)) {
            Box(Modifier.fillMaxSize().then(if (glass) Modifier.layerBackdrop(background)
                else Modifier.background(MaterialTheme.colorScheme.background))) {
                if (glass) LiquidGlassBackground(style = themeStyle, dark = darkBg)
                GlassBackdropImage(path = backgroundPath, dark = darkBg, withScrim = !glass)
            }
            CompositionLocalProvider(LocalGlassBackdrop provides if (glass) background else null) {
                Scaffold(
                    containerColor = Color.Transparent,
                    bottomBar = {
                        when (uiStyle) {
                            UiStyle.MIUI -> MiuiBottomBar(selectedTab, choose)
                            UiStyle.NATIVE -> NativeBottomBar(selectedTab, choose)
                            UiStyle.LIQUID_GLASS -> Unit
                        }
                    }
                ) { insets ->
                    AnimatedContent(
                        targetState = selectedTab,
                        modifier = Modifier.fillMaxSize().padding(insets).imePadding(),
                        transitionSpec = {
                            val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
                            val enter = fadeIn(tween(155, delayMillis = 30)) +
                                slideInHorizontally(tween(190)) { direction * it / 24 }
                            val exit = fadeOut(tween(80))
                            enter.togetherWith(exit).using(null)
                        },
                        label = "tab"
                    ) { tab ->
                        state.SaveableStateProvider(tab.name) {
                            TabScreen(tab, themeMode, onThemeModeChange, themeStyle,
                                onThemeStyleChange, uiStyle, onUiStyleChange, backgroundPath,
                                onBackgroundPathChange, appLang, onLangChange, onShowAbout)
                        }
                    }
                }
            }
        }
        if (glass) key(darkBg, uiStyle) {
            LiquidBottomBar(selectedTab, choose, page, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun NativeBottomBar(selected: MainTab, onSelect: (MainTab) -> Unit) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        modifier = Modifier.padding(bottom = 0.dp)
    ) {
        MainTab.entries.forEach { tab ->
            val isSelected = selected == tab
            val iconScale by animateFloatAsState(
                targetValue = if (isSelected) 1.08f else 0.88f,
                animationSpec = tween(220),
                label = "tab-icon-scale"
            )
            NavigationBarItem(
                selected = isSelected,
                onClick = { onSelect(tab) },
                icon = {
                    Box(modifier = Modifier.graphicsLayer { scaleX = iconScale; scaleY = iconScale }) {
                        Icon(
                            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = stringResource(tab.labelRes)
                        )
                    }
                },
                label = {
                    Text(
                        stringResource(tab.labelRes),
                        maxLines = 1,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = KrfrAdaptive.link(),
                    selectedTextColor = KrfrAdaptive.link(),
                    indicatorColor = KrfrAdaptive.linkSoft(),
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

@Composable
private fun TabScreen(
    tab: MainTab,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    themeStyle: ThemeStyle,
    onThemeStyleChange: (ThemeStyle) -> Unit,
    uiStyle: UiStyle,
    onUiStyleChange: (UiStyle) -> Unit,
    backgroundPath: String?,
    onBackgroundPathChange: (String?) -> Unit,
    appLang: String?,
    onLangChange: (String) -> Unit,
    onShowAbout: () -> Unit
) {
    when (tab) {
        MainTab.CONFIG -> ConfigScreen()
        MainTab.STATUS -> SimStatusScreen()
        MainTab.QUICK -> QuickPresetScreen()
        MainTab.PERSONALIZE -> PersonalizeScreen(
            themeMode = themeMode,
            onThemeModeChange = onThemeModeChange,
            themeStyle = themeStyle,
            onThemeStyleChange = onThemeStyleChange,
            uiStyle = uiStyle,
            onUiStyleChange = onUiStyleChange,
            backgroundPath = backgroundPath,
            onBackgroundPathChange = onBackgroundPathChange,
            appLang = appLang,
            onLangChange = onLangChange
        )
        MainTab.SETTINGS -> SettingsScreen(onShowAbout = onShowAbout)
    }
}
