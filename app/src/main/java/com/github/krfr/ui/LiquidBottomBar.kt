package com.github.krfr.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.github.krfr.ui.glass.DampedDragAnimation
import com.github.krfr.ui.theme.clickableNoIndication
import com.github.krfr.ui.theme.isDarkSurface
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.shadow.Shadow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/** The glass samples the page only. One icon/text tree stays above the moving selection. */
@Composable
fun LiquidBottomBar(
    selected: MainTab,
    onSelect: (MainTab) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier
) {
    val dark = isDarkSurface()
    val capsule = RoundedCornerShape(32.dp)
    val containerColor = if (dark) {
        Color(0xFF141B26).copy(alpha = 0.55f)
    } else {
        Color.White.copy(alpha = 0.52f)
    }
    val accent = if (dark) {
        lerp(MaterialTheme.colorScheme.primary, Color.White, 0.42f)
    } else {
        MaterialTheme.colorScheme.primary
    }
    val tabs = MainTab.entries


    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .height(64.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val density = LocalDensity.current
        val tabWidth = with(density) {
            (constraints.maxWidth.toFloat() - 8f.dp.toPx()) / tabs.size
        }

        // 拖动时整条栏的横向弹性位移（官方 panelOffset）
        val offsetAnimation = remember { Animatable(0f) }
        val panelOffset by remember(density, constraints.maxWidth) {
            derivedStateOf {
                val fraction =
                    (offsetAnimation.value / constraints.maxWidth).fastCoerceIn(-1f, 1f)
                with(density) {
                    4f.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                }
            }
        }

        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()
        var currentIndex by remember { mutableIntStateOf(selected.ordinal) }
        val dampedDragAnimation = remember(animationScope, tabWidth, isLtr) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = selected.ordinal.toFloat(),
                valueRange = 0f..(tabs.size - 1).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 1.16f,
                onDragStopped = {
                    val target = targetValue.fastRoundToInt().fastCoerceIn(0, tabs.size - 1)
                    if (currentIndex == target) animateToValue(target.toFloat())
                    currentIndex = target
                    animationScope.launch {
                        offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                    }
                },
                onDrag = { _, dragAmount ->
                    updateValue(
                        (targetValue + dragAmount.x / tabWidth * if (isLtr) 1f else -1f)
                            .fastCoerceIn(0f, (tabs.size - 1).toFloat())
                    )
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                    }
                }
            )
        }
        // 外部（点击 / 状态恢复）改选中项时，把胶囊弹过去
        LaunchedEffect(selected) {
            if (selected.ordinal != currentIndex) {
                currentIndex = selected.ordinal
                dampedDragAnimation.animateToValue(selected.ordinal.toFloat())
            }
        }
        LaunchedEffect(dampedDragAnimation) {
            snapshotFlow { currentIndex }
                .drop(1)
                .collectLatest { index ->
                    dampedDragAnimation.animateToValue(index.toFloat())
                    onSelect(tabs[index])
                }
        }

        // Do not record the glyphs into the lens: recording them twice ghosts during motion.
        val glass = if (backdrop == null || !androidx.compose.ui.platform.LocalView.current.isHardwareAccelerated) {
            Modifier.clip(capsule).background(containerColor)
        } else {
            Modifier.drawBackdrop(
                backdrop = backdrop,
                shape = { capsule },
                effects = {
                    vibrancy()
                    blur(8.dp.toPx())
                    try { lens(20.dp.toPx(), 28.dp.toPx()) } catch (_: IllegalArgumentException) { /* blur only */ }
                },
                highlight = null,
                shadow = { Shadow(radius = 12.dp, alpha = if (dark) 0.25f else 0.12f) },
                innerShadow = null,
                onDrawSurface = { drawRect(containerColor) }
            )
        }
        Box(Modifier.fillMaxWidth().height(64.dp).graphicsLayer { translationX = panelOffset }.then(glass))
        val indicator = Modifier.padding(start = 4.dp)
            .width(with(density) { tabWidth.toDp() }).height(56.dp)
            .graphicsLayer {
                translationX = (if (isLtr) 1f else -1f) * dampedDragAnimation.value * tabWidth + panelOffset
            }
        Box(indicator.graphicsLayer {
            scaleX = dampedDragAnimation.scaleX
            scaleY = dampedDragAnimation.scaleY
        }.background(if (dark) Color.White.copy(.105f) else Color.Black.copy(.055f), capsule))
        Row(Modifier.fillMaxWidth().height(64.dp).graphicsLayer { translationX = panelOffset }.padding(4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            tabs.forEach { tab ->
                val active = selected == tab
                val color = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .72f)
                Column(Modifier.weight(1f).fillMaxHeight()
                    .semantics { this.selected = active }
                    .clickableNoIndication { onSelect(tab) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(if (active) tab.selectedIcon else tab.unselectedIcon, null,
                        tint = color, modifier = Modifier.size(20.dp).graphicsLayer {
                            val scale = if (active) 1f + .12f * dampedDragAnimation.pressProgress else 1f
                            scaleX = scale
                            scaleY = scale
                        })
                    Text(stringResource(tab.labelRes), style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp, letterSpacing = 0.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                    ), color = color, maxLines = 1)
                }
            }
        }
        // Only the already-selected cell owns the drag gesture. Other tabs stay clickable.
        Box(indicator.then(dampedDragAnimation.modifier))
    }
}
