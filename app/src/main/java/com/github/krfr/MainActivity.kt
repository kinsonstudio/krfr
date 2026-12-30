package com.github.krfr

import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Build
import androidx.compose.runtime.collectAsState
import com.github.krfr.manager.AccessRoute
import com.github.krfr.manager.WirelessLink
import com.github.krfr.manager.WirelessPolicy
import com.github.krfr.manager.WirelessService
import com.github.krfr.ui.screens.WirelessScreen
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.github.krfr.data.LanguageManager
import com.github.krfr.data.SettingsStore
import com.github.krfr.manager.CarrierConfigManager
import com.github.krfr.manager.LogStore
import com.github.krfr.manager.OperationState
import com.github.krfr.manager.ShizukuHelper
import com.github.krfr.ui.MainScaffold
import com.github.krfr.ui.components.OssNoticeDialog
import com.github.krfr.ui.screens.AboutScreen
import com.github.krfr.ui.screens.FirstRunTour
import com.github.krfr.ui.screens.LanguageSetupScreen
import com.github.krfr.ui.screens.ShizukuBlockReason
import com.github.krfr.ui.screens.ShizukuNotReadyScreen
import com.github.krfr.ui.screens.resolveShizukuBlockReason
import com.github.krfr.ui.theme.KrfrTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.github.krfr.ui.theme.isDarkSurface
import com.github.krfr.ui.theme.ThemeTransition
import com.github.krfr.ui.glass.GlassScene
import com.github.krfr.ui.theme.ThemeMode
import com.github.krfr.ui.theme.ThemeStyle
import com.github.krfr.ui.theme.UiStyle
import org.lsposed.hiddenapibypass.HiddenApiBypass
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {
    private var route by mutableStateOf(AccessRoute.SHIZUKU)
    private val accessPrefs by lazy { WirelessService.prefs(this) }
    private var wirelessChosen = false
    private var resumeCount by mutableStateOf(0)
    private var shizukuBlockReason by mutableStateOf(ShizukuBlockReason.SERVICE_NOT_RUNNING)
    private var showAbout by mutableStateOf(false)
    private var themeMode by mutableStateOf(ThemeMode.SYSTEM)
    private var themeStyle by mutableStateOf(ThemeStyle.PAPER_GREEN)
    private var uiStyle by mutableStateOf(UiStyle.LIQUID_GLASS)
    /** 语言切换：先淡出再 recreate，避免整屏硬切 */
    private var pendingLang by mutableStateOf<String?>(null)
    private var showOssNotice by mutableStateOf(false)
    private var backgroundPath by mutableStateOf<String?>(null)
    private var appLang by mutableStateOf<String?>(null)
    private var autoPermissionRequestAttempted = false
    private var syncTriggered = false

    private val permissionListener =
        Shizuku.OnRequestPermissionResultListener { _, grantResult ->
            runOnUiThread {
                val denied = grantResult != PackageManager.PERMISSION_GRANTED
                accessPrefs.edit().putBoolean("declined", denied).apply()
                wirelessChosen = denied
                updateShizukuStatus()
                if (grantResult != PackageManager.PERMISSION_GRANTED) {
                    Toast.makeText(this, getString(R.string.shizuku_permission_denied), Toast.LENGTH_LONG).show()
                } else {
                    triggerSyncWhenReady()
                }
            }
        }

    private val binderListener = Shizuku.OnBinderReceivedListener {
        runOnUiThread {
            updateShizukuStatus()
            requestShizukuPermissionAutomatically()
            triggerSyncWhenReady()
        }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        runOnUiThread { updateShizukuStatus() }
    }

    /** 首启语言向导：应用当前语言（未选时为英文默认）渲染 */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LanguageManager.applyLocale(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // A configuration change must not release the lock of an in-flight batch.

        HiddenApiBypass.addHiddenApiExemptions("L")
        HiddenApiBypass.addHiddenApiExemptions("I")

        wirelessChosen = savedInstanceState?.getBoolean("wirelessChosen") == true || WirelessService.progress.value.searching
        themeMode = SettingsStore.readThemeMode(this)
        themeStyle = if (BuildConfig.OSS) ThemeStyle.PAPER_GREEN else SettingsStore.readThemeStyle(this)
        // 开源版：界面固定为原生风格（不提供液态玻璃），并提示前往官方版
        uiStyle = if (BuildConfig.OSS) UiStyle.NATIVE else SettingsStore.readUiStyle(this)
        showOssNotice = BuildConfig.OSS
        backgroundPath = if (BuildConfig.OSS) null else SettingsStore.readBackgroundPath(this)
        appLang = LanguageManager.readLanguage(this)
        LanguageManager.initApp(this)
        LogStore.restore(applicationContext)

        runCatching {
            Shizuku.addRequestPermissionResultListener(permissionListener)
            Shizuku.addBinderReceivedListener(binderListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
        }

        updateShizukuStatus()
        requestShizukuPermissionAutomatically()
        triggerSyncWhenReady()

        val tourPrefs = getSharedPreferences("krfr_settings", Context.MODE_PRIVATE)
        setContent {
            val connected by WirelessLink.connected.collectAsState()
            // Trigger once on foreground entry or loss of a live session, never on search timeout.
            LaunchedEffect(route, resumeCount) {
                if (route == AccessRoute.WIRELESS && lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                    WirelessService.resumePaired(this@MainActivity)
                }
            }
            LaunchedEffect(connected) {
                updateShizukuStatus()
                if (connected) triggerSyncWhenReady()
            }
            var showTour by remember { mutableStateOf(!tourPrefs.getBoolean("tour_seen_221", false)) }
            KrfrTheme(themeMode = themeMode, themeStyle = themeStyle, uiStyle = uiStyle) {
                val darkSurface = isDarkSurface()
                val contentAlpha = remember { Animatable(0.25f) }
                LaunchedEffect(Unit) {
                    contentAlpha.animateTo(1f, tween(240))
                }
                LaunchedEffect(pendingLang) {
                    val lang = pendingLang ?: return@LaunchedEffect
                    contentAlpha.animateTo(0f, tween(170))
                    LanguageManager.writeLanguage(this@MainActivity, lang)
                    recreate()
                }
                ThemeTransition(
                    themeKey = "$themeMode|$themeStyle|$uiStyle|$darkSurface",
                    dark = darkSurface
                ) {
                Box(modifier = Modifier.graphicsLayer { alpha = contentAlpha.value }) {
                if (showAbout || route != AccessRoute.READY || appLang == null) {
                    // 独立页面：铺一层可被玻璃采样的场景背景
                    GlassScene(
                        style = themeStyle,
                        dark = darkSurface,
                        backgroundPath = backgroundPath
                    ) {
                        when {
                            showAbout -> AboutScreen(onBack = { showAbout = false })
                            route == AccessRoute.WIRELESS -> WirelessScreen(
                                canSwitch = shizukuBlockReason != ShizukuBlockReason.NOT_INSTALLED,
                                onSwitch = {
                                    WirelessService.stop()
                                    wirelessChosen = false
                                    accessPrefs.edit().remove("declined").apply()
                                    updateShizukuStatus()
                                    requestShizukuPermissionAutomatically()
                                }
                            )
                            route == AccessRoute.SHIZUKU -> ShizukuNotReadyScreen(
                                onWireless = {
                                    wirelessChosen = true
                                    updateShizukuStatus()
                                },
                                reason = shizukuBlockReason,
                                onRequestPermission = { requestShizukuPermission() }
                            )
                            else -> LanguageSetupScreen(
                                initialLang = LanguageManager.systemDefaultLang(this@MainActivity),
                                onSelected = { lang -> pendingLang = lang }
                            )
                        }
                    }
                } else if (showTour) {
                    FirstRunTour {
                        tourPrefs.edit().putBoolean("tour_seen_221", true).apply()
                        showTour = false
                    }
                } else {
                    MainScaffold(
                        themeMode = themeMode,
                        onThemeModeChange = { mode ->
                            themeMode = mode
                            SettingsStore.writeThemeMode(this@MainActivity, mode)
                        },
                        themeStyle = themeStyle,
                        onThemeStyleChange = { style ->
                            themeStyle = style
                            SettingsStore.writeThemeStyle(this@MainActivity, style)
                        },
                        uiStyle = uiStyle,
                        onUiStyleChange = { style ->
                            uiStyle = style
                            SettingsStore.writeUiStyle(this@MainActivity, style)
                        },
                        backgroundPath = backgroundPath,
                        onBackgroundPathChange = { path ->
                            backgroundPath = path
                            SettingsStore.writeBackgroundPath(this@MainActivity, path)
                        },
                        appLang = appLang,
                        onLangChange = { lang -> pendingLang = lang },
                        onShowAbout = { showAbout = true }
                    )
                }
                }
                }
                if (showOssNotice) {
                    OssNoticeDialog(onDismiss = { showOssNotice = false })
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeCount++
        updateShizukuStatus()
        triggerSyncWhenReady()
    }

    private fun requestShizukuPermission() {
        if (!ShizukuHelper.isBinderAvailable()) {
            Toast.makeText(this, getString(R.string.start_shizuku_first), Toast.LENGTH_LONG).show()
            updateShizukuStatus()
            return
        }
        ShizukuHelper.requestPermissionIfNeeded()
        updateShizukuStatus()
    }

    private fun requestShizukuPermissionAutomatically() {
        if (autoPermissionRequestAttempted || route != AccessRoute.SHIZUKU || ShizukuHelper.hasPermission()) return
        if (ShizukuHelper.isBinderAvailable()) {
            autoPermissionRequestAttempted = true
            ShizukuHelper.requestPermissionIfNeeded()
        }
    }

    private fun updateShizukuStatus() {
        val granted = ShizukuHelper.hasPermission()
        if (granted) {
            wirelessChosen = false
            WirelessService.stop()
            if (!WirelessLink.root.value) WirelessLink.disconnect()
            if (accessPrefs.contains("declined")) accessPrefs.edit().remove("declined").apply()
        } else {
            shizukuBlockReason = resolveShizukuBlockReason(this)
        }
        route = WirelessPolicy.route(Build.VERSION.SDK_INT,
            shizukuBlockReason != ShizukuBlockReason.NOT_INSTALLED, granted, WirelessLink.connected.value,
            accessPrefs.getBoolean("declined", false), wirelessChosen)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("wirelessChosen", wirelessChosen)
        super.onSaveInstanceState(outState)
    }

    /** 系统服务连上后：本次开机首次连接时恢复已保存的覆盖。 */
    private fun triggerSyncWhenReady() {
        if (route != AccessRoute.READY || syncTriggered) {
            return
        }
        syncTriggered = true
        Thread({
            runCatching {
                CarrierConfigManager.ensureClearedAfterReboot(applicationContext)
            }.onFailure {
                syncTriggered = false
            }
        }, "KrfrBootClear").start()
    }

    override fun onDestroy() {
        runCatching {
            Shizuku.removeRequestPermissionResultListener(permissionListener)
            Shizuku.removeBinderReceivedListener(binderListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
        }
        super.onDestroy()
    }
}
