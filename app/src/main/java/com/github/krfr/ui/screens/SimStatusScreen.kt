package com.github.krfr.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.github.krfr.ui.components.DetailGrid
import com.github.krfr.ui.components.PageHeader
import com.github.krfr.ui.components.StatusPill
import com.github.krfr.manager.CarrierConfigManager
import com.github.krfr.manager.SimStatusReader
import com.github.krfr.manager.toSimCardsUserMessage
import com.github.krfr.model.SimStatusInfo
import com.github.krfr.ui.theme.KrfrAdaptive
import com.github.krfr.R
import com.github.krfr.ui.theme.KrfrCardShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.github.krfr.ui.theme.uiBottomInset
import com.github.krfr.ui.glass.GlassSurface

@Composable
fun SimStatusScreen(
    readStatus: (android.content.Context, Boolean) -> List<SimStatusInfo> = { context, force ->
        SimStatusReader.readAll(context, CarrierConfigManager.getSimCards(context, forceRefresh = force))
    }
) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    var statuses by remember { mutableStateOf<List<SimStatusInfo>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var refreshTrigger by remember { mutableStateOf(0) }
    LaunchedEffect(refreshTrigger) {
        isLoading = true
        errorMessage = null
        runCatching {
            withContext(Dispatchers.IO) { readStatus(appContext, refreshTrigger > 0) }
        }.onSuccess {
            statuses = it
            if (it.isEmpty()) errorMessage = context.getString(R.string.no_sim_shizuku)
        }.onFailure {
            if (it is kotlinx.coroutines.CancellationException) throw it
            errorMessage = it.toSimCardsUserMessage(context)
        }
        isLoading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = uiBottomInset(120.dp))
    ) {
        PageHeader(
            title = stringResource(R.string.status_title),
            subtitle = if (isLoading) stringResource(R.string.status_reading) else stringResource(R.string.status_subtitle),
            logoText = "ST",
            onRefresh = { refreshTrigger += 1 }
        )

        when {
            errorMessage != null && statuses.isEmpty() -> {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = KrfrCardShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Text(
                        errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            statuses.isEmpty() && !isLoading -> {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = KrfrCardShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Text(
                        stringResource(R.string.no_sim),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            else -> {
                statuses.sortedBy { it.slot }.forEach { status ->
                    SimStatusCard(status)
                    Spacer(modifier = Modifier.height(12.dp))
                }
                Text(
                    stringResource(R.string.iccid_masked_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun SimStatusCard(status: SimStatusInfo) {
    val context = LocalContext.current
    val signalColor = when {
        status.signalLevel >= 3 -> KrfrAdaptive.link()
        status.signalLevel == 2 -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.error
    }
    val signalValue = if (status.signalDbm != 0) {
        "${com.github.krfr.manager.signalText(context, status.signalLevel)} · ${status.signalDbm} dBm"
    } else {
        com.github.krfr.manager.signalText(context, status.signalLevel)
    }
    val roamingText = if (status.dataRoaming) stringResource(R.string.roaming_on) else stringResource(R.string.roaming_off)
    val roamingColor = if (status.dataRoaming) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = KrfrCardShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("SIM ${status.slot}    /    ${status.networkType}", color = KrfrAdaptive.link(),
                        style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(5.dp))
                    Text(status.carrierName, style = MaterialTheme.typography.headlineMedium, maxLines = 2)
                }
                com.github.krfr.ui.components.SignalStrength(status.signalLevel, signalColor)
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatusPill(stringResource(if (status.hasOverride) R.string.overridden else R.string.status_default),
                    if (status.hasOverride) "info" else "plain")
                Text("subId  ${status.subId}", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = 15.dp),
                color = MaterialTheme.colorScheme.outlineVariant)
            DetailGrid(
                items = listOfNotNull(
                    stringResource(R.string.field_carrier) to (status.carrierName to MaterialTheme.colorScheme.onSurface),
                    stringResource(R.string.field_country) to (status.countryIso to MaterialTheme.colorScheme.onSurface),
                    stringResource(R.string.operator_reported) to (
                        (status.reportedOperator?.let { "${it.take(3)} / ${it.drop(3)}" } ?: "—")
                            to MaterialTheme.colorScheme.onSurface),
                    if (status.reportedOperator != status.mcc + status.mnc && status.mcc != "—")
                        stringResource(R.string.operator_subscription) to
                            ("${status.mcc} / ${status.mnc}" to MaterialTheme.colorScheme.onSurfaceVariant)
                    else null,
                    stringResource(R.string.field_network) to (status.networkType to KrfrAdaptive.link()),
                    stringResource(R.string.field_signal) to (signalValue to signalColor),
                    stringResource(R.string.field_roaming) to (roamingText to roamingColor),
                    stringResource(R.string.field_sim_state) to (status.simState to MaterialTheme.colorScheme.onSurface),
                    "ICCID" to (status.iccidMasked to KrfrAdaptive.codeAccent())
                )
            )
        }
    }
}
