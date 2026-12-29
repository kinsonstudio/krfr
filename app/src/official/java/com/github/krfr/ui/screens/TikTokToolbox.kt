package com.github.krfr.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkCapabilities.*
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.github.krfr.BuildConfig
import com.github.krfr.R
import com.github.krfr.ui.components.*
import com.github.krfr.ui.glass.LocalGlassBackdrop
import com.github.krfr.ui.theme.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

internal data class Link(val network: Network?, val label: String, val valid: Boolean, val portal: Boolean)

private fun connection(context: Context): Link {
    val cm = context.getSystemService(ConnectivityManager::class.java)
    val n = cm?.activeNetwork
    val caps = cm?.getNetworkCapabilities(n)
    val label = when {
        n == null -> context.getString(R.string.tt_off)
        caps?.hasTransport(TRANSPORT_VPN) == true -> "VPN"
        caps?.hasTransport(TRANSPORT_WIFI) == true -> "Wi-Fi"
        caps?.hasTransport(TRANSPORT_CELLULAR) == true -> context.getString(R.string.tt_mobile)
        else -> context.getString(R.string.tt_other)
    }
    return Link(n, label, caps?.hasCapability(NET_CAPABILITY_VALIDATED) == true,
        caps?.hasCapability(NET_CAPABILITY_CAPTIVE_PORTAL) == true)
}

private val Verdict.title get() = when (this) {
    Verdict.OFFLINE -> R.string.tt_off
    Verdict.PORTAL -> R.string.tt_login
    Verdict.DNS -> R.string.tt_dns
    Verdict.TIMEOUT -> R.string.tt_timeout
    Verdict.TLS -> R.string.tt_tls
    Verdict.REPLIED -> R.string.tt_http
    Verdict.PATH -> R.string.tt_path
    Verdict.DECLINED -> R.string.tt_denied
    Verdict.SERVER -> R.string.tt_server
    Verdict.FAILED -> R.string.tt_unknown
    Verdict.CHANGED -> R.string.tt_changed
}

internal fun Context.openTool(intent: Intent?) {
    if (intent == null || runCatching { startActivity(intent) }.isFailure)
        Toast.makeText(this, R.string.tt_failed, Toast.LENGTH_SHORT).show()
}

internal fun Context.copyTool(value: String) {
    getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("TikTok", value))
    if (android.os.Build.VERSION.SDK_INT < 33) Toast.makeText(this, R.string.tt_copied, Toast.LENGTH_SHORT).show()
}

@Composable
internal fun TikTokToolbox(onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        CompositionLocalProvider(LocalGlassBackdrop provides null) { ToolboxContent(onClose) }
    }
}

