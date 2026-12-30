package com.github.krfr.manager
import com.github.krfr.R

// 无线调试的还原备用路径仅允许同进程、无重启的操作。

import android.content.Context
import android.os.IBinder
import android.os.PersistableBundle
import android.provider.Settings
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import android.telephony.CarrierConfigManager as AndroidCarrierConfigManager
import com.github.krfr.data.LanguageManager
import com.github.krfr.model.SimCardInfo
import org.lsposed.hiddenapibypass.HiddenApiBypass
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuBinderWrapper
import java.io.InputStream

object CarrierConfigManager {
    private const val PREFS_SESSION = "krfr_session"
    private const val KEY_CLEARED_BOOT_COUNT = "cleared_boot_count"

    /** 本进程内对「无覆盖却有角标」再强清一次即可，避免每次刷新都阻塞。 */
    @Volatile
    private var orphanScrubDone = false


    private data class TimedSnapshot(val value: Any?, val at: Long)

    @Volatile
    private var isubSnapshotCache: TimedSnapshot? = null

    @Volatile
    private var currentConfigsCache: TimedSnapshot? = null

    private val READ_CACHE_TTL_MS = 3_000L

    internal fun invalidateReadCaches() {
        isubSnapshotCache = null
        currentConfigsCache = null
    }

    init {
        HiddenApiBypass.addHiddenApiExemptions("L")
        HiddenApiBypass.addHiddenApiExemptions("I")
    }

    fun getSimCards(context: Context, forceRefresh: Boolean = false): List<SimCardInfo> {
        if (forceRefresh) invalidateReadCaches()
        val startedAt = System.currentTimeMillis()
        // 注意：不在这里把 dumpsys 快照写进 prefs（rememberLiveOverrides）。
        // 还原后 dumpsys 短暂残留旧值会被误记，开机回写会让已还原的覆盖“复活”。
        runCatching { ensureClearedAfterReboot(context) }
            .onFailure { LogStore.w(LogTexts.t("boot_write_failed", it.message.orEmpty())) }
        runCatching { scrubOrphanBadges(context) }
            .onFailure { LogStore.w(LogTexts.t("badge_clear_failed", it.message.orEmpty())) }

        val isubSnapshot = getIsubSnapshotByDumpsys(context)
        val configsByPhoneId = getCurrentConfigsByDumpsys()
        val simCards = mutableListOf<SimCardInfo>()

        for (slotIndex in 0..1) {
            val slot = slotIndex + 1
            val subId = isubSnapshot?.slotToSubId?.get(slotIndex)
                ?: getSubIdForSlotViaApi(context, slotIndex)
                ?: continue
            // 覆盖状态以 dumpsys 的 mOverrideConfigs（CarrierConfigService 真实覆盖表）为准：
            // 还原后 ICarrierConfigLoader.getConfigForSubId 的合并缓存可能残留旧值（需 notify 刷新），
            // dumpsys 才是系统真实状态；loader / public API 仅在 dumpsys 拿不到时兜底。
            var configSource = "dumpsys"
            val rawConfig = when {
                configsByPhoneId.containsKey(slotIndex) -> configsByPhoneId[slotIndex] ?: emptyMap()
                else -> {
                    getCurrentConfigByLoader(context, subId)?.let {
                        configSource = "loader"
                        it
                    } ?: runCatching { getCurrentConfigByPublicApi(context, subId) }.getOrNull()?.let {
                        configSource = "api"
                        it
                    } ?: emptyMap()
                }
            }
            // 关键：loader 在还原后可能返回含"国家码=空"键的合并配置，视为无覆盖
            // The merged bundle can contain a factory override (e.g. T-Mobile on AVD).
            val saved = context.getSharedPreferences(PREFS_SESSION, Context.MODE_PRIVATE)
            val config = if (configSource == "dumpsys") normalizeCoverage(rawConfig)
                else CarrierReadback.merged(rawConfig, saved.getString("sub_${subId}_name", null))
            val carrierName = getCarrierNameBySubId(
                context,
                subId,
                slotIndex,
                config,
                isubSnapshot
            )
            if (config.isNotEmpty()) {
                LogStore.i(LogTexts.t("sim_override_state", slot, subId, configSource, config))
            }
            val target = savedTarget(saved, subId)
            // 2.2.0 could leave an obsolete saved target after a successful reset.
            // Only adopt an older target when the explicit override still matches it.
            val previousInstall = !saved.contains("repair_$subId")
            val eligibleTarget = if (previousInstall && target != config) emptyMap() else target
            val names = (config["运营商名称"] ?: target["运营商名称"])?.let {
                runCatching { readNames(context, subId) }.getOrNull()
            }
            val iso = runCatching { context.getSystemService(TelephonyManager::class.java)
                ?.createForSubscriptionId(subId)?.simCountryIso?.ifBlank { null } }.getOrNull()
            simCards.add(SimCardInfo(slot, subId, carrierName, config,
                names?.carrier, names?.display, names?.spn, iso, eligibleTarget,
                configSource == "dumpsys", saved.getBoolean("repair_$subId", true)))
        }

        LogStore.i(LogTexts.t("sim_read_done", System.currentTimeMillis() - startedAt, simCards.size))
        return simCards
    }

    private fun normalizeCoverage(config: Map<String, String>) = CarrierReadback.normalize(config)

    /**
     * 每次开机后首次把已保存的卡1/卡2覆盖写回去（不清空）。
     * 同一开机周期内不重复全量回写，避免打断当前会话刚保存的设置。
     */
    @Synchronized
    fun ensureClearedAfterReboot(context: Context): Boolean {
        if (!DeviceAccess.ready()) {
            return false
        }
        val bootCount = Settings.Global.getInt(
            context.contentResolver,
            Settings.Global.BOOT_COUNT,
            -1
        )
        val prefs = context.getSharedPreferences(PREFS_SESSION, Context.MODE_PRIVATE)
        val lastCleared = prefs.getInt(KEY_CLEARED_BOOT_COUNT, -2)
        if (bootCount == lastCleared) {
            return false
        }
        if (!reapplySavedOverrides(context, prefs)) return false
        prefs.edit().putInt(KEY_CLEARED_BOOT_COUNT, bootCount).apply()
        orphanScrubDone = true
        return true
    }

