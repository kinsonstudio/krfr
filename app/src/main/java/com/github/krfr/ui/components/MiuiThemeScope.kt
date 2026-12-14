package com.github.krfr.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.krfr.ui.theme.isDarkSurface
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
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

/** MIUI 官方 [Card]：小米自己的圆角、底色、内边距与按压反馈 */
@Composable
fun MiuiCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    MiuiThemeScope {
        Card(
            modifier = modifier.fillMaxWidth(),
            cornerRadius = 16.dp,
            content = content
        )
    }
}

/** MIUI 官方 [SmallTitle]：分组小标题 */
@Composable
fun MiuiGroupTitle(text: String, modifier: Modifier = Modifier) {
    MiuiThemeScope {
        SmallTitle(
            text = text,
            modifier = modifier
        )
    }
}

/** 用于包住整页内容，确保内部所有 MiuiX 组件共享同一套官方主题 */
@Composable
fun MiuiScreenScope(content: @Composable () -> Unit) {
    MiuiThemeScope {
        Column(Modifier.fillMaxWidth().padding(0.dp)) {
            content()
        }
    }
}
