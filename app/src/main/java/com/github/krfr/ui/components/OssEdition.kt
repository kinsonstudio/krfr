package com.github.krfr.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.github.krfr.R
import com.github.krfr.ui.glass.GlassSurface
import com.github.krfr.ui.theme.KrfrCardShape
import com.github.krfr.ui.theme.KrfrPill
import com.github.krfr.ui.theme.uiBottomInset

const val OFFICIAL_SITE_URL = "https://taiai.asia/krfr.html"
const val OFFICIAL_RELEASE_URL = "https://github.com/kinsonstudio/krfr/releases/latest"

/** 开源版里被裁掉的功能，统一用这个占位页提示去下载官方版 */
@Composable
fun OssOnlyScreen(
    title: String,
    subtitle: String,
    logoText: String
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = uiBottomInset(96.dp, 24.dp))
    ) {
        PageHeader(title = title, subtitle = subtitle, logoText = logoText)
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = KrfrCardShape,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    stringResource(R.string.oss_only_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    stringResource(R.string.oss_only_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(OFFICIAL_SITE_URL))) },
                    shape = KrfrPill
                ) {
                    Text(stringResource(R.string.oss_only_cta))
                }
                TextButton(
                    onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(OFFICIAL_RELEASE_URL))) }
                ) {
                    Text("GitHub Releases")
                }
            }
        }
    }
}

/** 开源版启动提示：说明这是自行打包的阉割版，并给出官方版入口 */
@Composable
fun OssNoticeDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(R.string.oss_notice_title),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                stringResource(R.string.oss_notice_body),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            TextButton(onClick = {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(OFFICIAL_SITE_URL)))
                onDismiss()
            }) {
                Text(stringResource(R.string.oss_notice_official), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(OFFICIAL_RELEASE_URL)))
                    onDismiss()
                }) {
                    Text(stringResource(R.string.oss_notice_github))
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.oss_notice_continue))
                }
            }
        }
    )
}
