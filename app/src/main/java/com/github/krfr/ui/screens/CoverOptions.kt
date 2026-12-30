package com.github.krfr.ui.screens

import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.github.krfr.BuildConfig
import com.github.krfr.R
import com.github.krfr.manager.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun RootEntry() {
    if (BuildConfig.OSS) return
    val connected by WirelessLink.root.collectAsState()
    val context = LocalContext.current.applicationContext
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    if (connected) {
        Text(stringResource(R.string.root_ready), style = MaterialTheme.typography.bodySmall)
        return
    }
    OutlinedButton(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = {
        if (!OperationState.begin()) return@OutlinedButton
        busy = true
        failed = false
        scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            var session: PhoneSession? = null
            try {
                withContext(Dispatchers.IO) { session = RootBackend.open(context) }
                WirelessService.stop()
                WirelessLink.install(checkNotNull(session))
                session = null
                LogStore.i("Root connected")
            } catch (e: Exception) {
                failed = true
                LogStore.w("Root · ${e.javaClass.simpleName}")
            } finally {
                session?.let { unused -> Thread { unused.close() }.start() }
                OperationState.end()
                busy = false
            }
        }
    }) { Text(stringResource(if (busy) R.string.root_wait else R.string.root_connect)) }
    if (failed) Text(stringResource(R.string.root_failed), color = MaterialTheme.colorScheme.error)
}

@Composable
internal fun CoverOptions(goal: AutoTarget, slots: List<Int>, close: () -> Unit, start: (AdvancedPlan?) -> Unit) {
    val root by WirelessLink.root.collectAsState()
    val usa = goal.country == "US" && goal.name == "T-Mobile USA"
    var advanced by remember { mutableStateOf(false) }
    var numeric by remember { mutableStateOf(if (usa) "310260" else "") }
    var carrier by remember { mutableStateOf(false) }
    var cid by remember { mutableStateOf(if (usa) "1" else "") }
    var agreed by remember { mutableStateOf(false) }
    val supported = Build.VERSION.SDK_INT >= 30 && AdvancedOverride.carrierTestAvailable
    val allowed = !advanced || (Build.VERSION.SDK_INT >= 29 && root && validNumeric(numeric) &&
        (!carrier || (supported && (cid.toIntOrNull() ?: 0) > 0)) && agreed)
    AlertDialog(onDismissRequest = close,
        title = { Text(stringResource(if (slots.size == 2) R.string.dual_apply else R.string.cover_auto)) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(slots.joinToString(" + ") { "SIM $it" } + "  ·  " + goal.country + "  ·  " + goal.name,
                    style = MaterialTheme.typography.titleMedium)
                if (slots.size == 2) Text(stringResource(R.string.dual_note))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.adv_mode), Modifier.weight(1f))
                    Switch(checked = advanced, onCheckedChange = { advanced = it; agreed = false })
                }
                if (advanced) {
                    Text(stringResource(R.string.adv_risk), color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium)
                    if (Build.VERSION.SDK_INT < 29) Text(stringResource(R.string.adv_unavailable))
                    else {
                        RootEntry()
                        OutlinedTextField(numeric, {
                            numeric = it.filter { c -> c in '0'..'9' }.take(6)
                            agreed = false
                        }, label = { Text("MCC + MNC") }, supportingText = { Text(stringResource(R.string.adv_digits)) },
                            modifier = Modifier.fillMaxWidth(), singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(carrier, { carrier = it; agreed = false }, enabled = supported)
                            Text("Carrier ID")
                        }
                        if (!supported) Text(stringResource(R.string.cid_limit), style = MaterialTheme.typography.bodySmall)
                        if (carrier) OutlinedTextField(cid, {
                            cid = it.filter { c -> c in '0'..'9' }.take(10)
                            agreed = false
                        }, label = { Text("Carrier ID") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(agreed, { agreed = it })
                            Text(stringResource(R.string.adv_agree))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = allowed, onClick = {
                start(if (advanced) AdvancedPlan(numeric, if (carrier) cid.toIntOrNull() else null) else null)
            }) { Text(stringResource(R.string.cover_start)) }
        },
        dismissButton = { TextButton(onClick = close) { Text(stringResource(android.R.string.cancel)) } }
    )
}
