package com.github.krfr.manager

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.github.krfr.MainActivity
import com.github.krfr.R
import com.github.krfr.data.LanguageManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.FutureTask

internal enum class PairStage(val text: Int, val busy: Boolean = false) {
    REUSE(R.string.wifi_reuse), NOT_FOUND(R.string.wifi_not_found),
    IDLE(R.string.wifi_intro), SEARCH(R.string.wifi_search), FOUND(R.string.wifi_found),
    PAIRING(R.string.wifi_pairing, true), PAIRED(R.string.wifi_paired), CONNECTING(R.string.wifi_connecting, true),
    PORT_ERROR(R.string.wifi_port_error), TLS_ERROR(R.string.wifi_tls_error),
    IDENTITY_ERROR(R.string.wifi_identity_error), TIMEOUT(R.string.wifi_timeout),
    BAD_CODE(R.string.wifi_bad_code), PAIR_ERROR(R.string.wifi_pair_error), CONNECT_ERROR(R.string.wifi_connect_error),
    EXPIRED(R.string.wifi_expired), START_ERROR(R.string.wifi_start_error)
}

internal data class PairState(val stage: PairStage = PairStage.IDLE, val searching: Boolean = false,
                              val pairPort: Int? = null, val connectPort: Int? = null,
                              val reconnecting: Boolean = false)

