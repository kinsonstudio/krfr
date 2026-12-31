package com.github.krfr.ui.screens

import android.content.Context
import com.github.krfr.ui.components.SignalPanel
import com.github.krfr.BuildConfig
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.graphicsLayer
import com.github.krfr.ui.theme.LocalUiStyle
import com.github.krfr.ui.theme.UiStyle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.krfr.data.CountryPresets
import com.github.krfr.data.LanguageManager
import com.github.krfr.data.descFor
import com.github.krfr.data.nameFor
import com.github.krfr.data.PresetCarriers
import com.github.krfr.manager.CarrierConfigManager
import com.github.krfr.manager.Coverage
import com.github.krfr.manager.AutoTarget
import com.github.krfr.manager.AdvancedOverride
import com.github.krfr.manager.AdvancedPlan
import com.github.krfr.manager.batchCards
import com.github.krfr.manager.LogStore
import com.github.krfr.manager.LogTexts
import com.github.krfr.manager.OperationState
import com.github.krfr.manager.ShizukuHelper
import com.github.krfr.manager.toSimCardsUserMessage
import com.github.krfr.model.SimCardInfo
import com.github.krfr.ui.components.PageHeader
import com.github.krfr.ui.components.SectionLabel
import com.github.krfr.ui.components.SoftStatusBanner
import com.github.krfr.ui.theme.KrfrAdaptive
import com.github.krfr.R
import com.github.krfr.ui.theme.KrfrCardShape
import com.github.krfr.ui.theme.KrfrPill
import com.github.krfr.ui.theme.KrfrSelectShape
import com.github.krfr.ui.theme.clickableNoIndication
import com.github.krfr.ui.theme.clickablePressScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.github.krfr.ui.glass.GlassSurface
import com.github.krfr.ui.theme.uiBottomInset
import com.github.krfr.ui.theme.isDarkSurface

private val editSaver = androidx.compose.runtime.saveable.listSaver<
    androidx.compose.runtime.snapshots.SnapshotStateMap<Int, SlotFormDraft>, Any>(
    save = { edits ->
        edits.flatMap { (id, d) ->
            listOf(id, d.countryCode, d.customCountryCode, d.isCustomCountryCode,
                d.carrier?.let { PresetCarriers.presets.indexOf(it) } ?: -1, d.customCarrierName)
        }
    },
    restore = { fields ->
        mutableStateMapOf<Int, SlotFormDraft>().apply {
            fields.chunked(6).forEach {
                put(it[0] as Int, SlotFormDraft(it[1] as String, it[2] as String, it[3] as Boolean,
                    PresetCarriers.presets.getOrNull(it[4] as Int), it[5] as String))
            }
        }
    }
)

