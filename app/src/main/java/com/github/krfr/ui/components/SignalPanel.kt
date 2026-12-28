package com.github.krfr.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.github.krfr.ui.glass.realGlass
import com.github.krfr.ui.theme.*

/** A single cached wave engraving per summary, independent of the screen refresh rate. */
@Composable
internal fun SignalPanel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val style = LocalUiStyle.current
    val shape = RoundedCornerShape(if (style == UiStyle.MIUI) 21.dp else 27.dp)
    val tone = MaterialTheme.colorScheme.primary
    val top = if (style == UiStyle.NATIVE) MaterialTheme.colorScheme.primaryContainer else Color(0xFF243862)
    val ink = if (style == UiStyle.NATIVE) MaterialTheme.colorScheme.onPrimaryContainer else Color.White
    val base = if (style == UiStyle.LIQUID_GLASS)
        Modifier.realGlass(shape, Color(0xFF101C39).copy(alpha = .77f), blurRadius = 6.dp, lensRadius = 5.dp)
    else Modifier.clip(shape).background(top)
    val gradient = remember(tone, style) {
        Brush.linearGradient(listOf(Color(0xFF0D1A39).copy(alpha = .88f),
            Color(0xFF1B3459).copy(alpha = .84f), lerp(Color(0xFF233A6E), tone, .5f).copy(alpha = .83f)))
    }
    val background = if (style == UiStyle.NATIVE) base else base.background(gradient)
    Box(modifier.fillMaxWidth().then(background).drawWithCache {
        val x = size.width
        val y = size.height
        val glow = Brush.radialGradient(listOf(ink.copy(.14f), Color.Transparent),
            center = Offset(x * .95f, y * .13f), radius = x * .46f)
        val paths = List(17) { i ->
            val t = i / 16f
            Path().apply {
                moveTo(.36f*x, y*(1.28f+t*.13f))
                cubicTo(.69f*x, y*(1.1f-.9f*t), x*(.8f+.07f*t), y*(1.15f+.12f*t), x*1.05f, y*(.03f+.58f*t))
            }
        }
        val pen = Stroke(.8.dp.toPx())
        onDrawBehind {
            drawRect(glow)
            paths.forEachIndexed { i, path -> drawPath(path, ink.copy(.065f + i*.006f), style = pen) }
        }
    }) {
        CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides ink) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 21.dp, vertical = 18.dp), content = content)
        }
    }
}

@Composable
internal fun SignalStrength(level: Int, tint: Color) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(level) { progress.animateTo(level.coerceIn(0, 4).toFloat(), tween(320)) }
    androidx.compose.foundation.Canvas(Modifier.size(width = 46.dp, height = 30.dp)) {
        val step = size.width / 4f
        repeat(4) { i ->
            val h = size.height * (.28f + i * .24f)
            val filled = (progress.value - i).coerceIn(0f, 1f)
            drawRoundRect(tint.copy(alpha = .18f + filled * .82f), Offset(i * step, size.height-h),
                Size(step * .69f, h), androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
        }
    }
}
