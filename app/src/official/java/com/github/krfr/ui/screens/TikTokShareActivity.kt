package com.github.krfr.ui.screens

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.github.krfr.R
import com.github.krfr.data.LanguageManager
import com.github.krfr.data.SettingsStore
import com.github.krfr.ui.theme.KrfrTheme

/** Text-only share target. External intents cannot authorize device actions or trigger a request. */
class TikTokShareActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(LanguageManager.applyLocale(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val post = sharedPost(intent)
        if (post == null) {
            android.widget.Toast.makeText(this, R.string.tt_invalid, android.widget.Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        enableEdgeToEdge()
        val theme = SettingsStore.readThemeMode(this)
        val style = SettingsStore.readThemeStyle(this)
        val ui = SettingsStore.readUiStyle(this)
        setContent {
            KrfrTheme(theme, style, ui) {
                val editor = remember { LinkEditor().apply { edit(post.url) } }
                val scope = rememberCoroutineScope()
                Surface(contentColor = MaterialTheme.colorScheme.onSurface, color = MaterialTheme.colorScheme.surface.copy(alpha = 1f)) {
                    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 18.dp)
                        .verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { finish() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back_cd))
                            }
                            Text(stringResource(R.string.tt_share_label), style = MaterialTheme.typography.titleLarge)
                        }
                        LinkPanel(editor, null, scope)
                    }
                }
            }
        }
    }
}

internal fun sharedPost(intent: Intent): Post? = runCatching {
    if (intent.action != Intent.ACTION_SEND || intent.type != "text/plain") return null
    val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT) ?: return null
    TikTokLinks.parse(text.take(4096).toString())
}.getOrNull()