    /**
     * 对全部 SIM 执行还原。依次处理，避免并发切换进程的 shell 身份，每张卡只走一遍完整流程
     * （resetCarrierConfig 内部已含覆盖清除 + SPN 同步 + 生效确认），
     * 不再叠加第二/第三段重复的阻塞同步，避免还原卡几十秒。
     */
    fun restoreAllToUnset(context: Context): CarrierConfigOperationResult {
        if (!DeviceAccess.ready()) {
            throw IllegalStateException("Shizuku 或无线调试未连接")
        }
        val startedAt = System.currentTimeMillis()
        invalidateReadCaches()
        val slots = getIsubSnapshotByDumpsys(context)?.slotToSubId.orEmpty()
        val active = (0..1).mapNotNull { slots[it] ?: getSubIdForSlotViaApi(context, it) }.distinct()
        check(active.isNotEmpty()) { LanguageManager.applyLocale(context).getString(R.string.no_sim) }
        val warnings = linkedSetOf<String>()
        val failures = mutableListOf<String>()
        var denied: WirelessResetDenied? = null
        for (subId in active) {
            if (OperationState.wasCancelled() || Thread.currentThread().isInterrupted) throw InterruptedException()
            runCatching {
                val result = resetCarrierConfig(context, subId)
                warnings += result.warnings
            }.onFailure {
                if (it is InterruptedException) throw it
                val slot = slots.entries.firstOrNull { entry -> entry.value == subId }?.key
                val which = if (slot != null) "SIM ${slot + 1}" else "subId $subId"
                failures += "$which · ${it.message ?: it.javaClass.simpleName}"
                if (it is WirelessResetDenied) denied = it
                LogStore.e("subId=$subId · " + LogTexts.t("reset_failed", it.message.orEmpty()))
            }
        }
        invalidateReadCaches()
        if (failures.isNotEmpty()) {
            denied?.let { throw it }
            throw IllegalStateException(failures.joinToString("\n"))
        }
        if (warnings.isEmpty()) LogStore.i(LogTexts.t("reset_all_done", System.currentTimeMillis() - startedAt, active.size))
        return CarrierConfigOperationResult(warnings.toList())
    }

    private fun slotIndexForSubId(context: Context, subId: Int): Int? {
        for (slotIndex in 0..1) {
            if (getSubIdForSlotViaApi(context, slotIndex) == subId) {
                return slotIndex
            }
        }
        return getIsubSnapshotByDumpsys(context)?.slotToSubId?.entries
            ?.firstOrNull { it.value == subId }
            ?.key
    }

    private fun savedTarget(prefs: android.content.SharedPreferences, id: Int): Map<String, String> {
        if (!prefs.getBoolean("sub_${id}_set", false)) return emptyMap()
        return CarrierReadback.normalize(mapOf(
            "国家码" to prefs.getString("sub_${id}_cc", "").orEmpty(),
            "运营商名称" to prefs.getString("sub_${id}_name", "").orEmpty()))
    }

    // Invoked only by the foreground configuration / presets pages after the modem settles.
    // Serialise with explicit writes and re-check the live subscription and target under the lock.
    @Synchronized
    internal fun repairIfNeeded(context: Context, candidate: SimCardInfo): Boolean {
        if (!Coverage.eligible(candidate) || !DeviceAccess.ready()) return false
        val id = candidate.subId
        val prefs = context.getSharedPreferences(PREFS_SESSION, Context.MODE_PRIVATE)
        if (!prefs.getBoolean("repair_$id", true) || savedTarget(prefs, id) != candidate.savedTarget) return false
        val live = getSimCards(context, forceRefresh = true).singleOrNull {
            it.subId == id && it.slot == candidate.slot && it.savedTarget == candidate.savedTarget
        } ?: return false
        if (!Coverage.eligible(live) || OperationState.wasCancelled()) return false
        // Only a confirmed setCarrierConfig(retry = true) consumes the saved retry.
        val goal = live.savedTarget
        LogStore.i("SIM ${live.slot} · ${Coverage.score(live)}/100 · retry")
        setCarrierConfig(context, id, goal["国家码"], goal["运营商名称"], retry = true)
        return true
    }

    @Synchronized
    internal fun autoCover(context: Context, selected: SimCardInfo, target: AutoTarget): SimCardInfo {
        check(!com.github.krfr.BuildConfig.OSS)
        ensureDeviceAccess()
        val id = selected.subId
        val prefs = context.getSharedPreferences(PREFS_SESSION, Context.MODE_PRIVATE)
        fun active() {
            if (OperationState.wasCancelled() || Thread.currentThread().isInterrupted)
                throw InterruptedException()
            ensureDeviceAccess()
        }
        val before = SubscriptionLabel.read(id)
        val result = maximizeCoverage(selected, target, read = {
            active()
            getSimCards(context, forceRefresh = true).singleOrNull { it.subId == id }
        }) { step, card ->
            active()
            invalidateReadCaches()
            check(getPhoneIdForSubId(context, id) == selected.slot - 1) { "SIM changed" }
            LogStore.i("SIM ${card.slot} · $step · ${target.score(card)}/100")
            if (step == CoverageStep.CONFIG) {
                setCarrierConfig(context, id, target.country.lowercase(), target.name, retry = true)
            } else {
                try {
                    when (step) {
                        CoverageStep.REGION -> SubscriptionHiddenApi.notifyConfigChangedForSubId(id)
                        CoverageStep.BRAND -> SubscriptionHiddenApi.refreshBrand(context, id, target.name)
                        CoverageStep.LABEL -> SubscriptionLabel.reconcile(context, id, before,
                            target.name, explicit = true)
                        else -> Unit
                    }
                } catch (e: InterruptedException) {
                    throw e
                } catch (e: Exception) {
                    LogStore.w("SIM ${card.slot} · $step · ${e.message}")
                }
                active()
                Thread.sleep(if (step == CoverageStep.LABEL) 180L else 650L)
            }
        }
        if (result.savedTarget == target.fields) prefs.edit().putBoolean("repair_$id", false).apply()
        LogStore.i("SIM ${result.slot} · auto · ${target.score(result)}/100 · table=${result.confirmedTable}")
        return result
    }

