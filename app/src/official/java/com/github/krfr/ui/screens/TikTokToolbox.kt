package com.github.krfr.ui.screens

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities.*
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.github.krfr.R
import com.github.krfr.ui.components.*
import com.github.krfr.ui.glass.LocalGlassBackdrop
import com.github.krfr.ui.theme.*
import kotlinx.coroutines.*
import java.net.URL
import javax.net.ssl.HttpsURLConnection

private data class Link(val network: Network?, val label: String, val valid: Boolean, val portal: Boolean)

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

private fun probe(link: Link) = diagnose(link.network != null, link.portal) {
    val request = link.network!!.openConnection(URL("https://www.tiktok.com/")) as HttpsURLConnection
    try {
        request.requestMethod = "HEAD"
        request.instanceFollowRedirects = false
        request.useCaches = false
        request.connectTimeout = 4500
        request.readTimeout = 4500
        request.responseCode
    } finally { request.disconnect() }
}

private val Verdict.title get() = when (this) {
    Verdict.OFFLINE -> R.string.tt_off
    Verdict.PORTAL -> R.string.tt_login
    Verdict.DNS -> R.string.tt_dns
    Verdict.TIMEOUT -> R.string.tt_timeout
    Verdict.TLS -> R.string.tt_tls
    Verdict.REPLIED -> R.string.tt_http
    Verdict.DECLINED -> R.string.tt_denied
    Verdict.SERVER -> R.string.tt_server
    Verdict.FAILED -> R.string.tt_unknown
    Verdict.CHANGED -> R.string.tt_changed
}

@Composable
internal fun TikTokToolbox(onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // Do not sample a backdrop from a different window.
        CompositionLocalProvider(LocalGlassBackdrop provides null) {
            ToolboxContent(onClose)
        }
    }
}

@Composable
internal fun ToolboxContent(onClose: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var link by remember { mutableStateOf<Link?>(null) }
    var result by remember { mutableStateOf<ProbeResult?>(null) }
    var busy by remember { mutableStateOf(false) }
    var apps by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) revision++
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(revision) {
        val current = withContext(Dispatchers.IO) { runCatching { connection(context) }.getOrNull() }
        if (link != current) result = null
        link = current
        apps = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "com.zhiliaoapp.musically.go")
                .mapNotNull { id -> runCatching {
                    val info = pm.getPackageInfo(id, 0)
                    id to (info.applicationInfo?.loadLabel(pm).toString() + "  " + info.versionName.orEmpty())
                }.getOrNull() }
        }
    }
    fun open(intent: Intent?) {
        if (intent == null || runCatching { context.startActivity(intent) }.isFailure)
            Toast.makeText(context, R.string.tt_failed, Toast.LENGTH_SHORT).show()
    }
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surface.copy(alpha = 1f), modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Row(Modifier.padding(vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back_cd))
                }
                Text(stringResource(R.string.toolbox_title), style = MaterialTheme.typography.titleLarge)
            }
            SignalPanel {
                Icon(Icons.Outlined.NetworkCheck, null, Modifier.size(34.dp))
                Spacer(Modifier.height(14.dp))
                AnimatedContent(if (busy) R.string.tt_busy else result?.verdict?.title ?: R.string.tt_intro,
                    transitionSpec = { (fadeIn(tween(145)) + slideInVertically { it/4 })
                        .togetherWith(fadeOut(tween(90))).using(null) }, label = "diagnosis") {
                    Text(stringResource(it), style = MaterialTheme.typography.headlineMedium)
                }
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.tt_link) + "  ·  " + (link?.label ?: "—") +
                    (result?.code?.let { "     HTTP $it" } ?: ""), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.tt_valid) + "  ·  " +
                    stringResource(if (link?.valid == true) R.string.tt_pass else R.string.tt_wait),
                    style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.tt_hint), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            Spacer(Modifier.height(14.dp))
            Button(modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = !busy, onClick = {
                if (busy) return@Button
                busy = true
                result = null
                scope.launch {
                    try {
                        val start = withContext(Dispatchers.IO) { connection(context) }
                        link = start
                        val response = withContext(Dispatchers.IO) { probe(start) }
                        val end = withContext(Dispatchers.IO) { connection(context) }
                        link = end
                        result = if (start.network == end.network) response else ProbeResult(Verdict.CHANGED)
                    } catch (e: CancellationException) { throw e }
                      catch (_: Exception) { result = ProbeResult(Verdict.FAILED) }
                    finally { busy = false }
                }
            }) {
                if (busy) {
                    CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(9.dp))
                }
                Text(stringResource(if (busy) R.string.tt_busy else if (result == null) R.string.tt_run else R.string.tt_again))
            }
            SectionLabel(stringResource(R.string.tt_next))
            Text(stringResource(when (result?.verdict) {
                Verdict.PORTAL -> R.string.tt_login_tip
                Verdict.DNS -> R.string.tt_dns_tip
                Verdict.TLS -> R.string.tt_time_tip
                Verdict.DECLINED, Verdict.SERVER -> R.string.tt_http_tip
                else -> R.string.tt_tips
            }), style = MaterialTheme.typography.bodyMedium)
            ToolAction(Icons.Outlined.Wifi, R.string.tt_net) { open(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
            if (result?.verdict == Verdict.TLS)
                ToolAction(Icons.Outlined.Schedule, R.string.tt_clock) { open(Intent(Settings.ACTION_DATE_SETTINGS)) }
            if (apps?.isEmpty() == true) Text(stringResource(R.string.tt_missing),
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            apps.orEmpty().forEach { (id, label) ->
                SectionLabel(label)
                ToolAction(Icons.Outlined.Info, R.string.tt_app) {
                    open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$id")))
                }
                ToolAction(Icons.Outlined.OpenInNew, R.string.tt_open) {
                    open(context.packageManager.getLaunchIntentForPackage(id))
                }
            }
            ToolAction(Icons.Outlined.HelpOutline, R.string.tt_help) {
                open(Intent(Intent.ACTION_VIEW, Uri.parse("https://support.tiktok.com/en/log-in-troubleshoot/troubleshooting/first-steps")))
            }
        }
    }
}

@Composable
private fun ToolAction(glyph: ImageVector, title: Int, action: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickablePressScale(action).padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(glyph, null, Modifier.size(36.dp).background(KrfrAdaptive.linkSoft(), CircleShape).padding(8.dp),
            tint = KrfrAdaptive.link())
        Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
