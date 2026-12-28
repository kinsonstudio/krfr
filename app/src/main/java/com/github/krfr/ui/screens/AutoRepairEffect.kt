package com.github.krfr.ui.screens

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.github.krfr.BuildConfig
import com.github.krfr.R
import com.github.krfr.manager.*
import com.github.krfr.model.SimCardInfo
import kotlinx.coroutines.*

@Composable
internal fun AutoRepairEffect(
    cards: List<SimCardInfo>, busy: Boolean, dirty: Set<Int>,
    onBusy: (Boolean) -> Unit, onRefresh: () -> Unit, onStatus: (String, Boolean) -> Unit
) {
    if (BuildConfig.OSS) return
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val state by lifecycle.currentStateFlow.collectAsState()
    val refresh by rememberUpdatedState(onRefresh)
    val report by rememberUpdatedState(onStatus)
    LaunchedEffect(cards, busy, dirty, state) {
        if (busy || state != Lifecycle.State.RESUMED) return@LaunchedEffect
        val pending = cards.filter { it.subId !in dirty && Coverage.eligible(it) }
        if (pending.isEmpty()) return@LaunchedEffect
        delay(1800)
        var changed = false
        for (card in pending) {
            if (lifecycle.currentState != Lifecycle.State.RESUMED || !OperationState.begin()) break
            try {
                onBusy(true)
                report(context.getString(R.string.auto_repair, card.slot), false)
                val applied = withContext(Dispatchers.IO) {
                    OperationState.markRunning()
                    CarrierConfigManager.repairIfNeeded(context.applicationContext, card)
                }
                changed = changed || applied
                report(if (applied) context.getString(R.string.repair_readback) else "", false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LogStore.w("SIM ${card.slot} retry: ${e.message}")
                report(context.getString(R.string.repair_incomplete), true)
            } finally {
                OperationState.end()
                onBusy(false)
            }
        }
        if (changed) refresh()
    }
}
