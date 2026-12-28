package com.github.krfr.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.github.krfr.ui.theme.LocalUiStyle
import com.github.krfr.ui.theme.UiStyle
import top.yukonga.miuix.kmp.basic.SmallTitle

@Composable
fun MiuiSectionLabel(text: String, modifier: Modifier = Modifier) {
    SmallTitle(text = text, modifier = modifier)
}

@Composable
fun useMiuiLayout(): Boolean = LocalUiStyle.current != UiStyle.NATIVE