// 配置页：双卡草稿独立，保存/还原/全部还原
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfigScreen(
    readCards: (Context) -> List<SimCardInfo> = { CarrierConfigManager.getSimCards(it, forceRefresh = true) }
) {
    var tools by rememberSaveable { mutableStateOf(false) }
    if (!BuildConfig.OSS && tools) TikTokToolbox { tools = false }
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    var selectedId by rememberSaveable { mutableStateOf<Int?>(null) }
    var simCards by remember { mutableStateOf<List<SimCardInfo>>(emptyList()) }
    var isLoadingSimCards by remember { mutableStateOf(false) }
    var simCardsError by remember { mutableStateOf<String?>(null) }
    var isSimCardMenuExpanded by remember { mutableStateOf(false) }
    var isCountryCodeMenuExpanded by remember { mutableStateOf(false) }
    var isCarrierMenuExpanded by remember { mutableStateOf(false) }
    var isApplyingConfig by remember { mutableStateOf(false) }
    var activeAction by remember { mutableStateOf<String?>(null) }
    var refreshTrigger by remember { mutableStateOf(0) }
    var committedId by remember { mutableStateOf<Int?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf(false) }
    var statusIsError by remember { mutableStateOf(false) }
    var offerShizuku by remember { mutableStateOf(false) }
    var deniedMessage by remember { mutableIntStateOf(R.string.wifi_reset_denied) }
    fun explainDenial(error: Exception) {
        deniedMessage = when (error) {
            is CarrierConfigManager.WirelessWriteDenied -> R.string.wifi_write_denied
            is CarrierConfigManager.WirelessResetDenied -> R.string.wifi_reset_denied
            else -> return
        }
        offerShizuku = ShizukuHelper.isInstalled(context)
    }
    if (offerShizuku && !isApplyingConfig) {
        val running = ShizukuHelper.isBinderAvailable()
        AlertDialog(
            onDismissRequest = { offerShizuku = false },
            title = { Text(stringResource(R.string.wifi_title)) },
            text = { Text(stringResource(deniedMessage)) },
            confirmButton = {
                TextButton(onClick = {
                    offerShizuku = false
                    runCatching {
                        if (ShizukuHelper.isBinderAvailable()) ShizukuHelper.requestPermissionIfNeeded()
                        else ShizukuHelper.openApp(context)
                    }.onFailure { LogStore.w("Shizuku: ${it.javaClass.simpleName}") }
                }) {
                    Text(stringResource(if (running) R.string.wifi_switch else R.string.open_shizuku))
                }
            },
            dismissButton = {
                TextButton(onClick = { offerShizuku = false }) { Text(stringResource(android.R.string.cancel)) }
            }
        )
    }
    val coroutineScope = rememberCoroutineScope()
    val edits = rememberSaveable(saver = editSaver) { mutableStateMapOf<Int, SlotFormDraft>() }
    val effectiveSimCard = simCards.find { it.subId == selectedId } ?: simCards.firstOrNull()
    val draft = effectiveSimCard?.let { draftFor(it, edits) } ?: SlotFormDraft("", "", false, null, "")
    val (selectedCountryCode, customCountryCode, isCustomCountryCode, selectedCarrier, customCarrierName) = draft
    val target = remember(draft) {
        AutoTarget.resolve(if (isCustomCountryCode) customCountryCode else selectedCountryCode,
            carrierValue(selectedCarrier, customCarrierName),
            (isCustomCountryCode && customCountryCode.length != 2) ||
                (selectedCarrier?.displayName == "" && customCarrierName.isBlank()))
    }

    fun edit(value: SlotFormDraft) {
        val sim = effectiveSimCard ?: return
        if (isApplyingConfig || committedId == sim.subId) return
        if (value == draftFromSimConfig(sim)) edits.remove(sim.subId) else edits[sim.subId] = value
    }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage ?: return@LaunchedEffect
        delay(2800)
        if (statusMessage == msg) statusMessage = null
    }

    LaunchedEffect(appContext, refreshTrigger) {
        isLoadingSimCards = true
        simCardsError = null
        runCatching {
            withContext(Dispatchers.IO) {
                readCards(appContext)
            }
        }.onSuccess {
            simCards = it
            committedId?.let { id -> edits.remove(id) }
            committedId = null
            if (it.none { card -> card.subId == selectedId }) selectedId = it.firstOrNull()?.subId
            if (it.isEmpty()) {
                simCardsError = context.getString(R.string.no_sim_shizuku)
            }
        }.onFailure {
            committedId = null
            simCardsError = it.toSimCardsUserMessage(context)
        }
        isLoadingSimCards = false
    }

    fun refreshSimCards() {
        refreshTrigger += 1
    }

    var repairing by remember { mutableStateOf(false) }
    var selection by remember { mutableStateOf<List<SimCardInfo>>(emptyList()) }
    AutoRepairEffect(simCards, isApplyingConfig || isLoadingSimCards || selection.isNotEmpty(), edits.keys.toSet(),
        onRefresh = ::refreshSimCards, onBusy = { repairing = it }, onStatus = { msg, error -> pending = true; statusMessage = msg; statusIsError = error })

    var report by rememberSaveable { mutableStateOf<String?>(null) }

    fun startCoverage(plan: AdvancedPlan?) {
        val cards = selection
        val goal = target ?: return
        if (isApplyingConfig || repairing || isLoadingSimCards || !OperationState.begin()) return
        selection = emptyList()
        isApplyingConfig = true
        activeAction = "cover"
        statusMessage = null
        coroutineScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            val lines = mutableListOf<String>()
            try {
                val ordered = withContext(Dispatchers.IO) {
                    OperationState.markRunning()
                    batchCards(cards, readCards(appContext))
                }
                for (card in ordered) {
                    if (OperationState.wasCancelled()) break
                    var baseApplied = false
                    try {
                        var original: com.github.krfr.manager.OriginalOperator? = null
                        val result = withContext(Dispatchers.IO) {
                            OperationState.markRunning()
                            check(!AdvancedOverride.pending(appContext, card.subId)) {
                                context.getString(R.string.adv_reset_first)
                            }
                            if (plan != null) {
                                check(plan.numeric == goal.numeric)
                                original = AdvancedOverride.capture(appContext, card.subId, card.slot - 1, plan)
                            }
                            CarrierConfigManager.autoCover(appContext, card, goal)
                        }
                        if (goal.matches(result) && result.savedTarget == goal.fields) {
                            baseApplied = true
                            edits.remove(card.subId)
                            lines += context.getString(R.string.cover_result, card.slot, goal.score(result))
                            if (plan != null) {
                                val detail = withContext(Dispatchers.IO) {
                                    OperationState.markRunning()
                                    AdvancedOverride.apply(appContext, card.subId, card.slot - 1, plan, goal.name, checkNotNull(original))
                                }
                                lines += detail
                            }
                        } else lines += "SIM ${card.slot} · " + context.getString(R.string.cover_pending)
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (OperationState.wasCancelled() || e is InterruptedException) break
                        explainDenial(e)
                        val reason = if (baseApplied && plan != null && AdvancedOverride.pending(appContext, card.subId))
                            context.getString(R.string.adv_partial)
                        else formatErrorMessage(context, e)
                        val detail = if (baseApplied) context.getString(R.string.adv_mode) + " · " + reason
                            else context.getString(R.string.save_failed, reason)
                        lines += "SIM ${card.slot} · " + detail
                        LogStore.w("SIM ${card.slot} · auto · ${e.javaClass.simpleName} · $reason")
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!OperationState.wasCancelled()) lines += context.getString(R.string.save_failed, formatErrorMessage(context, e))
            } finally {
                if (OperationState.wasCancelled()) lines += context.getString(R.string.operation_cancelled)
                report = lines.joinToString("\n").ifBlank { context.getString(R.string.cover_pending) }
                OperationState.end()
                isApplyingConfig = false
                activeAction = null
                refreshSimCards()
            }
        }
    }

    if (!BuildConfig.OSS && selection.isNotEmpty() && target != null) {
        key(target, selection) {
            CoverOptions(target, selection.map { it.slot }.sorted(), { selection = emptyList() }, ::startCoverage)
        }
    }
    report?.let { message ->
        if (!offerShizuku) AlertDialog(onDismissRequest = { report = null },
            title = { Text(stringResource(R.string.cover_report)) },
            text = { Text(message, Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = { report = null }) { Text(stringResource(android.R.string.ok)) } })
    }

    Box(modifier = Modifier.fillMaxSize().then(
        if (LocalUiStyle.current == UiStyle.LIQUID_GLASS) Modifier.navigationBarsPadding() else Modifier
    )) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = uiBottomInset(154.dp, 76.dp))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            PageHeader(
                title = "krfr",
                subtitle = stringResource(R.string.app_tagline),
                logoText = "K",
                onRefresh = ::refreshSimCards,
                onTools = if (BuildConfig.OSS) null else ({ tools = true })
            )

            CurrentConfigsOverview(
                simCards = simCards,
                isLoading = isLoadingSimCards,
                errorMessage = simCardsError,
                selected = effectiveSimCard, target = target,
                running = activeAction == "cover",
                canStart = !isApplyingConfig && !repairing && !isLoadingSimCards,
                onAuto = { effectiveSimCard?.let { selection = listOf(it) } },
                onBoth = { selection = simCards.toList() }
            )

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SectionLabel(stringResource(R.string.sec_target_sim), Modifier.weight(1f))
                if (simCards.size > 1) {
                    ResetAllButton(
                        enabled = !isApplyingConfig && !repairing,
                        isApplying = isApplyingConfig && activeAction == "resetAll",
                        onResetAll = {
                            if (!isApplyingConfig && OperationState.begin()) {
                                coroutineScope.launch {
                                    isApplyingConfig = true
                                    activeAction = "resetAll"
                                    try {
                                        val result = withContext(Dispatchers.IO) {
                                            OperationState.markRunning()
                                            CarrierConfigManager.restoreAllToUnset(appContext)
                                        }
                                        pending = result.warnings.isNotEmpty()
                                        statusIsError = false
                                        statusMessage = buildOperationMessage(context.getString(R.string.reset_all_done), result.warnings)
                                        refreshSimCards()
                                        edits.clear()
                                    } catch (e: Exception) {
                                        statusIsError = true
                                        statusMessage = if (OperationState.wasCancelled()) {
                                            context.getString(R.string.operation_cancelled)
                                        } else {
                                            explainDenial(e)
                                            context.getString(R.string.reset_all_failed, formatErrorMessage(context, e))
                                        }
                                        LogStore.e(LogTexts.t("reset_all_failed", e.message.orEmpty()))
                                        delay(400)
                                        refreshSimCards()
                                    } finally {
                                        OperationState.end()
                                        isApplyingConfig = false
                                        activeAction = null
                                    }
                                }
                            }
                        }
                    )
                }
            }
            SimCardSelector(
                simCards = simCards,
                selectedSimCard = effectiveSimCard,
                isExpanded = isSimCardMenuExpanded,
                onExpandedChange = { isSimCardMenuExpanded = it },
                onSimCardSelected = { if (!isApplyingConfig) selectedId = it.subId }
            )

            SectionLabel(stringResource(R.string.sec_override))
            CountryCodeSelector(
                selectedCountryCode = selectedCountryCode,
                isCustomCountryCode = isCustomCountryCode,
                customCountryCode = customCountryCode,
                isExpanded = isCountryCodeMenuExpanded,
                onExpandedChange = { isCountryCodeMenuExpanded = it },
                onCountryCodeSelected = { code ->
                    edit(draft.changeRegion(code, custom = false))
                },
                onCustomSelected = {
                    edit(draft.changeRegion(customCountryCode, custom = true))
                }
            )

            androidx.compose.animation.AnimatedVisibility(isCustomCountryCode) {
                CustomCountryCodeInput(
                    value = customCountryCode,
                    onValueChange = {
                        if (it.length <= 2 && it.all { char -> char in 'A'..'Z' || char in 'a'..'z' }) {
                            edit(draft.changeRegion(it.uppercase(), custom = true))
                        }
                    }
                )
            }

            Spacer(Modifier.height(10.dp))
            CarrierSelector(
                customCarrierName = customCarrierName,
                selectedCarrier = selectedCarrier,
                selectedCountryCode = selectedCountryCode,
                isCustomCountryCode = isCustomCountryCode,
                isExpanded = isCarrierMenuExpanded,
                onExpandedChange = { isCarrierMenuExpanded = it },
                onCarrierSelected = { carrier ->
                    edit(if (carrier.region.length == 2) draft.copy(carrier = carrier,
                        countryCode = carrier.region, isCustomCountryCode = false)
                    else draft.copy(carrier = carrier))
                }
            )

            androidx.compose.animation.AnimatedVisibility(selectedCarrier?.name == "自定义") {
                CustomCarrierNameInput(
                    value = customCarrierName,
                    onValueChange = { edit(draft.copy(customCarrierName = it)) }
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }

        SoftStatusBanner(
            message = statusMessage,
            isError = statusIsError,
            pending = pending,
            onDismiss = { statusMessage = null },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 24.dp)
                // 原生风格下按钮贴底，横幅要抬到按钮上方，不能只是 24dp
                .padding(bottom = uiBottomInset(150.dp, 74.dp))
        )

        ActionButtons(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 10.dp, bottom = uiBottomInset(90.dp, 12.dp)),
            effectiveSimCard = effectiveSimCard,
            selectedCountryCode = selectedCountryCode,
            isCustomCountryCode = isCustomCountryCode,
            customCountryCode = customCountryCode,
            selectedCarrier = selectedCarrier,
            customCarrierName = customCarrierName,
            isApplyingConfig = isApplyingConfig || repairing,
            activeAction = activeAction,
            onReset = { simCard ->
                if (!isApplyingConfig && OperationState.begin()) {
                    coroutineScope.launch {
                        isApplyingConfig = true
                        activeAction = "reset"
                        try {
                            val result = withContext(Dispatchers.IO) {
                                OperationState.markRunning()
                                CarrierConfigManager.resetCarrierConfig(appContext, simCard.subId)
                            }
                            pending = result.warnings.isNotEmpty()
                            statusIsError = false
                            statusMessage = buildOperationMessage(context.getString(R.string.config_reset), result.warnings)
                            committedId = simCard.subId
                            refreshSimCards()
                        } catch (e: Exception) {
                            statusIsError = true
                            statusMessage = if (OperationState.wasCancelled()) {
                                context.getString(R.string.operation_cancelled)
                            } else {
                                explainDenial(e)
                                context.getString(R.string.reset_failed, formatErrorMessage(context, e))
                            }
                            LogStore.e(LogTexts.t("restore_exception", e.message.orEmpty()))
                            delay(400)
                            refreshSimCards()
                        } finally {
                            OperationState.end()
                            isApplyingConfig = false
                            activeAction = null
                        }
                    }
                }
            },
            onSave = { simCard ->
                if (!isApplyingConfig && OperationState.begin()) {
                    val carrierName = carrierValue(selectedCarrier, customCarrierName).ifEmpty { null }
                    val countryCode = if (isCustomCountryCode) {
                        customCountryCode.takeIf { it.length == 2 }
                    } else {
                        selectedCountryCode
                    }

                    coroutineScope.launch {
                        isApplyingConfig = true
                        activeAction = "save"
                        try {
                            val result = withContext(Dispatchers.IO) {
                                OperationState.markRunning()
                                CarrierConfigManager.setCarrierConfig(
                                    appContext,
                                    simCard.subId,
                                    countryCode,
                                    carrierName
                                )
                            }
                            pending = false
                            statusIsError = result.warnings.isNotEmpty()
                            statusMessage = buildOperationMessage(context.getString(R.string.config_saved), result.warnings)
                            committedId = simCard.subId
                            refreshSimCards()
                        } catch (e: Exception) {
                            statusIsError = true
                            statusMessage = if (OperationState.wasCancelled()) {
                                context.getString(R.string.operation_cancelled)
                            } else {
                                explainDenial(e)
                                context.getString(R.string.save_failed, formatErrorMessage(context, e))
                            }
                            LogStore.e(LogTexts.t("save_exception", e.message.orEmpty()))
                            delay(400)
                            refreshSimCards()
                        } finally {
                            OperationState.end()
                            isApplyingConfig = false
                            activeAction = null
                        }
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimCardSelector(
    simCards: List<SimCardInfo>,
    selectedSimCard: SimCardInfo?,
    isExpanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSimCardSelected: (SimCardInfo) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    SelectField(
        label = stringResource(R.string.sim_card_label),
        value = selectedSimCard?.let { "SIM ${it.slot} · ${it.currentConfig["运营商名称"] ?: it.carrierName}" } ?: "",
        expanded = isExpanded,
        icon = Icons.Outlined.SimCard,
        onClick = { onExpandedChange(true) }
    )

    if (isExpanded) {
        ModalBottomSheet(
            onDismissRequest = { onExpandedChange(false) },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 1f),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            tonalElevation = 0.dp
        ) {
            SheetTitle(stringResource(R.string.select_sim_title))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .padding(horizontal = 8.dp)
            ) {
                items(simCards) { simCard ->
                    SelectorSheetOption(
                        text = "SIM ${simCard.slot} · ${simCard.currentConfig["运营商名称"] ?: simCard.carrierName}",
                        supportingText = formatConfigSummary(context, simCard),
                        selected = selectedSimCard?.subId == simCard.subId,
                        onClick = {
                            onSimCardSelected(simCard)
                            onExpandedChange(false)
                        }
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun CurrentConfigsOverview(
    simCards: List<SimCardInfo>,
    isLoading: Boolean,
    errorMessage: String?,
    selected: SimCardInfo?, target: AutoTarget?,
    running: Boolean, canStart: Boolean, onAuto: () -> Unit, onBoth: () -> Unit
) {
    SignalPanel {
        val ink = LocalContentColor.current
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.SimCard, null, tint = ink, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.current_state), modifier = Modifier.weight(1f),
                color = ink.copy(.85f), style = MaterialTheme.typography.labelLarge)
            if (isLoading) StatusBusySpinner(ink)
        }
        Spacer(Modifier.height(14.dp))
        if (simCards.isEmpty()) {
            Text(errorMessage ?: stringResource(if (isLoading) R.string.reading_sim else R.string.no_sim),
                color = ink, style = MaterialTheme.typography.bodyLarge)
        } else simCards.sortedBy { it.slot }.forEachIndexed { i, sim ->
            if (i > 0) HorizontalDivider(Modifier.padding(vertical = 14.dp), color = ink.copy(.2f))
            SimConfigSummary(sim)
        }
        if (!BuildConfig.OSS && selected != null) {
            HorizontalDivider(Modifier.padding(top = 14.dp, bottom = 10.dp), color = ink.copy(.16f))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.cover_goal, selected.slot), color = ink.copy(.80f),
                        style = MaterialTheme.typography.labelMedium)
                    Text(if (target != null) "${target.country}  ·  ${target.name}" else stringResource(R.string.cover_choose),
                        color = ink, style = MaterialTheme.typography.titleSmall, maxLines = 2,
                        overflow = TextOverflow.Ellipsis)
                }
                val background = if (ink == Color.White) Color.White else ink
                val tint = if (ink == Color.White) Color(0xFF14325B) else Color.White
                Button(onClick = onAuto, enabled = canStart && target != null,
                    colors = ButtonDefaults.buttonColors(containerColor = background, contentColor = tint,
                        disabledContainerColor = ink.copy(.14f), disabledContentColor = ink.copy(.75f)),
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                    if (running) StatusBusySpinner(tint)
                    else Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(if (running) R.string.cover_running else R.string.cover_auto))
                }
            }
            if (simCards.size == 2) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onBoth, enabled = canStart && target != null,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ink, disabledContentColor = ink.copy(.55f)),
                    border = BorderStroke(1.dp, ink.copy(.38f)), modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.dual_apply))
                }
            }
        }
    }
}

