package com.github.krfr.manager

import android.content.Context
import android.os.IBinder
import android.os.Process
import android.os.UserHandle
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper

/** Official flavor only. Never pass free-form packages, commands or URLs to the worker. */
internal object AppSupport {
    val packages = listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "com.zhiliaoapp.musically.go")
    private const val READ = 0
    private const val STOP = 1
    enum class Policy { DENIED, SAVER, EXEMPT, DEFAULT, UNKNOWN }

    fun policy(bits: Int, saver: Boolean): Policy = when {
        bits < 0 -> Policy.UNKNOWN
        bits and 1 != 0 -> Policy.DENIED
        bits and 4 != 0 -> Policy.EXEMPT
        saver -> Policy.SAVER
        else -> Policy.DEFAULT
    }

    fun inspect(context: Context, pkg: String): Policy = runCatching {
        Policy.entries[call(context, pkg, READ)]
    }.getOrDefault(Policy.UNKNOWN)

    fun stop(context: Context, pkg: String) {
        check(call(context, pkg, STOP) == 1)
    }

    private fun call(context: Context, pkg: String, action: Int): Int {
        val index = packages.indexOf(pkg)
        require(index >= 0)
        val uid = context.packageManager.getApplicationInfo(pkg, 0).uid
        check(UserHandle.getUserHandleForUid(uid) == Process.myUserHandle())
        if (WirelessLink.active) return WirelessProtocol.call(PhoneOp.APP_SUPPORT, index, {
            writeInt(uid)
            writeInt(action)
        }) { readInt() }
        check(ShizukuHelper.hasPermission())
        return run(index, uid, action)
    }

    private fun service(name: String, type: String): Any {
        val binder = checkNotNull(SystemServiceHelper.getSystemService(name))
        val target = if (DeviceAccess.inWorker()) binder else ShizukuBinderWrapper(binder)
        return Class.forName("$type\$Stub").getMethod("asInterface", IBinder::class.java).invoke(null, target)!!
    }

    fun run(index: Int, uid: Int, action: Int): Int {
        require(index in packages.indices && uid >= 10000 && action in READ..STOP)
        val pkg = packages[index]
        val user = UserHandle::class.java.getMethod("getIdentifier").invoke(UserHandle.getUserHandleForUid(uid)) as Int
        val pm = service("package", "android.content.pm.IPackageManager")
        val lookup = pm.javaClass.methods.first { it.name == "getPackageUid" && it.parameterCount == 3 }
        val flags: Any = if (lookup.parameterTypes[1] == Long::class.javaPrimitiveType) 0L else 0
        check(lookup.invoke(pm, pkg, flags, user) == uid)
        if (action == READ) {
            val manager = service("netpolicy", "android.net.INetworkPolicyManager")
            val bits = manager.javaClass.getMethod("getUidPolicy", Int::class.javaPrimitiveType)
                .invoke(manager, uid) as Int
            val saver = manager.javaClass.getMethod("getRestrictBackground").invoke(manager) as Boolean
            return policy(bits, saver).ordinal
        }
        val activity = service("activity", "android.app.IActivityManager")
        activity.javaClass.getMethod("forceStopPackage", String::class.java, Int::class.javaPrimitiveType)
            .invoke(activity, pkg, user)
        return 1
    }
}