class WirelessService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private val strings by lazy { LanguageManager.applyLocale(this) }
    private var discovery: AdbDiscovery? = null
    private var task: FutureTask<Unit>? = null
    private var attempts = ReconnectAttempts()
    private var token = 0
    private val state get() = mutable.value
    // Stay within the short service budget even if ports change during a slow handshake.
    private val deadline = Runnable { finish(PairStage.EXPIRED) }
    private val expired = Runnable {
        finish(when (state.stage) {
            PairStage.REUSE -> PairStage.NOT_FOUND
            PairStage.CONNECT_ERROR, PairStage.IDENTITY_ERROR -> state.stage
            else -> PairStage.EXPIRED
        })
    }
    private val stalled = Runnable { finish(if (state.stage == PairStage.PAIRING) PairStage.TIMEOUT else PairStage.CONNECT_ERROR) }

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            START, RESUME -> {
                val reuse = intent.action == RESUME
                val port = intent.getIntExtra(PORT, 0).takeIf { it in 1024..65535 }
                if (running === this) {
                    if (state.stage.busy) return START_NOT_STICKY
                    if (port != null) {
                        update(state.copy(reconnecting = true, pairPort = null))
                        connect(port)
                        return START_NOT_STICKY
                    }
                    if (reuse == state.reconnecting) return START_NOT_STICKY
                    release(PairStage.IDLE)
                }
                attempts = ReconnectAttempts()
                running = this
                token = java.security.SecureRandom().nextInt()
                val manager = getSystemService(NotificationManager::class.java)
                manager.createNotificationChannel(NotificationChannel(CHANNEL,
                    strings.getString(R.string.wifi_title), NotificationManager.IMPORTANCE_DEFAULT))
                mutable.value = PairState(if (reuse) PairStage.REUSE else PairStage.SEARCH,
                    searching = true, reconnecting = reuse)
                startForeground(ID, notification())
                main.postDelayed(deadline, 150_000)
                main.postDelayed(expired, if (reuse) 15_000L else 120_000L)
                discovery = AdbDiscovery(getSystemService(android.net.nsd.NsdManager::class.java), ::discovered)
                discovery?.start()
                if (port != null) connect(port)
            }
            STOP -> if (running === this) finish()
            REPLY -> if (running === this && !state.reconnecting && intent.getIntExtra(TOKEN, 0) == token && !state.stage.busy) {
                val port = state.pairPort
                val code = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(CODE)?.toString()?.trim().orEmpty()
                if (port != null && intent.getIntExtra(PORT, -1) == port) pair(port, code)
                else update(state.copy(stage = PairStage.PORT_ERROR))
            }
        }
        if (running !== this) stopSelf()
        return START_NOT_STICKY
    }

    private fun notification(): Notification {
        val open = PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_IMMUTABLE)
        val cancel = PendingIntent.getService(this, 2, Intent(this, WirelessService::class.java)
            .setAction(STOP), PendingIntent.FLAG_IMMUTABLE)
        val body = strings.getString(state.stage.text)
        val builder = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_wireless)
            .setContentTitle(strings.getString(R.string.wifi_title))
            .setContentText(body).setStyle(Notification.BigTextStyle().bigText(body))
            .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(open)
            .setVisibility(Notification.VISIBILITY_SECRET)
        if (Build.VERSION.SDK_INT >= 31) builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        val port = state.pairPort
        if (port != null && !state.stage.busy && !state.reconnecting) {
            val target = Intent(this, WirelessService::class.java).setAction(REPLY)
                .putExtra(TOKEN, token).putExtra(PORT, port)
            val reply = PendingIntent.getService(this, port, target, PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0))
            val label = strings.getString(R.string.wifi_code)
            val action = Notification.Action.Builder(null, label, reply)
                .addRemoteInput(RemoteInput.Builder(CODE).setLabel(label).setAllowFreeFormInput(true).build())
            if (Build.VERSION.SDK_INT >= 31) action.setAuthenticationRequired(true)
            builder.addAction(action.build())
        }
        return builder.addAction(Notification.Action.Builder(null, strings.getString(android.R.string.cancel), cancel).build()).build()
    }

    private fun update(next: PairState) {
        if (running !== this) return
        mutable.value = next
        runCatching { getSystemService(NotificationManager::class.java).notify(ID, notification()) }
    }

    private fun discovered(pairing: Boolean, port: Int?) {
        if (running !== this) return
        if (pairing) {
            if (state.reconnecting) return
            val stage = when {
                state.stage.busy -> state.stage
                port != null -> PairStage.FOUND
                state.stage == PairStage.FOUND -> PairStage.SEARCH
                else -> state.stage
            }
            update(state.copy(pairPort = port, stage = stage))
        } else {
            update(state.copy(connectPort = port))
            tryDiscovered()
        }
    }

    private fun tryDiscovered() {
        if (state.reconnecting) attempts.next(state.connectPort, state.stage.busy)?.let(::connect)
    }

    private fun pair(port: Int, code: String) {
        if (state.stage.busy || port !in 1024..65535) return
        if (!WirelessPolicy.code(code)) return update(state.copy(stage = PairStage.BAD_CODE))
        if (port == state.connectPort) return update(state.copy(stage = PairStage.PORT_ERROR))
        if (state.reconnecting) return
        execute(PairStage.PAIRING, {
            check(LocalAdb(applicationContext).pair(LocalAdb.HOST, port, code))
        }) { result ->
            if (result.isSuccess) {
                prefs(this).edit().putBoolean("paired_v2", true).apply()
                attempts = ReconnectAttempts()
                update(state.copy(stage = PairStage.PAIRED, pairPort = null, reconnecting = true))
                tryDiscovered()
            } else {
                val error = checkNotNull(result.exceptionOrNull())
                val stage = when (PairFailure.from(error)) {
                    PairFailure.PORT -> PairStage.PORT_ERROR
                    PairFailure.TLS -> PairStage.TLS_ERROR
                    PairFailure.IDENTITY -> PairStage.IDENTITY_ERROR
                    PairFailure.TIMEOUT -> PairStage.TIMEOUT
                    PairFailure.PROTOCOL -> PairStage.PAIR_ERROR
                }
                // Never record the RemoteInput value, exception message or key material.
                LogStore.w("Wireless pairing $stage (${error.javaClass.simpleName})")
                update(state.copy(stage = stage))
            }
        }
    }

    private fun connect(port: Int) {
        if (state.stage.busy || port !in 1024..65535) return
        attempts.manual(port)
        main.removeCallbacks(expired)
        execute(PairStage.CONNECTING, { WirelessSession.open(applicationContext, port) }) { result ->
            result.onSuccess {
                prefs(this).edit().putBoolean("paired_v2", true).apply()
                if (ShizukuHelper.hasPermission()) Thread { it.close() }.start() else WirelessLink.install(it)
                finish()
            }.onFailure { error ->
                LogStore.w("Wireless connection failed (${error.javaClass.simpleName})")
                val identityError = PairFailure.from(error) == PairFailure.IDENTITY
                update(state.copy(stage = if (identityError) PairStage.IDENTITY_ERROR else PairStage.CONNECT_ERROR))
                main.postDelayed(expired, 15_000)
                // A new endpoint may have arrived while the previous one was connecting.
                if (!identityError) tryDiscovered()
            }
        }
    }

    private fun <T> execute(stage: PairStage, block: () -> T, complete: (Result<T>) -> Unit) {
        update(state.copy(stage = stage))
        main.postDelayed(stalled, 25_000)
        val sessionToken = token
        task = FutureTask<Unit> {
            val result = runCatching(block)
            main.post {
                if (running !== this || token != sessionToken) {
                    (result.getOrNull() as? WirelessSession)?.let { Thread { it.close() }.start() }
                } else {
                    main.removeCallbacks(stalled)
                    task = null
                    complete(result)
                }
            }
            Unit
        }.also { Thread(it, "krfr-local-adb").apply { isDaemon = true }.start() }
    }

    private fun release(stage: PairStage) {
        if (running !== this) return
        running = null
        main.removeCallbacks(deadline)
        main.removeCallbacks(expired)
        main.removeCallbacks(stalled)
        discovery?.stop()
        task?.cancel(true)
        mutable.value = PairState(stage)
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun finish(stage: PairStage = PairStage.IDLE) {
        release(stage)
        stopSelf()
    }

    override fun onDestroy() {
        release(PairStage.IDLE)
        super.onDestroy()
    }

    internal companion object {
        private const val ID = 104
        private const val CHANNEL = "krfr_local_pairing"
        private const val RESUME = "krfr.resume"
        private const val START = "krfr.start"
        private const val STOP = "krfr.cancel"
        private const val REPLY = "krfr.reply"
        private const val TOKEN = "session"
        private const val PORT = "port"
        private const val CODE = "code"
        private val mutable = MutableStateFlow(PairState())
        val progress = mutable.asStateFlow()
        private var running: WirelessService? = null
        fun prefs(context: Context) = context.getSharedPreferences("krfr_access", Context.MODE_PRIVATE)
        fun paired(context: Context) = prefs(context).getBoolean("paired_v2", false) && WirelessIdentity.hasFile(context)

        fun resumePaired(context: Context) {
            if (WirelessLink.connected.value || ShizukuHelper.hasPermission()) return
            if (WirelessPolicy.resume(prefs(context).getBoolean("paired_v2", false), WirelessIdentity.hasFile(context),
                    WirelessLink.pausedByUser, progress.value.searching)) start(context, reuse = true)
        }

        fun start(context: Context, reuse: Boolean = false, port: Int? = null) {
            WirelessLink.allowReconnect()
            val intent = Intent(context, WirelessService::class.java).setAction(if (reuse) RESUME else START)
            if (port != null) intent.putExtra(PORT, port)
            runCatching { context.startForegroundService(intent) }
                .onFailure { mutable.value = PairState(PairStage.START_ERROR) }
        }
        fun stop() { running?.finish() }
        fun submit(port: Int, code: String) { running?.pair(port, code) }
    }
}
