package com.github.krfr.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.github.krfr.R
import com.github.krfr.manager.AppSupport
import com.github.krfr.manager.AppSupport.Policy
import com.github.krfr.ui.components.*
import kotlinx.coroutines.*

internal data class TargetApp(val pkg: String, val label: String, val version: String,
    val enabled: Boolean, val internet: Boolean, val policy: Policy)

internal fun installedApps(context: Context): List<TargetApp> {
    val pm = context.packageManager
    return AppSupport.packages.mapNotNull { pkg ->
        runCatching {
            val info = pm.getPackageInfo(pkg, 0)
            val app = checkNotNull(info.applicationInfo)
            TargetApp(pkg, app.loadLabel(pm).toString(), info.versionName.orEmpty(),
                app.enabled && app.flags and android.content.pm.ApplicationInfo.FLAG_SUSPENDED == 0,
                pm.checkPermission(Manifest.permission.INTERNET, pkg) == PackageManager.PERMISSION_GRANTED,
                AppSupport.inspect(context, pkg))
        }.getOrNull()
    }
}

@Composable
internal fun AppPanel(apps: List<TargetApp>?, app: TargetApp?, select: (String) -> Unit, refresh: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var ask by remember { mutableStateOf<TargetApp?>(null) }
    var stopping by remember { mutableStateOf(false) }
    if (app == null) {
        ToolCard {
            Text(stringResource(if (apps == null) R.string.tt_busy else R.string.tt_missing))
            if (apps != null) {
                TextButton(onClick = { context.openTool(Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS)) }) {
                    Text(stringResource(R.string.tt_installed))
                }
            }
            TextButton(onClick = refresh) { Text(stringResource(R.string.tt_refresh)) }
        }
        return
    }
    if (apps.orEmpty().size > 1) {
        apps.orEmpty().forEach { item ->
            FilterChip(selected = item.pkg == app.pkg, onClick = { select(item.pkg) }, enabled = !stopping,
                label = { Text(item.label + "  ·  " + item.pkg) })
        }
    }
    SignalPanel {
        Text(app.label + "  ·  " + app.version, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(4.dp))
        Text(app.pkg, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(12.dp))
        Text(stringResource(when {
            !app.enabled -> R.string.tt_disabled
            !app.internet -> R.string.tt_no_permission
            else -> R.string.tt_declared
        }), style = MaterialTheme.typography.bodyMedium)
    }
    SectionLabel(stringResource(R.string.tt_policy))
    ToolCard {
        Text(stringResource(when (app.policy) {
            Policy.DENIED -> R.string.tt_blocked
            Policy.SAVER -> R.string.tt_saver
            Policy.EXEMPT -> R.string.tt_exempt
            Policy.DEFAULT -> R.string.tt_default
            Policy.UNKNOWN -> R.string.tt_policy_unknown
        }), style = MaterialTheme.typography.titleMedium)
        Hint(R.string.tt_policy_hint)
        TextButton(onClick = {
            val uri = Uri.parse("package:${app.pkg}")
            runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS, uri)) }
                .onFailure { context.openTool(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri)) }
        }) { Text(stringResource(R.string.tt_data_settings)) }
    }
    SectionLabel(stringResource(R.string.tt_actions))
    if (app.enabled) {
        PrimaryTool(R.string.tt_restart, stopping) { ask = app }
        ToolAction(Icons.Outlined.PlayArrow, R.string.tt_open) {
            context.openTool(context.packageManager.getLaunchIntentForPackage(app.pkg))
        }
    }
    ToolAction(Icons.Outlined.Info, R.string.tt_app) {
        context.openTool(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.pkg}")))
    }
    ToolAction(Icons.Outlined.Refresh, R.string.tt_refresh, refresh)
    Hint(R.string.tt_cache_hint)
    ask?.let { chosen ->
        AlertDialog(onDismissRequest = { ask = null },
            title = { Text(stringResource(R.string.tt_restart)) },
            text = { Text(chosen.label + "  ·  " + chosen.pkg + "\n\n" + stringResource(R.string.tt_restart_warning)) },
            dismissButton = { TextButton(onClick = { ask = null }) { Text(stringResource(android.R.string.cancel)) } },
            confirmButton = {
                TextButton(onClick = {
                    ask = null
                    if (stopping) return@TextButton
                    stopping = true
                    scope.launch {
                        try {
                            val intent = checkNotNull(context.packageManager.getLaunchIntentForPackage(chosen.pkg))
                            withContext(Dispatchers.IO) { AppSupport.stop(context, chosen.pkg) }
                            context.startActivity(intent)
                        } catch (e: CancellationException) { throw e }
                          catch (_: Exception) { Toast.makeText(context, R.string.tt_restart_failed, Toast.LENGTH_LONG).show() }
                        finally { stopping = false; refresh() }
                    }
                }) { Text(stringResource(R.string.tt_restart)) }
            })
    }
}