@Composable
internal fun ToolboxContent(onClose: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var page by remember { mutableIntStateOf(0) }
    var link by remember { mutableStateOf<Link?>(null) }
    var result by remember { mutableStateOf<List<Reach>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var apps by remember { mutableStateOf<List<TargetApp>?>(null) }
    var selected by remember { mutableStateOf<String?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    val changes = remember { MutableStateFlow(0) }
    val content = remember { LinkEditor() }
    DisposableEffect(owner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) revision++
        }
        owner.lifecycle.addObserver(observer)
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val listener = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { changes.update { it + 1 } }
            override fun onLost(network: Network) { changes.update { it + 1 } }
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) { changes.update { it + 1 } }
        }
        runCatching { cm?.registerDefaultNetworkCallback(listener) }
        onDispose {
            owner.lifecycle.removeObserver(observer)
            runCatching { cm?.unregisterNetworkCallback(listener) }
        }
    }
    suspend fun snapshot() = withContext(Dispatchers.IO) { runCatching { connection(context) }.getOrNull() }
    LaunchedEffect(revision) {
        changes.collect {
            val current = snapshot()
            if (link != current) result = emptyList()
            link = current
        }
    }
    LaunchedEffect(revision) {
        apps = withContext(Dispatchers.IO) { installedApps(context) }
    }
    val app = apps?.firstOrNull { it.pkg == selected } ?: apps?.firstOrNull()
    fun runCheck() {
        if (busy) return
        busy = true
        result = emptyList()
        scope.launch {
            try {
                val start = checkNotNull(snapshot())
                link = start
                val response = checkSites(start.network != null, start.portal)
                val end = snapshot()
                link = end
                result = if (start == end) response else listOf(Reach("", ProbeResult(Verdict.CHANGED), 0))
                revision++
            } catch (e: CancellationException) { throw e }
              catch (_: Exception) { result = listOf(Reach("", ProbeResult(Verdict.FAILED), 0)) }
            finally { busy = false }
        }
    }
    val colors = MaterialTheme.colorScheme
    Surface(contentColor = MaterialTheme.colorScheme.onSurface, color = colors.surface.copy(alpha = 1f), modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 19.dp)) {
            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back_cd))
                }
                Text(stringResource(R.string.toolbox_title), style = MaterialTheme.typography.titleLarge)
            }
            Row(Modifier.fillMaxWidth().background(colors.onSurface.copy(.065f), KrfrPill)
                .padding(4.dp).selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
                listOf(R.string.tt_network, R.string.tt_apps, R.string.tt_links).forEachIndexed { index, title ->
                    val active = page == index
                    val bg by animateColorAsState(if (active) KrfrAdaptive.link() else androidx.compose.ui.graphics.Color.Transparent,
                        tween(145), label = "segment")
                    Box(Modifier.weight(1f).heightIn(min = 44.dp).clip(KrfrPill).background(bg)
                        .selectable(active, role = Role.Tab) { page = index }.padding(4.dp), contentAlignment = Alignment.Center) {
                        Text(stringResource(title), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
                            color = if (active) KrfrAdaptive.onLink() else colors.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            AnimatedContent(page, modifier = Modifier.weight(1f), transitionSpec = {
                (fadeIn(tween(150)) + slideInHorizontally { if (targetState > initialState) it/10 else -it/10 })
                    .togetherWith(fadeOut(tween(90))).using(null)
            }, label = "tools") { tab ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                    when (tab) {
                        0 -> NetworkPanel(link, busy, result, app, ::runCheck, { page = 1 }, { page = 2 })
                        1 -> AppPanel(apps, app, { selected = it }) { revision++ }
                        else -> LinkPanel(content, app, scope)
                    }
                }
            }
        }
    }
}

