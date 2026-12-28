package com.github.krfr.ui.components
import androidx.compose.ui.res.stringResource
import androidx.compose.material.icons.outlined.*
import androidx.compose.foundation.shape.RoundedCornerShape
import com.github.krfr.ui.theme.LocalUiStyle
import com.github.krfr.ui.theme.UiStyle
import com.github.krfr.ui.theme.clickablePressScale

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.krfr.ui.theme.KrfrAdaptive
import com.github.krfr.R
import com.github.krfr.ui.theme.KrfrCardShape
import com.github.krfr.ui.theme.isDarkSurface
import com.github.krfr.ui.glass.realGlass
import com.github.krfr.ui.theme.KrfrPill
import com.github.krfr.ui.theme.KrfrChipShape
import kotlinx.coroutines.launch
import com.github.krfr.ui.theme.clickableNoIndication

@Composable
fun PageHeader(
    title: String,
    subtitle: String,
    logoText: String,
    onRefresh: (() -> Unit)? = null,
    onTools: (() -> Unit)? = null
) {
    val miui = LocalUiStyle.current == UiStyle.MIUI
    val ink = MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.primary
    val angle = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val shape = if (miui) RoundedCornerShape(16.dp) else CircleShape
    Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onTools != null) {
            Box(Modifier.size(48.dp).clip(shape).background(ink).clickablePressScale(onTools),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.HomeRepairService, stringResource(R.string.toolbox_title),
                    tint = if (isDarkSurface()) Color(0xFF101B2F) else Color.White, modifier = Modifier.size(25.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                if (logoText != "K" && !miui) {
                    val icon = when (logoText) {
                        "ST" -> Icons.Outlined.SimCard
                        "QP" -> Icons.Outlined.Bolt
                        "PE" -> Icons.Outlined.Palette
                        else -> Icons.Outlined.Settings
                    }
                    Icon(icon, null, tint = accent, modifier = Modifier.size(24.dp))
                }
                Text(title, style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = if (miui) 32.sp else 28.sp, lineHeight = 35.sp,
                    fontWeight = if (miui) FontWeight.Medium else FontWeight.Bold,
                    letterSpacing = if (logoText == "K") (-1).sp else (-.45).sp
                ), color = ink)
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (onRefresh != null) {
            Box(Modifier.size(48.dp).clip(shape).background(MaterialTheme.colorScheme.surface)
                .clickablePressScale {
                    if (!angle.isRunning) {
                        scope.launch { angle.animateTo(angle.value + 360f, tween(400)) }
                        onRefresh()
                    }
                }, contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Refresh, stringResource(R.string.refresh_cd), tint = ink,
                    modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = angle.value })
            }
        }
    }
}

/** 章节标签 */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    if (com.github.krfr.ui.theme.LocalUiStyle.current == com.github.krfr.ui.theme.UiStyle.MIUI) {
        MiuiSectionLabel(text = text, modifier = modifier)
        return
    }
    Row(modifier.padding(start = 3.dp, top = 19.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.width(3.dp).height(13.dp).clip(CircleShape).background(KrfrAdaptive.link()))
        Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** 详情行：左标签右数值 */
@Composable
fun LabelValueRow(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = valueColor,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** 状态徽章：tone = ok / info / warn / plain */
@Composable
fun StatusPill(text: String, tone: String = "plain") {
    val (bg, fg) = when (tone) {
        "ok" -> KrfrAdaptive.okBg() to KrfrAdaptive.link()
        "info" -> KrfrAdaptive.linkSoft() to KrfrAdaptive.link()
        "warn" -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
        else -> KrfrAdaptive.wash() to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(
        text,
        modifier = Modifier
            .clip(KrfrPill)
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = fg
    )
}

/** 网格分组：两列详情 */
@Composable
fun DetailGrid(items: List<Pair<String, Pair<String, Color>>>) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.chunked(2).forEachIndexed { i, rowItems ->
            if (i > 0) androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { (label, valueColorPair) ->
                    Box(modifier = Modifier.weight(1f).padding(horizontal = 4.dp, vertical = 9.dp)) {
                        LabelValueRow(label, valueColorPair.first, valueColorPair.second)
                    }
                }
                if (rowItems.size == 1) {
                    Box(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

// 底部操作结果横幅：玻璃胶囊 + 图标，2.8s 自动消失，点击立即关闭
@Composable
fun SoftStatusBanner(
    message: String?,
    isError: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    pending: Boolean = false
) {
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        modifier = modifier,
        enter = fadeIn(tween(200)) +
            slideInVertically(spring(dampingRatio = 0.7f, stiffness = 380f)) { it / 2 } +
            scaleIn(initialScale = 0.94f, animationSpec = spring(dampingRatio = 0.7f, stiffness = 380f)),
        exit = fadeOut(tween(140)) +
            slideOutVertically(tween(160)) { it / 3 } +
            scaleOut(targetScale = 0.96f, animationSpec = tween(160))
    ) {
        if (message.isNullOrBlank()) return@AnimatedVisibility
        val accent = if (isError) MaterialTheme.colorScheme.error else if (pending) MaterialTheme.colorScheme.primary else KrfrOkGreen
        val shape = KrfrPill
        Box(
            modifier = Modifier
                .realGlass(
                    shape = shape,
                    tint = MaterialTheme.colorScheme.surface,
                    strong = true,
                    blurRadius = 14.dp,
                    lensRadius = 10.dp,
                    elevated = true
                )
                .clickableNoIndication(onClick = onDismiss)
                .padding(start = 9.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isError) Icons.Rounded.ErrorOutline else if (pending) Icons.Rounded.Info else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = message,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private val KrfrOkGreen = Color(0xFF1E9E5A)
