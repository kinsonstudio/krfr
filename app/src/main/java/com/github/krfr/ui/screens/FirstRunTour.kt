package com.github.krfr.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.github.krfr.BuildConfig
import com.github.krfr.R
import com.github.krfr.ui.components.SignalPanel
import kotlinx.coroutines.delay

/** A self-contained demonstration. It has no access to configuration or telephony services. */
@Composable
internal fun FirstRunTour(onDone: () -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    var manual by rememberSaveable { mutableStateOf(false) }
    BackHandler { if (page == 0) onDone() else { manual = true; page-- } }
    LaunchedEffect(page, manual) {
        if (!manual && page < 2) {
            delay(4900)
            page++
        }
    }
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surface.copy(alpha = 1f), modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("krfr", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                TextButton(onClick = onDone) { Text(stringResource(R.string.tour_skip)) }
            }
            Spacer(Modifier.height(34.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) { i ->
                    val fill by animateColorAsState(if (i <= page) colors.primary else colors.primary.copy(.14f),
                        tween(200), label = "step")
                    Box(Modifier.weight(1f).height(4.dp).background(fill, CircleShape))
                }
            }
            Spacer(Modifier.height(30.dp))
            AnimatedContent(page, transitionSpec = {
                (fadeIn(tween(210)) + slideInHorizontally(tween(260)) { it / 10 })
                    .togetherWith(fadeOut(tween(120))).using(null)
            }, label = "tour") { index ->
                Column(Modifier.fillMaxWidth()) {
                    TourMotion(index)
                    Spacer(Modifier.height(28.dp))
                    Text(stringResource(when (index) {
                        0 -> R.string.tour_one
                        1 -> R.string.tour_two
                        else -> R.string.tour_three
                    }), style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(when (index) {
                        0 -> R.string.tour_detail_one
                        1 -> R.string.tour_detail_two
                        else -> if (BuildConfig.OSS) R.string.tour_oss else R.string.tour_detail_three
                    }), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(32.dp))
            Button(onClick = { manual = true; if (page < 2) page++ else onDone() },
                modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
                Text(stringResource(if (page == 2) R.string.tour_start else R.string.tour_next))
            }
        }
    }
}

@Composable
private fun TourMotion(index: Int) {
    val progress = remember(index) { Animatable(0f) }
    LaunchedEffect(index) { progress.animateTo(1f, tween(1350, 280, easing = FastOutSlowInEasing)) }
    val chosen by remember(index) { derivedStateOf { progress.value > .58f } }
    SignalPanel {
        val ink = LocalContentColor.current
        Text(stringResource(R.string.tour_demo) + "    /    0${index + 1}", style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(18.dp))
        Box(Modifier.fillMaxWidth().heightIn(min = 154.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(2) { row ->
                    val selected = if (index == 0) chosen == (row == 1) else chosen && row == 1
                    val bg by animateColorAsState(ink.copy(if (selected) .23f else .09f), label = "sample")
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(bg)
                        .heightIn(min = 62.dp).padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(when (index) {
                            0 -> Icons.Outlined.SimCard
                            1 -> if (row == 0) Icons.Outlined.Public else Icons.Outlined.CellTower
                            else -> if (row == 0) Icons.Outlined.Check else Icons.Outlined.Tune
                        }, null)
                        val title = when (index) {
                            0 -> "SIM ${row + 1}"
                            1 -> if (row == 0) "JP" else "au by KDDI"
                            else -> stringResource(if (row == 0) { if (BuildConfig.OSS) R.string.save_config else R.string.cover_auto } else R.string.coverage_index)
                        }
                        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        if (index == 2 && row == 1) Text(if (chosen) "100 / 100" else "65 / 100")
                        else if (selected) Icon(Icons.Outlined.CheckCircle, null)
                    }
                }
            }
            Icon(Icons.Outlined.TouchApp, null, tint = ink, modifier = Modifier.align(Alignment.TopEnd)
                .padding(end = 38.dp).size(34.dp).graphicsLayer {
                    val t = progress.value
                    translationY = (if (index == 2) 18f else 18f + 74f * (t * 1.7f).coerceAtMost(1f)).dp.toPx()
                    val scale = 1f - .24f * (1f - kotlin.math.abs(t - .60f) * 6f).coerceAtLeast(0f)
                    scaleX = scale
                    scaleY = scale
                    alpha = ((1f - t) * 4f).coerceAtMost(1f)
                })
        }
    }
}