@Composable
internal fun NetworkPanel(link: Link?, busy: Boolean, checks: List<Reach>, app: TargetApp?, run: () -> Unit, manage: () -> Unit, links: () -> Unit) {
    val context = LocalContext.current
    val summary = summarize(checks)
    val verdict = checks.firstOrNull()?.result?.verdict
    val heading = when {
        busy -> R.string.tt_busy
        checks.isEmpty() -> R.string.tt_intro
        summary == Summary.PARTIAL -> R.string.tt_partial
        summary == Summary.HTTP_ONLY -> R.string.tt_reachable
        summary == Summary.RESPONDED -> R.string.tt_responded
        else -> verdict?.title ?: R.string.tt_unknown
    }
    SignalPanel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.NetworkCheck, null, Modifier.size(24.dp))
            Spacer(Modifier.width(9.dp))
            Text(link?.label ?: "—", style = MaterialTheme.typography.titleSmall)
        }
        Spacer(Modifier.height(16.dp))
        AnimatedContent(heading, transitionSpec = { fadeIn(tween(140)).togetherWith(fadeOut(tween(80))).using(null) },
            label = "diagnosis") { Text(stringResource(it), style = MaterialTheme.typography.headlineSmall) }
        Spacer(Modifier.height(7.dp))
        Text(stringResource(R.string.tt_valid) + "  ·  " +
            stringResource(if (link?.valid == true) R.string.tt_pass else R.string.tt_wait),
            style = MaterialTheme.typography.bodyMedium)
    }
    Spacer(Modifier.height(14.dp))
    PrimaryTool(if (busy) R.string.tt_busy else if (checks.isEmpty()) R.string.tt_run else R.string.tt_again, busy, run)
    Spacer(Modifier.height(10.dp))
    Hint(R.string.tt_hint)
    if (checks.any { it.host.isNotBlank() && it.result.verdict !in listOf(Verdict.OFFLINE, Verdict.PORTAL) }) {
        var details by remember(checks) { mutableStateOf(false) }
        SectionLabel(stringResource(R.string.tt_sites))
        ToolCard {
            checks.forEach { check ->
                LabelValueRow(if (check.host == WEB) stringResource(R.string.tt_home) else stringResource(R.string.tt_support),
                    stringResource(check.result.verdict.title) + "   ·   " + check.millis + " ms")
                AnimatedVisibility(details) {
                    Text(check.host + (check.result.code?.let { "   HTTP $it" } ?: ""),
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            TextButton(onClick = { details = !details }) {
                Text(stringResource(if (details) R.string.tt_hide else R.string.tt_details))
            }
        }
    }
    SectionLabel(stringResource(R.string.tt_next))
    Text(stringResource(when {
        summary == Summary.PARTIAL -> R.string.tt_partial_tip
        summary == Summary.HTTP_ONLY || verdict == Verdict.PATH -> R.string.tt_response_tip
        summary == Summary.RESPONDED -> R.string.tt_good_tip
        verdict == Verdict.PORTAL -> R.string.tt_login_tip
        verdict == Verdict.DNS -> R.string.tt_dns_tip
        verdict == Verdict.TLS -> R.string.tt_time_tip
        else -> R.string.tt_tips
    }), style = MaterialTheme.typography.bodyMedium)
    ToolAction(Icons.Outlined.Link, R.string.tt_go_links, links)
    if (app != null) ToolAction(Icons.Outlined.Tune, R.string.tt_manage, manage)
    if (checks.isNotEmpty()) ToolAction(Icons.Outlined.ContentCopy, R.string.tt_report) {
        // Intentionally omit URLs entered by the user, identifiers, IP addresses, SSIDs and SIM data.
        context.copyTool(buildString {
            appendLine("krfr " + BuildConfig.VERSION_NAME + " · Android " + android.os.Build.VERSION.RELEASE)
            appendLine((link?.label ?: "—") + " · " + context.getString(heading))
            checks.forEach { row ->
                append(row.host + " · " + context.getString(row.result.verdict.title))
                row.result.code?.let { append(" · HTTP $it") }
                appendLine(" · " + row.millis + " ms")
            }
            if (app != null) append("TikTok " + app.version + " · " + app.policy.name)
        })
    }
    ToolAction(Icons.Outlined.Wifi, R.string.tt_net) { context.openTool(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
    if (checks.any { it.result.verdict == Verdict.TLS })
        ToolAction(Icons.Outlined.Schedule, R.string.tt_clock) { context.openTool(Intent(Settings.ACTION_DATE_SETTINGS)) }
    ToolAction(Icons.AutoMirrored.Outlined.HelpOutline, R.string.tt_help) {
        context.openTool(Intent(Intent.ACTION_VIEW, Uri.parse("https://support.tiktok.com/en/log-in-troubleshoot/troubleshooting/first-steps")))
    }
}

@Composable
internal fun ToolCard(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.onSurface.copy(.05f), RoundedCornerShape(21.dp))
        .padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

@Composable
internal fun PrimaryTool(label: Int, busy: Boolean = false, action: () -> Unit) {
    Button(onClick = action, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp), enabled = !busy, shape = KrfrPill,
        colors = ButtonDefaults.buttonColors(KrfrAdaptive.link(), KrfrAdaptive.onLink())) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(9.dp))
        }
        Text(stringResource(label))
    }
}

@Composable
internal fun Hint(text: Int) {
    Text(stringResource(text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun ToolAction(glyph: ImageVector, title: Int, action: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickablePressScale(action).padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(glyph, null, Modifier.size(36.dp).background(KrfrAdaptive.linkSoft(), CircleShape).padding(8.dp),
            tint = KrfrAdaptive.link())
        Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
