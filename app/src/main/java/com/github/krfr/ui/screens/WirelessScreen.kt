package com.github.krfr.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.github.krfr.R
import com.github.krfr.manager.PairStage
import com.github.krfr.manager.WirelessIdentity
import com.github.krfr.manager.WirelessPolicy
import com.github.krfr.manager.WirelessService
import com.github.krfr.ui.components.SignalPanel
import com.github.krfr.ui.theme.KrfrAdaptive
import com.github.krfr.ui.theme.KrfrPill

@Composable
internal fun WirelessScreen(canSwitch: Boolean, onSwitch: () -> Unit) {
    val context = LocalContext.current
    val state by WirelessService.progress.collectAsState()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        WirelessService.start(context)
    }
    val width = Modifier.fillMaxWidth()
    val prefs = WirelessService.prefs(context)
    val reuse = if (state.searching) state.reconnecting else WirelessService.paired(context)
    val canConnect = reuse || WirelessIdentity.hasFile(context)
    var manual by remember(reuse) { mutableStateOf(false) }
    var again by remember(reuse) { mutableStateOf(false) }
    LaunchedEffect(state.pairPort) { if (state.pairPort != null) manual = true }
    LaunchedEffect(state.stage) {
        if (state.stage in listOf(PairStage.PAIRED, PairStage.CONNECT_ERROR, PairStage.NOT_FOUND)) again = true
    }
    fun startPairing() {
        val post = Manifest.permission.POST_NOTIFICATIONS
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(post) != PackageManager.PERMISSION_GRANTED &&
            !prefs.getBoolean("askedNotifications", false)) {
            prefs.edit().putBoolean("askedNotifications", true).apply()
            permission.launch(post)
        } else WirelessService.start(context)
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SignalPanel {
                Text("krfr   /   ADB", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(22.dp))
                Text(stringResource(R.string.wifi_title), style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(if (reuse && state.stage == PairStage.IDLE) R.string.wifi_remembered else state.stage.text), style = MaterialTheme.typography.bodyMedium)
                if (state.stage.busy || state.stage == PairStage.REUSE) {
                    Spacer(Modifier.height(14.dp))
                    LinearProgressIndicator(width)
                }
            }
            Text(stringResource(if (reuse) R.string.wifi_reuse_steps else R.string.wifi_steps), style = MaterialTheme.typography.bodyLarge)
            if (!state.searching) {
                Button(onClick = {
                    if (reuse) WirelessService.start(context, reuse = true) else startPairing()
                }, modifier = width.heightIn(min = 52.dp), shape = KrfrPill,
                    colors = ButtonDefaults.buttonColors(KrfrAdaptive.link(), KrfrAdaptive.onLink())) {
                    Text(stringResource(if (reuse) R.string.wifi_retry else R.string.wifi_start))
                }
            }
            OutlinedButton(onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }
                    .onFailure { Toast.makeText(context, R.string.wifi_unavailable, Toast.LENGTH_LONG).show() }
            }, modifier = width.heightIn(min = 48.dp), shape = KrfrPill) {
                Text(stringResource(R.string.wifi_settings))
            }
            if (!state.stage.busy && (state.searching || canConnect)) {
                HorizontalDivider()
                if (state.searching && !reuse) {
                    TextButton(onClick = { manual = !manual }, modifier = width) { Text(stringResource(R.string.wifi_manual)) }
                    AnimatedVisibility(manual) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            var pairPort by remember(state.pairPort) { mutableStateOf(state.pairPort?.toString().orEmpty()) }
                            var code by remember(state.pairPort) { mutableStateOf("") }
                            Text(stringResource(R.string.wifi_manual_hint), style = MaterialTheme.typography.bodyMedium)
                            Digits(R.string.wifi_pair_port, pairPort) { pairPort = it }
                            Digits(R.string.wifi_code, code, true) { code = it }
                            val port = WirelessPolicy.port(pairPort)
                            Button(enabled = port != null && WirelessPolicy.code(code), modifier = width,
                                onClick = { port?.let { WirelessService.submit(it, code) }; code = "" }) {
                                Text(stringResource(R.string.wifi_pair))
                            }
                        }
                    }
                }
                if (canConnect) {
                    TextButton(onClick = { again = !again }, modifier = width) { Text(stringResource(R.string.wifi_again)) }
                    AnimatedVisibility(again) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            var text by remember(state.connectPort) { mutableStateOf(state.connectPort?.toString().orEmpty()) }
                            Text(stringResource(R.string.wifi_again_hint), style = MaterialTheme.typography.bodyMedium)
                            Digits(R.string.wifi_connect_port, text) { text = it }
                            val port = WirelessPolicy.port(text)
                            Button(enabled = port != null, modifier = width, onClick = { port?.let { WirelessService.start(context, reuse = true, port = it) } }) {
                                Text(stringResource(R.string.wifi_connect))
                            }
                        }
                    }
                }
                if (reuse) {
                    TextButton(onClick = { startPairing() }, modifier = width) { Text(stringResource(R.string.wifi_repair)) }
                }
            }
            if (state.searching) {
                TextButton(onClick = { WirelessService.stop() }, modifier = width) { Text(stringResource(android.R.string.cancel)) }
            }
            Text(stringResource(R.string.wifi_security), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!state.searching) RootEntry()
            if (canSwitch) TextButton(onClick = onSwitch, modifier = width) { Text(stringResource(R.string.wifi_switch)) }
        }
    }
}

@Composable
private fun Digits(label: Int, value: String, secret: Boolean = false, change: (String) -> Unit) {
    OutlinedTextField(value, { text -> change(text.filter { it in '0'..'9' }.take(if (secret) 6 else 5)) },
        modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(label)) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (secret) KeyboardType.NumberPassword else KeyboardType.Number),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None)
}