@Composable
private fun StatusBusySpinner(color: Color) {
    val spin = rememberInfiniteTransition(label = "status-busy")
    val angle by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = LinearEasing)
        ),
        label = "status-busy-angle"
    )
    Canvas(modifier = Modifier.size(14.dp)) {
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        drawArc(
            color = color,
            startAngle = angle,
            sweepAngle = 270f,
            useCenter = false,
            style = stroke
        )
    }
}

@Composable
private fun SimConfigSummary(simCard: SimCardInfo) {
    val ink = LocalContentColor.current
    val ctx = LocalContext.current
    val override = simCard.currentConfig
    val name = override["运营商名称"]
    val index = Coverage.score(simCard)
    val progress = remember(simCard.subId) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(index) { progress.animateTo(index / 100f, tween(480)) }
    val uncertain = name != null && listOf(simCard.systemCarrier, simCard.systemDisplay, simCard.systemSpn).any { it != name }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(name ?: simCard.carrierName, color = ink, modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.headlineMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text("SIM ${simCard.slot}", color = ink, style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.clip(KrfrPill).background(ink.copy(.14f)).padding(11.dp, 6.dp))
    }
    if (!BuildConfig.OSS && remember(simCard, OperationState.isRunning()) {
            AdvancedOverride.pending(ctx, simCard.subId)
        }) Text(stringResource(R.string.adv_pending), color = ink, style = MaterialTheme.typography.labelMedium)
    Spacer(Modifier.height(7.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(when {
            uncertain -> if (ink == Color.White) Color(0xFFFFCE79) else MaterialTheme.colorScheme.error
            override.isEmpty() -> ink.copy(.58f)
            else -> if (ink == Color.White) Color(0xFF78E9CB) else MaterialTheme.colorScheme.primary
        }))
        val state = stringResource(when {
            uncertain -> R.string.partial_readback
            override.isEmpty() -> R.string.status_default
            else -> R.string.overridden
        })
        Text(listOfNotNull(state, override["国家码"]?.uppercase()).joinToString("  ·  "),
            style = MaterialTheme.typography.labelMedium, color = ink.copy(.94f))
    }
    Row(Modifier.fillMaxWidth().padding(top = 7.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(stringResource(R.string.coverage_index), style = MaterialTheme.typography.labelMedium, color = ink)
        Canvas(Modifier.weight(1f).height(5.dp)) {
            val r = size.height / 2
            val start = androidx.compose.ui.geometry.Offset(r, r)
            val span = (size.width - size.height).coerceAtLeast(0f)
            drawLine(ink.copy(.18f), start, start.copy(x = r + span), size.height, StrokeCap.Round)
            if (progress.value > 0) drawLine(if (ink == Color.White) Color(0xFF86E7D2) else ink,
                start, start.copy(x = r + span * progress.value), size.height, StrokeCap.Round)
        }
        Text("$index / 100", color = ink, style = MaterialTheme.typography.labelLarge)
    }
    if (name != null) {
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.live_names, simCard.systemCarrier ?: "—", simCard.systemDisplay ?: "—",
            simCard.systemSpn ?: "—"), style = MaterialTheme.typography.bodySmall, color = ink.copy(.87f))
    }
}

