package com.github.krfr.manager

import android.os.IBinder
import android.os.PersistableBundle
import rikka.shizuku.ShizukuBinderWrapper
import java.lang.reflect.InvocationTargetException

internal object TelephonyHiddenApi {
    private const val LOADER_STUB = "com.android.internal.telephony.ICarrierConfigLoader\$Stub"

    fun getConfigForSubId(subId: Int): PersistableBundle? {
        if (WirelessLink.active) return WirelessProtocol.call(PhoneOp.CONFIG, subId) { readPersistableBundle() }
        val loader = getCarrierConfigLoader() ?: return null
        // Wrapper uses the shell UID. Recent loaders check the attribution package.
        val legacy = loader.javaClass.methods.firstOrNull {
            it.name == "getConfigForSubId" && it.parameterCount == 2
        }
        val current = loader.javaClass.methods.firstOrNull {
            it.name == "getConfigForSubIdWithFeature" && it.parameterCount == 3
        }
        return runCatching { current?.invoke(loader, subId, "com.android.shell", null) as? PersistableBundle }
            .getOrNull() ?: legacy?.invoke(loader, subId, "com.android.shell") as? PersistableBundle
    }

    fun overrideConfig(subId: Int, bundle: PersistableBundle?, persistent: Boolean) {
        if (WirelessLink.active) {
            require(!persistent)
            return WirelessProtocol.call(PhoneOp.OVERRIDE, subId, { writePersistableBundle(bundle) }) { Unit }
        }
        val loader = getCarrierConfigLoader()
            ?: throw IllegalStateException("无法获取 CarrierConfigLoader 服务")
        val method = loader.javaClass.getMethod(
            "overrideConfig",
            Int::class.javaPrimitiveType,
            PersistableBundle::class.java,
            Boolean::class.javaPrimitiveType
        )
        try {
            method.invoke(loader, subId, bundle, persistent)
        } catch (e: InvocationTargetException) {
            throw e.targetException ?: e
        }
    }

    fun unwrapCause(error: Throwable): Throwable {
        var current: Throwable = error
        while (current is InvocationTargetException && current.cause != null) {
            current = current.cause!!
        }
        return current
    }

    private fun getCarrierConfigLoader(): Any? {
        return getCarrierConfigLoaderOrNull()
    }

    internal fun getCarrierConfigLoaderOrNull(): Any? {
        return runCatching {
            val binder = runCatching {
                val initializer = Class.forName("android.telephony.TelephonyFrameworkInitializer")
                val serviceManager = initializer.getMethod("getTelephonyServiceManager").invoke(null)
                val registerer = serviceManager.javaClass
                    .getMethod("getCarrierConfigServiceRegisterer")
                    .invoke(serviceManager)
                registerer.javaClass.getMethod("get").invoke(registerer) as IBinder
            }.getOrNull() ?: rikka.shizuku.SystemServiceHelper.getSystemService("carrier_config") ?: return null
            val stubClass = Class.forName(LOADER_STUB)
            stubClass.getMethod("asInterface", IBinder::class.java)
                .invoke(null, if (android.os.Process.myUid() == 2000) binder else ShizukuBinderWrapper(binder))
        }.getOrNull()
    }
}

internal fun Throwable.unwrapCarrierConfigCause(): Throwable {
    var current: Throwable = this
    while (current is InvocationTargetException && current.cause != null) {
        current = current.cause!!
    }
    return current
}
