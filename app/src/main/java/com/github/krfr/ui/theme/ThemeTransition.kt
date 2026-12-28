package com.github.krfr.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color

/** A brief tint from the previous surface. Only the draw phase observes the animation. */
@Composable
fun ThemeTransition(themeKey: Any, dark: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val tint = if (dark) Color(0xFF101B29) else Color(0xFFEAF2FF)
    val previous = remember { mutableStateOf(tint) }
    val wash = remember { Animatable(0f) }
    var lastKey by remember { mutableStateOf(themeKey) }
    LaunchedEffect(themeKey) {
        if (lastKey == themeKey) return@LaunchedEffect
        lastKey = themeKey
        wash.snapTo(if (tint == previous.value) 0.14f else 0.28f)
        wash.animateTo(0f, tween(220))
        previous.value = tint
    }
    Box(modifier.fillMaxSize().drawWithContent {
        drawContent()
        if (wash.value > 0f) drawRect(previous.value, alpha = wash.value)
    }) { content() }
}