private fun formatConfigSummary(context: Context, simCard: SimCardInfo): String {
    if (simCard.currentConfig.isEmpty()) {
        return context.getString(R.string.no_override)
    }
    fun keyLabel(key: String): String = when (key) {
        "国家码" -> context.getString(R.string.country_code_label)
        "运营商名称" -> context.getString(R.string.carrier_name_label)
        else -> key
    }
    return simCard.currentConfig.entries.joinToString(" · ") { (key, value) ->
        "${keyLabel(key)}: $value"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CountryCodeSelector(
    selectedCountryCode: String,
    isCustomCountryCode: Boolean,
    customCountryCode: String,
    isExpanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onCountryCodeSelected: (String) -> Unit,
    onCustomSelected: () -> Unit
) {
    val context = LocalContext.current
    val lang = LanguageManager.currentLang(context)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val displayText = when {
        isCustomCountryCode -> customCountryCode.ifEmpty { stringResource(R.string.custom) }
        selectedCountryCode.isEmpty() -> ""
        else -> CountryPresets.countries.find { it.code == selectedCountryCode }
            ?.let { "${it.nameFor(lang)} (${it.code})" }
            ?: selectedCountryCode
    }

    SelectField(
        label = stringResource(R.string.country_code_label),
        value = displayText,
        expanded = isExpanded,
        icon = Icons.Outlined.Public,
        onClick = { onExpandedChange(true) }
    )

    if (isExpanded) {
        ModalBottomSheet(
            onDismissRequest = { onExpandedChange(false) },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 1f),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            tonalElevation = 0.dp
        ) {
            SheetTitle(stringResource(R.string.select_country_title))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .padding(horizontal = 8.dp)
            ) {
                items(CountryPresets.countries) { countryInfo ->
                    SelectorSheetOption(
                        text = "${countryInfo.nameFor(lang)} (${countryInfo.code})",
                        selected = !isCustomCountryCode && selectedCountryCode == countryInfo.code,
                        onClick = {
                            onCountryCodeSelected(countryInfo.code)
                            onExpandedChange(false)
                        }
                    )
                }
                item {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    SelectorSheetOption(
                        text = stringResource(R.string.custom),
                        selected = isCustomCountryCode,
                        onClick = {
                            onCustomSelected()
                            onExpandedChange(false)
                        }
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun CustomCountryCodeInput(
    value: String,
    onValueChange: (String) -> Unit
) {
    val focusManager = LocalFocusManager.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(stringResource(R.string.custom_country_hint)) },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Done
        ),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        singleLine = true,
        shape = KrfrSelectShape,
        modifier = Modifier.fillMaxWidth()
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CarrierSelector(
    customCarrierName: String,
    selectedCarrier: PresetCarriers.CarrierPreset?,
    selectedCountryCode: String,
    isCustomCountryCode: Boolean,
    isExpanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onCarrierSelected: (PresetCarriers.CarrierPreset) -> Unit
) {
    val context = LocalContext.current
    val lang = LanguageManager.currentLang(context)
    val carrierMenuItems = remember(selectedCountryCode, isCustomCountryCode, lang) {
        buildCarrierMenuItems(
            selectedCountryCode = selectedCountryCode,
            isCustomCountryCode = isCustomCountryCode,
            lang = lang
        )
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    SelectField(
        label = stringResource(R.string.carrier_name_label),
        value = carrierValue(selectedCarrier, customCarrierName),
        expanded = isExpanded,
        icon = Icons.Outlined.CellTower,
        onClick = { onExpandedChange(true) }
    )

    if (isExpanded) {
        ModalBottomSheet(
            onDismissRequest = { onExpandedChange(false) },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 1f),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            tonalElevation = 0.dp
        ) {
            SheetTitle(stringResource(R.string.select_carrier_title))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .padding(horizontal = 8.dp)
            ) {
                items(carrierMenuItems) { item ->
                    when (item) {
                        is CarrierMenuItem.Header -> {
                            Text(
                                item.title,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        is CarrierMenuItem.Option -> {
                            SelectorSheetOption(
                                text = item.carrier.nameFor(lang),
                                supportingText = item.carrier.displayName.takeIf { it != item.carrier.nameFor(lang) },
                                selected = selectedCarrier == item.carrier,
                                onClick = {
                                    onCarrierSelected(item.carrier)
                                    onExpandedChange(false)
                                }
                            )
                        }
                        CarrierMenuItem.Divider -> {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SelectField(
    label: String,
    value: String,
    expanded: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    val rotation by androidx.compose.animation.core.animateFloatAsState(
        if (expanded) 180f else 0f, tween(180), label = "expand")
    val outline by androidx.compose.animation.animateColorAsState(
        if (expanded) KrfrAdaptive.link() else MaterialTheme.colorScheme.outlineVariant,
        tween(160), label = "outline")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(KrfrSelectShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = if (expanded) 1.5.dp else 1.dp,
                color = outline,
                shape = KrfrSelectShape
            )
            .clickablePressScale(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(KrfrAdaptive.linkSoft()),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = KrfrAdaptive.link(), modifier = Modifier.size(21.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                value.ifEmpty { stringResource(R.string.tap_to_select) },
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = if (value.isEmpty()) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(if (expanded) KrfrAdaptive.linkSoft() else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = if (expanded) KrfrAdaptive.link() else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = rotation }
            )
        }
    }
}

@Composable
private fun SheetTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)
    )
}

@Composable
private fun SelectorSheetOption(
    text: String,
    onClick: () -> Unit,
    supportingText: String? = null,
    selected: Boolean = false
) {
    val accent = KrfrAdaptive.link()
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp))
        .background(if (selected) KrfrAdaptive.linkSoft() else Color.Transparent)
        .clickablePressScale(onClick).padding(horizontal = 16.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(text, style = MaterialTheme.typography.titleMedium,
                color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!supportingText.isNullOrBlank()) Text(supportingText,
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
        if (selected) Icon(Icons.Outlined.CheckCircle, null, tint = accent, modifier = Modifier.size(22.dp))
    }
}

private fun buildCarrierMenuItems(
    selectedCountryCode: String = "",
    isCustomCountryCode: Boolean = false,
    lang: String = "zh-CN"
): List<CarrierMenuItem> {
    val carriersByRegion = PresetCarriers.presets
        .filter { it.region.isNotEmpty() }
        .groupBy { it.region }
    val countryNames = CountryPresets.countries.associate { it.code to it.nameFor(lang) }
    val result = mutableListOf<CarrierMenuItem>()

    val regionOrder = when {
        !isCustomCountryCode && selectedCountryCode.length == 2 &&
            carriersByRegion.containsKey(selectedCountryCode.uppercase()) -> {
            listOf(selectedCountryCode.uppercase())
        }
        else -> CountryPresets.countries.map { it.code }
    }

    regionOrder.forEach { region ->
        val carriers = carriersByRegion[region] ?: return@forEach
        result.add(CarrierMenuItem.Header(countryNames[region] ?: region))
        carriers.sortedBy { it.name }.forEach { carrier ->
            result.add(CarrierMenuItem.Option(carrier))
        }
        if (regionOrder.size > 1) {
            result.add(CarrierMenuItem.Divider)
        }
    }

    if (result.lastOrNull() is CarrierMenuItem.Divider) {
        result.removeAt(result.lastIndex)
    }

    PresetCarriers.presets
        .filter { it.region.isEmpty() }
        .sortedBy { it.name }
        .forEach { carrier ->
            result.add(0, CarrierMenuItem.Option(carrier))
        }

    return result
}

private sealed class CarrierMenuItem {
    data class Header(val title: String) : CarrierMenuItem()
    data class Option(val carrier: PresetCarriers.CarrierPreset) : CarrierMenuItem()
    object Divider : CarrierMenuItem()
}

@Composable
private fun CustomCarrierNameInput(
    value: String,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.filterNot(Char::isISOControl).take(80)) },
        singleLine = true,
        label = { Text(stringResource(R.string.custom_carrier_hint)) },
        shape = KrfrSelectShape,
        modifier = Modifier.fillMaxWidth()
    )
}

private fun buildOperationMessage(successMessage: String, warnings: List<String>): String {
    if (warnings.isEmpty()) return successMessage
    return warnings.joinToString(" · ").take(320)
}

private fun formatErrorMessage(context: Context, error: Throwable): String {
    var current: Throwable = error
    while (current.cause != null && current.message.isNullOrBlank()) {
        current = current.cause!!
    }
    return current.message?.lineSequence()?.firstOrNull()?.take(160)
        ?: current.javaClass.simpleName.ifBlank { context.getString(R.string.unknown_error) }
}

/** 列表内的「一键还原全部 SIM」入口，避免固定在底部遮挡内容 */
@Composable
private fun ResetAllButton(
    enabled: Boolean,
    isApplying: Boolean,
    onResetAll: () -> Unit
) {
    TextButton(onClick = onResetAll, enabled = enabled) {
        Icon(Icons.Outlined.RestartAlt, null, Modifier.size(17.dp))
        Spacer(Modifier.width(4.dp))
        Text(stringResource(if (isApplying) R.string.resetting else R.string.reset_all),
            style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun ActionButtons(
    modifier: Modifier = Modifier,
    effectiveSimCard: SimCardInfo?,
    selectedCountryCode: String,
    isCustomCountryCode: Boolean,
    customCountryCode: String,
    selectedCarrier: PresetCarriers.CarrierPreset?,
    customCarrierName: String,
    isApplyingConfig: Boolean,
    activeAction: String?,
    onReset: (SimCardInfo) -> Unit,
    onSave: (SimCardInfo) -> Unit
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val canSave = !isApplyingConfig && effectiveSimCard != null &&
            (!isCustomCountryCode || customCountryCode.length == 2) &&
            (selectedCarrier?.name != "自定义" || customCarrierName.isNotBlank()) &&
            (selectedCountryCode.isNotBlank() || selectedCarrier != null)
        val resetLabel = stringResource(when {
            isApplyingConfig && activeAction == "reset" -> R.string.resetting
            isApplyingConfig -> R.string.please_wait
            else -> R.string.reset_config
        })
        val saveLabel = stringResource(when {
            isApplyingConfig && activeAction == "save" -> R.string.saving
            isApplyingConfig -> R.string.please_wait
            else -> R.string.save_config
        })
        val reset = { effectiveSimCard?.let(onReset); Unit }
        val save = { effectiveSimCard?.let(onSave); Unit }
        val canReset = !isApplyingConfig && effectiveSimCard != null
        val button = Modifier.weight(1f).heightIn(min = 52.dp)
        FloatingAction(resetLabel, Icons.Outlined.RestartAlt, canReset, false, button, reset)
        FloatingAction(saveLabel, Icons.Outlined.Check, canSave, true, button, save)
    }
}

/** One rounded outline per action. No button wrapper, footer panel or second glass tint. */
@Composable
private fun FloatingAction(
    label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean,
    primary: Boolean, modifier: Modifier, onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val fill = if (primary && enabled) KrfrAdaptive.link()
        else colors.surface.copy(alpha = if (isDarkSurface()) .95f else .92f)
    val ink = when {
        !enabled -> colors.onSurface.copy(.45f)
        primary -> KrfrAdaptive.onLink()
        else -> colors.onSurface
    }
    Surface(onClick = onClick, enabled = enabled, shape = KrfrPill, color = fill,
        contentColor = ink, shadowElevation = if (enabled) 5.dp else 2.dp, modifier = modifier) {
        Row(Modifier.padding(horizontal = 9.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(icon, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
