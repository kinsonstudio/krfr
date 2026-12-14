package com.github.krfr.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.krfr.R
import com.github.krfr.ui.theme.LocalUiStyle
import com.github.krfr.ui.theme.UiStyle
import com.github.krfr.ui.theme.clickablePressScale
import com.github.krfr.ui.theme.isDarkSurface
import kotlinx.coroutines.launch

/**
 * MIUI 版式的页面标题：大标题 + 副标题，左侧渐变方块图标，右侧圆形刷新按钮。
 * 不套卡片，标题直接落在背景上 —— 这是 MIUI 最明显的特征。
 */
@Composable
fun MiuiPageHeader(
    title: String,
    subtitle: String,
    logoText: String,
    onRefresh: (() -> Unit)? = null
) {
    val dark = isDarkSurface()
    val primary = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            if (dark) primary.copy(alpha = 0.34f) else primary.copy(alpha = 0.20f),
                            if (dark) primary.copy(alpha = 0.20f) else primary.copy(alpha = 0.10f)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                logoText,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    letterSpacing = (-0.3).sp
                ),
                color = primary
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    letterSpacing = (-0.6).sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(1.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onRefresh != null) {
            val rotation = remember { Animatable(0f) }
            val scope = rememberCoroutineScope()
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(primary.copy(alpha = if (dark) 0.18f else 0.10f))
                    .clickablePressScale {
                        scope.launch { rotation.animateTo(rotation.value + 360f, tween(450)) }
                        onRefresh()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Refresh,
                    contentDescription = stringResource(R.string.refresh_cd),
                    tint = primary,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer { rotationZ = rotation.value }
                )
            }
        }
    }
}

/** MIUI 版式的分节标题：小号、灰色、加粗，不带装饰 */
@Composable
fun MiuiSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            letterSpacing = 0.2.sp
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
        modifier = modifier.padding(start = 4.dp, top = 14.dp, bottom = 8.dp)
    )
}

/** 当前是否是 MIUI 版式（液态玻璃 + MIUI 都是，只是材质不同） */
@Composable
fun useMiuiLayout(): Boolean = LocalUiStyle.current != UiStyle.NATIVE

/** MIUI 卡片底色：白卡片（深色为抬升深灰），无描边 */
@Composable
fun miuiCardColor(): Color {
    val dark = isDarkSurface()
    return if (dark) Color(0xFF1B1D21) else Color.White
}