    private fun rememberSavedOverride(
        context: Context,
        subId: Int,
        countryCode: String?,
        carrierName: String?,
        retry: Boolean
    ) {
        val slot = slotIndexForSubId(context, subId)
        val edit = context.getSharedPreferences(PREFS_SESSION, Context.MODE_PRIVATE).edit()
            .remove("reset_cc_$subId").remove("reset_name_$subId")
            .putBoolean("sub_${subId}_set", true)
            .putBoolean("repair_$subId", !retry)
            .putInt("applied_$subId", Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1))
            .putString("sub_${subId}_cc", countryCode.orEmpty())
            .putString("sub_${subId}_name", carrierName.orEmpty())
        if (slot != null) edit.remove("slot_${slot}_set")
        edit.apply()
    }

    private fun clearSavedOverride(context: Context, subId: Int, target: Map<String, String>) {
        val slot = slotIndexForSubId(context, subId)
        val edit = context.getSharedPreferences(PREFS_SESSION, Context.MODE_PRIVATE).edit()
            .putBoolean("repair_$subId", false)
            .putString("reset_cc_$subId", target["国家码"]).putString("reset_name_$subId", target["运营商名称"])
            .remove("sub_${subId}_set").remove("sub_${subId}_cc").remove("sub_${subId}_name")
        if (slot != null) edit.remove("slot_${slot}_set")
        edit.apply()
    }

    private fun reapplySavedOverrides(context: Context, prefs: android.content.SharedPreferences): Boolean {
        val mapping = getIsubSnapshotByDumpsys(context)?.slotToSubId.orEmpty()
        val pending = prefs.all.filter { (k, v) -> k.startsWith("sub_") && k.endsWith("_set") && v == true }
            .keys.toMutableSet()
        var complete = true
        for (slot in 0..1) {
            val subId = mapping[slot] ?: getSubIdForSlotViaApi(context, slot)
            if (subId == null) {
                if (prefs.getBoolean("slot_${slot}_set", false)) complete = false
                continue
            }
            // Never replay an explicit advanced operation during boot or a background refresh.
            if (AdvancedOverride.pending(context, subId)) {
                pending.remove("sub_${subId}_set")
                continue
            }
            val prefix = when {
                pending.remove("sub_${subId}_set") -> "sub_$subId"
                // Old versions saved by slot only. Adopt only if the live configuration still matches.
                prefs.getBoolean("slot_${slot}_set", false) -> {
                    val old = mapOf("国家码" to prefs.getString("slot_${slot}_cc", "").orEmpty(),
                        "运营商名称" to prefs.getString("slot_${slot}_name", "").orEmpty())
                    if (!CarrierReadback.matches(getCurrentConfigsByDumpsys()[slot], old)) {
                        LogStore.w("SIM ${slot + 1}: " + LanguageManager.applyLocale(context).getString(R.string.legacy_resave))
                        continue
                    }
                    "slot_$slot"
                }
                else -> continue
            }
            if (prefix.startsWith("sub_") && !prefs.contains("repair_$subId") &&
                !CarrierReadback.matches(getCurrentConfigsByDumpsys()[slot], savedTarget(prefs, subId))) {
                LogStore.w("SIM ${slot + 1}: " + LanguageManager.applyLocale(context).getString(R.string.legacy_resave))
                continue
            }
            val cc = prefs.getString("${prefix}_cc", null)?.takeIf { it.isNotBlank() }
            val name = prefs.getString("${prefix}_name", null)?.takeIf { it.isNotBlank() }
            if (cc == null && name == null || prefs.getInt("applied_$subId", -2) ==
                Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)) continue
            runCatching { setCarrierConfig(context, subId, cc, name) }
                .onFailure {
                    complete = false
                    LogStore.w(LogTexts.t("boot_write_failed", it.message.orEmpty()))
                }
        }
        return complete && pending.isEmpty()
    }

    /**
     * 无 CarrierConfig 覆盖时，再强清一次残留角标（本进程最多一次）。
     */
    fun scrubOrphanBadges(context: Context) {
        if (orphanScrubDone || !DeviceAccess.ready()) {
            return
        }
        val configsByPhoneId = getCurrentConfigsByDumpsys()
        var didClear = false
        for (slotIndex in 0..1) {
            val subId = getSubIdForSlotViaApi(context, slotIndex) ?: continue
            val config = configsByPhoneId[slotIndex]
                ?: getCurrentConfigByLoader(context, subId)
                ?: getCurrentConfigByPublicApi(context, subId) ?: continue
            if (config.isNotEmpty()) {
                continue
            }
            didClear = true
            runCatching {
                if (ShizukuHelper.hasPermission()) DelegatedCarrierConfigOverride.runWithShellPermission {
                    SubscriptionHiddenApi.syncAfterRestoreBlocking(context, subId)
                }
            }
            runCatching {
                SubscriptionHiddenApi.clearBrandThoroughly(context, subId)
            }
        }
        if (didClear) {
            orphanScrubDone = true
        }
    }

    private data class IsubSnapshot(
        val slotToSubId: Map<Int, Int>,
        val subIdToCarrierName: Map<Int, String>
    )

    private val LOGICAL_SLOT_PATTERN = Regex("""Logical SIM slot (\d+): subId=(\d+)""")

    private fun readNames(context: Context, subId: Int): SystemNames {
        val info = runCatching { SubscriptionHiddenApi.getActiveSubscriptionInfo(subId) as? android.telephony.SubscriptionInfo }.getOrNull()
            ?: runCatching { context.getSystemService(SubscriptionManager::class.java)
                ?.getActiveSubscriptionInfo(subId) }.getOrNull()
        val tm = context.getSystemService(TelephonyManager::class.java)?.createForSubscriptionId(subId)
        return SystemNames(info?.carrierName?.toString(), info?.displayName?.toString(),
            runCatching { tm?.simOperatorName }.getOrNull()?.ifBlank { null },
            runCatching { SubscriptionHiddenApi.readOperatorBrand(subId) }.getOrNull(),
            runCatching { tm?.networkOperatorName }.getOrNull())
    }

    private fun verifyNames(context: Context, subId: Int, target: String?, previous: String?,
                            before: SubscriptionLabel.Label?): CarrierConfigOperationResult {
        if (target == null && previous == null &&
            !context.getSharedPreferences("krfr_labels", Context.MODE_PRIVATE).contains("sub_$subId"))
            return CarrierConfigOperationResult()
        val label = runCatching { SubscriptionLabel.reconcile(context, subId, before, target) }
            .onFailure { LogStore.w("ISub subId=$subId: ${it.message}") }
        fun matches(read: SystemNames) = if (target != null) read.matches(target)
            else previous == null || read.cleared(previous)
        var names = readNames(context, subId)
        for (wait in listOf(200L, 400L, 750L)) {
            if (matches(names)) break
            Thread.sleep(wait)
            names = readNames(context, subId)
        }
        val marker = "${android.os.Build.MANUFACTURER} API ${android.os.Build.VERSION.SDK_INT} subId=$subId $names"
        if (label.isSuccess && matches(names)) {
            LogStore.i(marker)
            return CarrierConfigOperationResult()
        }
        LogStore.w(marker)
        return CarrierConfigOperationResult(listOf(LanguageManager.applyLocale(context)
            .getString(if (target == null) R.string.reset_unverified else R.string.name_unverified)))
    }

    private fun previousName(context: Context, subId: Int): String? =
        context.getSharedPreferences(PREFS_SESSION, Context.MODE_PRIVATE)
            .getString("sub_${subId}_name", null)?.takeIf { it.isNotBlank() }
            ?: getPhoneIdForSubId(context, subId)?.let { getCurrentConfigsByDumpsys()[it]?.get("运营商名称") }

    @Synchronized
    fun setCarrierConfig(
        context: Context,
        subId: Int,
        countryCode: String?,
        carrierName: String? = null,
        retry: Boolean = false
    ): CarrierConfigOperationResult {
        ensureDeviceAccess()
        invalidateReadCaches()
        require(!carrierName.isNullOrBlank() || countryCode?.length == 2)
        check(!AdvancedOverride.pending(context, subId) || retry &&
            savedTarget(context.getSharedPreferences(PREFS_SESSION, Context.MODE_PRIVATE), subId) ==
            CarrierReadback.normalize(mapOf("国家码" to countryCode.orEmpty(), "运营商名称" to carrierName.orEmpty()))) {
            LanguageManager.applyLocale(context).getString(R.string.adv_reset_first)
        }
        val previous = previousName(context, subId)
        val before = SubscriptionLabel.read(subId)
        LogStore.i(LogTexts.t("config_set", subId, countryCode ?: "-", carrierName ?: "-"))
        val bundle = PersistableBundle()

        if (!countryCode.isNullOrEmpty() && countryCode.length == 2) {
            bundle.putString(
                AndroidCarrierConfigManager.KEY_SIM_COUNTRY_ISO_OVERRIDE_STRING,
                countryCode.lowercase()
            )
        }

        if (!carrierName.isNullOrEmpty()) {
            bundle.putBoolean(AndroidCarrierConfigManager.KEY_CARRIER_NAME_OVERRIDE_BOOL, true)
            bundle.putString(AndroidCarrierConfigManager.KEY_CARRIER_NAME_STRING, carrierName)
            // 与 AOSP CTS 一致，提高 SPN 覆盖成功率（尤其副卡）
            bundle.putBoolean(AndroidCarrierConfigManager.KEY_FORCE_HOME_NETWORK_BOOL, true)
            // AOSP 14–17: the legacy resolver may keep the PLMN even when SIM SPN is correct.
            // Use the CDNR path only on platforms exposing both configuration keys.
            val supported = runCatching { TelephonyHiddenApi.getConfigForSubId(subId) }.getOrNull()
                ?: runCatching { AndroidCarrierConfigManager::class.java.getMethod("getDefaultConfig")
                    .invoke(null) as? PersistableBundle }.getOrNull()
            if (CarrierReadback.supportsResolver(android.os.Build.VERSION.SDK_INT, supported?.keySet().orEmpty())) {
                bundle.putBoolean(CarrierReadback.RESOLVER, true)
                bundle.putInt(CarrierReadback.DISPLAY_CONDITION, CarrierReadback.SHOW_SPN)
                LogStore.i("CDNR · SPN · subId=$subId")
            }
        }

        overrideCarrierConfig(context, subId, bundle)
        rememberSavedOverride(context, subId, countryCode, carrierName, retry)
        invalidateReadCaches()
        LogStore.i(LogTexts.t("config_saved", subId, countryCode.orEmpty(), carrierName.orEmpty()))
        return verifyNames(context, subId, carrierName?.takeIf { it.isNotBlank() }, previous, before)
    }

    @Synchronized
    fun resetCarrierConfig(context: Context, subId: Int): CarrierConfigOperationResult {
        val startedAt = System.currentTimeMillis()
        ensureDeviceAccess()
        invalidateReadCaches()
        val prefs = context.getSharedPreferences(PREFS_SESSION, Context.MODE_PRIVATE)
        try {
            AdvancedOverride.restore(context, subId)
        } catch (e: InterruptedException) {
            throw e
        } catch (e: Exception) {
            LogStore.w("Advanced reset subId=$subId · ${e.javaClass.simpleName}")
            error(LanguageManager.applyLocale(context).getString(R.string.adv_restore_failed))
        }
        val slot = getPhoneIdForSubId(context, subId)
        val live = slot?.let { getCurrentConfigsByDumpsys(forceRefresh = true)[it] }
        val target = savedTarget(prefs, subId).ifEmpty {
            CarrierReadback.normalize(mapOf("国家码" to prefs.getString("reset_cc_$subId", null).orEmpty(),
                "运营商名称" to prefs.getString("reset_name_$subId", null).orEmpty()))
        }.ifEmpty {
            // 2.4.1 removed the target even on failure, but retained the applied marker.
            if (prefs.contains("applied_$subId") && !prefs.getBoolean("repair_$subId", true))
                live.orEmpty() else emptyMap()
        }
        val previous = target["运营商名称"] ?: live?.get("运营商名称")
        // Cancel auto-repair immediately. The retry record is never consumed by boot restore.
        clearSavedOverride(context, subId, target)
        SubscriptionHiddenApi.cancelPendingSync(subId)
        try {
            if (WirelessLink.active) {
                checkNotNull(slot) { LanguageManager.applyLocale(context).getString(R.string.readback_failed) }
                resetWireless(context, subId, slot, target, live.orEmpty())
            } else overrideCarrierConfig(context, subId, null)
        } catch (error: Exception) {
            if (error is InterruptedException || OperationState.wasCancelled()) throw error
            invalidateReadCaches()
            if (slot == null || getPhoneIdForSubId(context, subId) != slot) throw error
            val actual = getCurrentConfigsByDumpsys(forceRefresh = true)[slot]
            if (actual == null && error is ResetPending) {
                LogStore.w("SIM $subId: reset pending")
                return CarrierConfigOperationResult(listOf(LanguageManager.applyLocale(context)
                    .getString(R.string.reset_pending)))
            }
            if (actual == null || actual.isNotEmpty()) throw error
            if (WirelessLink.active) {
                Thread.sleep(350)
                invalidateReadCaches()
                if (getPhoneIdForSubId(context, subId) != slot ||
                    getCurrentConfigsByDumpsys(forceRefresh = true)[slot]?.isEmpty() != true) throw error
            }
            LogStore.w("SIM $subId: reset confirmed after ${error.javaClass.simpleName}")
            runCatching { SubscriptionHiddenApi.syncAfterRestore(context, subId) }
        }
        invalidateReadCaches()
        prefs.edit().remove("reset_cc_$subId").remove("reset_name_$subId").remove("applied_$subId").apply()
        LogStore.i(LogTexts.t("config_reset", subId, System.currentTimeMillis() - startedAt))
        return try {
            verifyNames(context, subId, null, previous, null)
        } catch (e: Exception) {
            LogStore.w("SIM $subId: ${e.message}")
            CarrierConfigOperationResult(listOf(LanguageManager.applyLocale(context).getString(R.string.reset_unverified)))
        }
    }

    private fun resetWireless(context: Context, id: Int, slot: Int, target: Map<String, String>,
                              previous: Map<String, String>) {
        val failure = LanguageManager.applyLocale(context).getString(R.string.readback_failed)
        fun currentSlot(): Int? {
            invalidateReadCaches()
            return getPhoneIdForSubId(context, id)
        }
        fun issue(retry: Boolean) {
            if (OperationState.wasCancelled() || Thread.currentThread().isInterrupted) throw InterruptedException()
            check(WirelessLink.active && currentSlot() == slot) { failure }
            val result = WirelessProtocol.reset(id, slot, target, retry)
            val detail = "SIM${slot + 1} subId=$id · wireless reset · $result"
            if (!result.denied) {
                LogStore.i(detail)
                return
            }
            LogStore.w("$detail · SecurityException · checking before fallback")
            val actual = getCurrentConfigsByDumpsys(forceRefresh = true)[slot]
            if (actual?.isEmpty() == true && currentSlot() == slot) return
            check(WirelessLink.active && WirelessReset.mayRetry(slot, currentSlot(), previous, actual)) { failure }
            if (OperationState.wasCancelled() || Thread.currentThread().isInterrupted) throw InterruptedException()
            val submitted = runCatching {
                WirelessResetBridge.submit(id, slot, result.persistent, WirelessProtocol::assist)
            }.onFailure {
                if (it is InterruptedException) throw it
                LogStore.w("$detail · helper ${it.javaClass.simpleName}")
            }.getOrDefault(false)
            LogStore.i("$detail · helper submitted=$submitted")
            if (!submitted) throw WirelessResetDenied(LanguageManager.applyLocale(context)
                .getString(R.string.wifi_reset_denied))
        }
        issue(retry = false)
        SubscriptionHiddenApi.syncAfterRestore(context, id)
        // The loader posts writes asynchronously. Do not mistake a transient empty table for success.
        var emptyReads = 0
        var retried = false
        val started = android.os.SystemClock.elapsedRealtime()
        var deadline = started + 7500L
        do {
            if (!WirelessLink.active) error(failure)
            val actual = getCurrentConfigsByDumpsys(forceRefresh = true)[slot]
            emptyReads = if (actual != null && actual.isEmpty()) emptyReads + 1 else 0
            if (emptyReads >= 2 && currentSlot() == slot) return
            val elapsed = android.os.SystemClock.elapsedRealtime() - started
            if (!retried && elapsed >= 1500L && actual != null && actual.isNotEmpty()) {
                if (!WirelessReset.mayRetry(slot, currentSlot(), previous, actual)) error(failure)
                retried = true
                issue(retry = true)
                // A slow framework callback must not consume the readback window.
                deadline = maxOf(deadline, android.os.SystemClock.elapsedRealtime() + 4500L)
            }
            Thread.sleep(350)
        } while (android.os.SystemClock.elapsedRealtime() < deadline)
        throw ResetPending()
    }

    internal class WirelessResetDenied(message: String) : IllegalStateException(message)
    private class ResetPending : IllegalStateException("Reset readback pending")

    internal class WirelessWriteDenied(message: String) : IllegalStateException(message)

    private fun writeWireless(context: Context, id: Int, slot: Int, config: PersistableBundle) {
        val strings = LanguageManager.applyLocale(context)
        val failed = strings.getString(R.string.readback_failed)
        val target = parseConfigBundle(config)
        val detail = "SIM${slot + 1} subId=$id · wireless write"
        fun checkActive() {
            if (Thread.currentThread().isInterrupted || OperationState.wasCancelled()) throw InterruptedException()
            check(WirelessLink.active) { failed }
        }
        fun sameCard() {
            checkActive()
            invalidateReadCaches()
            check(getPhoneIdForSubId(context, id) == slot) { failed }
        }
        val previous = getCurrentConfigsByDumpsys(forceRefresh = true)[slot]
        sameCard()
        val direct = WirelessProtocol.write(id, config)
        LogStore.i("$detail · $direct")
        fun assist(): Boolean {
            sameCard()
            val submitted = runCatching {
                WirelessResetBridge.submit(id, slot, false, WirelessProtocol::assist, config)
            }.onFailure {
                if (it is InterruptedException) throw it
                LogStore.w("$detail · helper ${it.javaClass.simpleName}")
            }.getOrDefault(false)
            LogStore.i("$detail · helper submitted=$submitted")
            return submitted
        }
        var denied = false
        val watch = EmptyWriteWatch(direct, previous)
        if (direct != WirelessWrite.SUBMITTED) {
            sameCard()
            val actual = getCurrentConfigsByDumpsys(forceRefresh = true)[slot]
            val decision = decideWirelessWrite(slot, getPhoneIdForSubId(context, id), previous, actual, target)
            LogStore.w("$detail · $decision")
            when (decision) {
                WriteDecision.STOP -> error(failed)
                WriteDecision.VERIFY -> Unit
                WriteDecision.ASSIST -> denied = !assist()
            }
        }
        // ADB completion is not confirmation. Delayed vendor writes can arrive after a negative acknowledgement.
        val confirmation = WriteConfirmation(target)
        val started = android.os.SystemClock.elapsedRealtime()
        var deadline = started + if (denied) 2500L else 12000L
        var samples = 0
        var lastState = ""
        var finalRead = false
        do {
            checkActive()
            val actual = getCurrentConfigsByDumpsys(forceRefresh = true)[slot]
            samples++
            watch.observe(actual)
            lastState = when {
                actual == null -> "missing"
                actual.isEmpty() -> "empty"
                CarrierReadback.matches(actual, target) -> "match"
                else -> "different"
            }
            if (confirmation.accept(actual)) {
                sameCard()
                LogStore.i("$detail · verified twice")
                syncSubscriptionAfterOverride(context, id, config)
                return
            }
            // A busy phone process can queue a successful submission for many seconds.
            // Never send another write on this path, even if the table is still empty.
            val elapsed = android.os.SystemClock.elapsedRealtime() - started
            if (watch.extendOnce(elapsed)) {
                sameCard()
                deadline = started + EmptyWriteWatch.SLOW_TIMEOUT_MS
                LogStore.i("$detail · still empty after $samples reads · waiting for system")
            }
            // If the first matching read arrived at the deadline, allow its confirming read.
            if (android.os.SystemClock.elapsedRealtime() >= deadline) {
                if (finalRead || lastState != "match") break
                finalRead = true
            }
            Thread.sleep(if (elapsed >= 6000L && lastState != "match") 1000L else 300L)
        } while (true)
        LogStore.w("$detail · readback unconfirmed · samples=$samples last=$lastState")
        if (denied) throw WirelessWriteDenied(strings.getString(R.string.wifi_write_denied))
        error(failed)
    }

    private fun overrideCarrierConfig(context: Context, subId: Int, bundle: PersistableBundle?) {
        val failure = LanguageManager.applyLocale(context).getString(R.string.readback_failed)
        val phoneId = getPhoneIdForSubId(context, subId) ?: error(failure)
        if (bundle != null && WirelessLink.active) {
            writeWireless(context, subId, phoneId, bundle)
            return
        }
        var timeout = if (bundle == null) 4_000L else 3_000L
        try {
            TelephonyHiddenApi.overrideConfig(subId, bundle, persistent = false)
        } catch (error: Throwable) {
            if (!ShizukuHelper.hasPermission()) throw error
            val cause = TelephonyHiddenApi.unwrapCause(error)
            if (cause !is SecurityException && cause !is NoSuchMethodException &&
                !cause.message.orEmpty().contains("cannot be invoked by shell", true)) throw cause
            LogStore.w("CarrierConfigLoader: ${cause.message}")
            runCatching {
                DelegatedCarrierConfigOverride.overrideConfigWithFallback(context, subId, bundle, false)
            }.onFailure {
                LogStore.w("CarrierConfig: ${it.message}")
                check(PrivilegedCarrierConfigRunner.overrideConfig(context, subId, bundle)) { failure }
                timeout = 6_000L
            }
        }
        syncSubscriptionAfterOverride(context, subId, bundle)
        if (!waitUntilConfigMatches(context, subId, bundle, timeout)) {
            LogStore.w(LogTexts.t("confirm_timeout", subId, bundle != null))
            if (bundle == null) throw ResetPending()
            error(failure)
        }
        invalidateReadCaches()
        check(getPhoneIdForSubId(context, subId) == phoneId) { failure }
    }

    private fun waitUntilConfigMatches(
        context: Context,
        subId: Int,
        expectedBundle: PersistableBundle?,
        timeoutMs: Long = 5_000L
    ): Boolean {
        val phoneId = getPhoneIdForSubId(context, subId) ?: return false
        val expected = expectedBundle?.let { parseConfigBundle(it) } ?: emptyMap()
        // A merged bundle cannot establish that a reset removed the app override.
        fun matches(): Boolean {
            val override = getCurrentConfigsByDumpsys(forceRefresh = true)[phoneId]
            if (override != null) return CarrierReadback.matches(override, expected)
            if (expected.isEmpty()) return false
            val merged = getCurrentConfigByLoader(context, subId)
                ?: getCurrentConfigByPublicApi(context, subId) ?: return false
            return CarrierReadback.matches(CarrierReadback.merged(merged, expected["运营商名称"]), expected)
        }
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            // 轮询期间强制重读 dumpsys，避免 3s 缓存让残留旧值一直命中
            if (matches()) {
                return true
            }
            Thread.sleep(250)
        }
        return matches()
    }

    private fun getPhoneIdForSubId(context: Context, subId: Int): Int? {
        getIsubSnapshotByDumpsys(context)?.slotToSubId?.entries?.firstOrNull { it.value == subId }?.key?.let {
            return it
        }
        for (slotIndex in 0..1) {
            if (getSubIdForSlotViaApi(context, slotIndex) == subId) {
                return slotIndex
            }
        }
        return null
    }

    private fun syncSubscriptionAfterOverride(context: Context, subId: Int, bundle: PersistableBundle?) {
        if (bundle == null) {
            SubscriptionHiddenApi.syncAfterRestore(context, subId)
        } else {
            SubscriptionHiddenApi.syncAfterOverride(context, subId, bundle)
        }
    }

    private fun ensureDeviceAccess() {
        if (!DeviceAccess.ready()) {
            throw IllegalStateException("Shizuku 或无线调试未连接")
        }
    }

    private fun shellQuote(value: String): String {
        return "'" + value.replace("'", "'\\''") + "'"
    }

    private fun getIsubSnapshotByDumpsys(context: Context): IsubSnapshot? {
        val now = System.currentTimeMillis()
        isubSnapshotCache?.let { cached ->
            if (now - cached.at < READ_CACHE_TTL_MS) {
                return cached.value as? IsubSnapshot
            }
        }
        val fresh = try {
            if (!DeviceAccess.ready()) {
                null
            } else {
                val output = runCatching { TelephonyDump.read("isub") }.getOrNull()
                parseDumpsysIsub(context, output?.takeIf { "Logical SIM" in it || "SubscriptionInfoInternal" in it }
                    ?: runShellCommand("dumpsys isub"))
            }
        } catch (e: Exception) {
            null
        }
        isubSnapshotCache = TimedSnapshot(fresh, now)
        return fresh
    }

    private fun parseDumpsysIsub(context: Context, output: String): IsubSnapshot {
        val slotToSubId = mutableMapOf<Int, Int>()
        LOGICAL_SLOT_PATTERN.findAll(output).forEach { match ->
            val slot = match.groupValues[1].toIntOrNull() ?: return@forEach
            val subId = match.groupValues[2].toIntOrNull() ?: return@forEach
            slotToSubId[slot] = subId
        }

        val subIdToCarrierName = mutableMapOf<Int, String>()
        output.lineSequence().forEach { line ->
            if (!line.contains("SubscriptionInfoInternal: id=")) {
                return@forEach
            }
            val subId = Regex("""\bid=(\d+)""").find(line)?.groupValues?.get(1)?.toIntOrNull()
                ?: return@forEach
            val carrierName = CarrierReadback.subscriptionName(line)
            val mcc = Regex("""\bmcc=(\d+)""").find(line)?.groupValues?.get(1)
            val mnc = Regex("""\bmnc=(\d+)""").find(line)?.groupValues?.get(1)
            val name = carrierName
                ?: resolveCarrierNameByMccMnc(context,
                    if (mcc != null && mnc != null) mcc + mnc.padStart(2, '0') else null
                )
            if (!name.isNullOrBlank()) {
                subIdToCarrierName.putIfAbsent(subId, name)
            }
            val slotIndex = Regex("""\bsimSlotIndex=(\d+)""")
                .find(line)?.groupValues?.get(1)?.toIntOrNull()
            if (slotIndex != null && slotIndex >= 0) {
                slotToSubId.putIfAbsent(slotIndex, subId)
            }
        }

        return IsubSnapshot(slotToSubId, subIdToCarrierName)
    }

    private fun getSubIdForSlotViaApi(context: Context, slotIndex: Int): Int? {
        val manager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
            ?: return null
        return runCatching {
            manager.getActiveSubscriptionInfoForSimSlotIndex(slotIndex)?.subscriptionId
                ?.takeIf { it != SubscriptionManager.INVALID_SUBSCRIPTION_ID }
        }.getOrNull() ?: runCatching {
            val getSubId = SubscriptionManager::class.java.getDeclaredMethod(
                "getSubId",
                Int::class.javaPrimitiveType
            )
            val subIds = getSubId.invoke(null, slotIndex) as? IntArray ?: return null
            subIds.firstOrNull { it != SubscriptionManager.INVALID_SUBSCRIPTION_ID }
        }.getOrNull()
    }

    private fun getCurrentConfigByLoader(context: Context, subId: Int): Map<String, String>? {
        return try {
            val config = TelephonyHiddenApi.getConfigForSubId(subId)
                ?: return null
            parseConfigBundle(config)
        } catch (e: Exception) {
            null
        }
    }

    private fun getCurrentConfigByPublicApi(context: Context, subId: Int): Map<String, String>? {
        return try {
            val manager = context.getSystemService(AndroidCarrierConfigManager::class.java)
                ?: return null
            val config = manager.getConfigForSubId(subId) ?: return null
            parseConfigBundle(config)
        } catch (e: Exception) {
            null
        }
    }

    private fun parseConfigBundle(config: PersistableBundle): Map<String, String> {
        val result = mutableMapOf<String, String>()

        config.getString(AndroidCarrierConfigManager.KEY_SIM_COUNTRY_ISO_OVERRIDE_STRING)?.let {
            result["国家码"] = it
        }

        if (config.getBoolean(AndroidCarrierConfigManager.KEY_CARRIER_NAME_OVERRIDE_BOOL, false)) {
            config.getString(AndroidCarrierConfigManager.KEY_CARRIER_NAME_STRING)?.let {
                result["运营商名称"] = it
            }
        }

        return result
    }

    private fun getCurrentConfigsByDumpsys(forceRefresh: Boolean = false): Map<Int, Map<String, String>> {
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            currentConfigsCache?.let { cached ->
                if (now - cached.at < READ_CACHE_TTL_MS) {
                    return cached.value as? Map<Int, Map<String, String>> ?: emptyMap()
                }
            }
        }
        val fresh = try {
            if (!DeviceAccess.ready()) {
                emptyMap()
            } else if (WirelessLink.active) {
                WirelessProtocol.overrides()
            } else {
                val direct = runCatching { CarrierReadback.overrides(TelephonyDump.read("carrier_config")) }
                    .onFailure { LogStore.w("carrier_config: ${it.message}") }.getOrNull()
                direct?.takeIf { it.isNotEmpty() }
                    ?: CarrierReadback.overrides(runShellCommand("dumpsys carrier_config"))
            }
        } catch (e: Exception) {
            LogStore.w("dumpsys carrier_config: ${e.message}")
            emptyMap()
        }
        currentConfigsCache = TimedSnapshot(fresh, now)
        return fresh
    }

    private fun getCarrierNameBySubId(
        context: Context,
        subId: Int,
        slotIndex: Int,
        currentConfig: Map<String, String>,
        isubSnapshot: IsubSnapshot?
    ): String {
        // 1. 当前覆盖配置里的运营商名称（有覆盖时优先显示覆盖名）
        currentConfig["运营商名称"]?.takeIf { it.isNotBlank() }?.let { return it }

        // 2. 真实 SIM 归属运营商：MCC/MNC 是 SIM 物理数据，覆盖还原后依然准确。
        //    还原后 SubInfo 显示名可能残留旧覆盖名，因此优先用 MCC/MNC 解析真实名称。
        //    ISub 经 Shizuku 反射读取（无需电话权限，SimStatusReader 同款已验证可读到真实值）
        getRealMccMncViaISub(subId)?.let { resolveCarrierNameByMccMnc(context, it) }?.let { return it }

        val subscriptionManager =
            context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
        val subscriptionInfo = subscriptionManager?.let { manager ->
            runCatching { manager.getActiveSubscriptionInfo(subId) }.getOrNull()
                ?: runCatching { manager.getActiveSubscriptionInfoForSimSlotIndex(slotIndex) }.getOrNull()
        }
        if (subscriptionInfo != null) {
            resolveCarrierNameByMccMnc(
                context,
                String.format("%03d%02d", subscriptionInfo.mcc, subscriptionInfo.mnc)
            )?.let { return it }
        }

        // 3. SubInfo 显示名（可能有覆盖残留，仅作兜底）
        isubSnapshot?.subIdToCarrierName?.get(subId)?.takeIf { it.isNotBlank() }?.let { return it }
        subscriptionInfo?.displayName?.toString()?.trim()
            ?.replace(Regex("""\d+$"""), "")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { return it }

        val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            ?: return ""

        return try {
            val subTelephony = telephonyManager.createForSubscriptionId(subId)
            subTelephony.simOperatorName.takeIf { it.isNotBlank() }
                ?: resolveCarrierNameByMccMnc(context, subTelephony.simOperator)
                ?: ""
        } catch (e: Exception) {
            ""
        }
    }

    private fun resolveCarrierNameByMccMnc(context: Context, operatorNumeric: String?): String? {
        if (operatorNumeric.isNullOrBlank()) {
            return null
        }

        val lang = LanguageManager.currentLang(context)
        fun localized(zh: String, en: String, tw: String): String = when (lang) {
            "zh-CN" -> zh
            "zh-TW" -> tw
            else -> en
        }

        return when {
            operatorNumeric.startsWith("46015") -> localized("中国广电", "China Broadnet", "中國廣電")
            operatorNumeric.startsWith("46003") ||
                operatorNumeric.startsWith("46005") ||
                operatorNumeric.startsWith("46011") -> localized("中国电信", "China Telecom", "中國電信")
            operatorNumeric.startsWith("46001") ||
                operatorNumeric.startsWith("46006") ||
                operatorNumeric.startsWith("46009") -> localized("中国联通", "China Unicom", "中國聯通")
            operatorNumeric.startsWith("46000") ||
                operatorNumeric.startsWith("46002") ||
                operatorNumeric.startsWith("46007") ||
                operatorNumeric.startsWith("46008") -> localized("中国移动", "China Mobile", "中國移動")
            else -> null
        }
    }

    /**
     * 通过 ISub（Shizuku shell 身份反射）读取真实 MCC/MNC。
     * SIM 物理数据，不受 SubInfo 显示名覆盖影响；与 SimStatusReader 同款读取方式（已验证可读 460/15）。
     */
    private fun getRealMccMncViaISub(subId: Int): String? {
        val info = getSubInfoViaISub(subId) ?: return null
        val mcc = reflectIntSafe(info, "getMcc")
        val mnc = reflectIntSafe(info, "getMnc")
        if (mcc != null && mnc != null && mcc > 0 && mnc > 0) {
            return String.format("%03d%02d", mcc, mnc)
        }
        return null
    }

    /** 读取 SIM 显示名（系统设置里可编辑的卡名） */
    fun getSimDisplayName(subId: Int): String? {
        val info = getSubInfoViaISub(subId) ?: return null
        return reflectStringSafe(info, "getDisplayName")?.takeIf { it.isNotBlank() }
    }

    /** 经 Shizuku 代理拿到 ISub 的 SubscriptionInfo 对象 */
    private fun getSubInfoViaISub(subId: Int): Any? {
        if (WirelessLink.active) return WirelessProtocol.sim(subId)
        return runCatching {
            val binder = Class.forName("android.os.ServiceManager")
                .getMethod("getService", String::class.java)
                .invoke(null, "isub") as IBinder
            val stubClass = Class.forName("com.android.internal.telephony.ISub\$Stub")
            val iSub = stubClass.getMethod("asInterface", IBinder::class.java)
                .invoke(null, ShizukuBinderWrapper(binder))
            val method = listOf(3, 2, 1).mapNotNull { p ->
                iSub.javaClass.methods.firstOrNull {
                    it.name == "getActiveSubscriptionInfo" && it.parameterTypes.size == p
                }
            }.firstOrNull() ?: return null
            when (method.parameterTypes.size) {
                3 -> method.invoke(iSub, subId, "com.android.shell", null)
                2 -> method.invoke(iSub, subId, "com.android.shell")
                else -> method.invoke(iSub, subId)
            }
        }.getOrNull()
    }

    private fun reflectIntSafe(target: Any, methodName: String): Int? {
        return runCatching {
            target.javaClass.methods.firstOrNull {
                it.name == methodName && it.parameterTypes.isEmpty()
            }?.invoke(target) as? Int
        }.getOrNull()
    }

    private fun reflectStringSafe(target: Any, methodName: String): String? {
        return runCatching {
            target.javaClass.methods.firstOrNull {
                it.name == methodName && it.parameterTypes.isEmpty()
            }?.invoke(target)?.toString()
        }.getOrNull()
    }

    private fun runShellCommand(command: String, timeoutMs: Long = 5_000L): String {
        if (WirelessLink.active) return WirelessProtocol.dump(command.removePrefix("dumpsys "), fallback = true)
        val shellProcess = newShizukuProcess(arrayOf("sh", "-c", command))
        val stdout = StringBuilder()
        val stderr = StringBuilder()
        val stdoutThread = readAsync(shellProcess.inputStream, stdout)
        val stderrThread = readAsync(shellProcess.errorStream, stderr)
        if (!shellProcess.waitFor(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)) {
            shellProcess.destroy()
            throw IllegalStateException("执行 shell 命令超时(>${timeoutMs}ms): $command")
        }
        stdoutThread.join()
        stderrThread.join()

        if (shellProcess.exitValue() != 0) {
            throw IllegalStateException(
                listOf(stdout.toString(), stderr.toString())
                    .filter { it.isNotBlank() }
                    .joinToString("\n")
                    .ifBlank { "执行 shell 命令失败，退出码: ${shellProcess.exitValue()}" }
            )
        }

        return stdout.toString()
    }

    private fun newShizukuProcess(command: Array<String>): Process {
        val newProcess = Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        )
        newProcess.isAccessible = true
        return newProcess.invoke(null, command, null, null) as Process
    }

    private fun readAsync(inputStream: InputStream, output: StringBuilder): Thread {
        return Thread {
            inputStream.bufferedReader().use { reader ->
                output.append(reader.readText())
            }
        }.apply { start() }
    }

    data class CarrierConfigOperationResult(
        val warnings: List<String> = emptyList()
    )
}

internal fun Throwable.toSimCardsUserMessage(context: Context): String {
    if (this is LinkageError) {
        LogStore.w("Telephony API: ${javaClass.simpleName}")
        return context.getString(R.string.tt_sim_read_error)
    }
    var current: Throwable = this
    while (current.cause != null) {
        current = current.cause!!
    }
    val message = current.message.orEmpty()
    if (current is SecurityException) {
        return context.getString(R.string.shizuku_permission_denied)
    }
    return message.lineSequence().firstOrNull()?.takeIf { it.isNotBlank() }
        ?: context.getString(R.string.tt_sim_read_error)
}