internal class LinkEditor {
    var input by mutableStateOf("")
    var post by mutableStateOf<Post?>(null)
    var notice by mutableIntStateOf(0)
    var busy by mutableStateOf(false)
    var job: Job? = null

    fun edit(value: String) {
        job?.cancel()
        busy = false
        input = value.take(4096)
        post = TikTokLinks.parse(input)
        notice = 0
    }

    fun lookup(scope: CoroutineScope, original: Post) {
        if (busy) return
        busy = true
        notice = 0
        job = scope.launch {
            try {
                if (original.kind == Kind.SHORT) {
                    val expanded = withContext(Dispatchers.IO) { expandPost(original) }
                    if (expanded == null) notice = R.string.tt_expand_error else post = expanded
                } else {
                    val found = withContext(Dispatchers.IO) { checkVideo(original) }
                    notice = if (found) R.string.tt_found else R.string.tt_no_embed
                }
            } catch (e: CancellationException) { throw e }
              catch (_: Exception) { notice = R.string.tt_lookup_error }
            finally { if (isActive) busy = false }
        }
    }
}

@Composable
internal fun LinkPanel(editor: LinkEditor, app: TargetApp?, scope: CoroutineScope) {
    val context = LocalContext.current
    val post = editor.post
    fun view(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        if (app?.enabled == true) {
            if (runCatching { context.startActivity(Intent(intent).setPackage(app.pkg)) }.isSuccess) return
        }
        context.openTool(intent)
    }
    ToolCard {
        Text(stringResource(R.string.tt_paste), style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(editor.input, editor::edit, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.tt_example)) }, minLines = 2, maxLines = 4,
            trailingIcon = if (editor.input.isEmpty()) null else ({
                IconButton(onClick = { editor.edit("") }) { Icon(Icons.Outlined.Close, stringResource(R.string.tt_clear)) }
            }))
        if (editor.input.isEmpty()) {
            TextButton(onClick = {
                val text = runCatching {
                    context.getSystemService(android.content.ClipboardManager::class.java)
                        ?.primaryClip?.getItemAt(0)?.text?.take(4096)?.toString()
                }.getOrNull()
                val parsed = text?.let(TikTokLinks::parse)
                if (parsed != null) editor.edit(parsed.url)
                else Toast.makeText(context, R.string.tt_invalid, Toast.LENGTH_SHORT).show()
            }) {
                Icon(Icons.Outlined.ContentPaste, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(android.R.string.paste))
            }
        }
        Hint(if (editor.input.isNotBlank() && post == null) R.string.tt_invalid else R.string.tt_privacy)
    }
    if (post == null) {
        Spacer(Modifier.height(12.dp))
        Hint(R.string.tt_share_hint)
        return
    }
    SectionLabel(stringResource(if (post.kind == Kind.SHORT) R.string.tt_short else R.string.tt_clean))
    ToolCard {
        Text(post.url, style = MaterialTheme.typography.bodyMedium)
        post.id?.let { LabelValueRow(stringResource(if (post.kind == Kind.VIDEO) R.string.tt_video_id else R.string.tt_photo_id), it) }
        if (post.kind == Kind.SHORT || post.kind == Kind.VIDEO) {
            PrimaryTool(if (post.kind == Kind.SHORT) R.string.tt_expand else R.string.tt_check_video,
                editor.busy) { editor.lookup(scope, post) }
        }
        if (editor.notice != 0) Text(stringResource(editor.notice), style = MaterialTheme.typography.bodyMedium)
    }
    SectionLabel(app?.takeIf { it.enabled }?.label ?: "TikTok")
    ToolAction(Icons.Outlined.PlayArrow, R.string.tt_visit) { view(post.url) }
    if (post.kind != Kind.PROFILE) post.profile?.let { url ->
        ToolAction(Icons.Outlined.PersonOutline, R.string.tt_profile) { view(url) }
    }
    ToolAction(Icons.Outlined.ContentCopy, R.string.tt_copy) { context.copyTool(post.url) }
    post.id?.let { ToolAction(Icons.Outlined.Tag, R.string.tt_copy_id) { context.copyTool(it) } }
    ToolAction(Icons.Outlined.Share, R.string.tt_share) {
        context.openTool(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, post.url)
        }, null))
    }
}
