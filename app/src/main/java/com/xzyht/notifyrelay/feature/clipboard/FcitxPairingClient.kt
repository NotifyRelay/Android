package com.xzyht.notifyrelay.feature.clipboard

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.DeadObjectException
import android.os.IBinder
import com.xzyht.notifyrelay.base.log.Logger
import org.fcitx.fcitx5.android.common.ipc.IBroadcastPairingService

/**
 * Fcitx5 配对服务的绑定与配对事务。
 *
 * 按 `org.fcitx.fcitx5.android`（含 debug 包）的 `BroadcastPairingService` 组件绑定服务；
 * 服务未连接时先登记一条待处理配对请求，连接成功后自动发起；服务死亡时解绑并重新登记重试。
 * 配对成功后共享密钥交由 [FcitxClipboardCrypto] 保存，撤销时先尽力通知对端再清除本地状态。
 */
internal object FcitxPairingClient {
    private const val TAG = "Fcitx5广播剪切板"
    private const val FCITX5_PAIRING_ACTION = "org.fcitx.fcitx5.android.BROADCAST_PAIRING"
    private const val FCITX5_SERVICE_CLASS = "org.fcitx.fcitx5.android.BroadcastPairingService"
    private val FCITX5_PACKAGES =
        listOf(
            "org.fcitx.fcitx5.android",
            "org.fcitx.fcitx5.android.debug",
        )

    var isPaired: Boolean = false
        private set

    private var pairingService: IBroadcastPairingService? = null
    private var bindingContext: Context? = null
    private var isBinding = false

    private var pendingPairingRequest: Pair<String, (Boolean) -> Unit>? = null

    private val serviceConnection =
        object : ServiceConnection {
            override fun onServiceConnected(
                name: ComponentName,
                service: IBinder,
            ) {
                pairingService = IBroadcastPairingService.Stub.asInterface(service)
                isBinding = false
                Logger.d(TAG, "已连接到 Fcitx5 配对服务")

                pendingPairingRequest?.let { (code, callback) ->
                    pendingPairingRequest = null
                    doRequestPairing(code, callback)
                }
            }

            override fun onServiceDisconnected(name: ComponentName) {
                pairingService = null
                isBinding = false
                Logger.d(TAG, "Fcitx5 配对服务已断开")
            }
        }

    /** 绑定 Fcitx5 配对服务；已连接或正在绑定时直接返回 true，所有包名均不可用时返回 false。 */
    fun bindService(context: Context): Boolean {
        if (pairingService != null || isBinding) return true
        val appContext = context.applicationContext
        bindingContext = appContext
        isBinding = true

        for (pkg in FCITX5_PACKAGES) {
            val intent =
                Intent(FCITX5_PAIRING_ACTION).apply {
                    component = ComponentName(pkg, FCITX5_SERVICE_CLASS)
                }
            try {
                val bound = appContext.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
                if (bound) {
                    Logger.d(TAG, "正在绑定 Fcitx5 配对服务 ($pkg)...")
                    return true
                }
            } catch (_: Exception) {
            }
        }
        isBinding = false
        Logger.e(TAG, "绑定 Fcitx5 配对服务失败：所有包名均不可用")
        return false
    }

    /** 解绑服务并丢弃待处理的配对请求。 */
    fun unbindService() {
        pendingPairingRequest = null
        bindingContext?.let { ctx ->
            try {
                ctx.unbindService(serviceConnection)
            } catch (e: Exception) {
                Logger.e(TAG, "解绑 Fcitx5 配对服务失败", e)
            }
        }
        pairingService = null
        bindingContext = null
        isBinding = false
    }

    /** 请求配对；服务尚未连接时先登记请求并绑定，绑定失败立即回调 false。 */
    fun requestPairing(
        context: Context,
        code: String,
        onResult: (Boolean) -> Unit,
    ) {
        if (pairingService != null) {
            doRequestPairing(code, onResult)
            return
        }
        pendingPairingRequest = code to onResult
        if (!bindService(context)) {
            pendingPairingRequest = null
            onResult(false)
        }
    }

    private fun doRequestPairing(
        code: String,
        onResult: (Boolean) -> Unit,
    ) {
        try {
            val ctx =
                bindingContext ?: run {
                    onResult(false)
                    return
                }
            val packageName = ctx.packageName
            val appName = ctx.applicationInfo.loadLabel(ctx.packageManager).toString()
            val success = pairingService!!.requestPairing(code, packageName, appName)
            if (success) {
                val sharedKey = pairingService!!.getSharedKey(packageName)
                if (!sharedKey.isNullOrBlank()) {
                    FcitxClipboardCrypto.storeSharedKey(ctx, sharedKey)
                    isPaired = true
                    Logger.d(TAG, "Fcitx5 配对成功，密钥已保存")
                } else {
                    Logger.w(TAG, "Fcitx5 配对成功但获取密钥失败")
                    isPaired = false
                    onResult(false)
                    return
                }
            } else {
                Logger.d(TAG, "Fcitx5 配对失败：配对码错误或已过期")
            }
            onResult(success)
        } catch (_: DeadObjectException) {
            Logger.e(TAG, "Fcitx5 服务已断开，清理后重新绑定")
            val ctx = bindingContext
            try {
                ctx?.unbindService(serviceConnection)
            } catch (_: Exception) {
            }
            pairingService = null
            bindingContext = null
            isBinding = false
            pendingPairingRequest = code to onResult
            if (ctx != null) {
                bindService(ctx)
            } else {
                onResult(false)
            }
        } catch (e: Exception) {
            Logger.e(TAG, "Fcitx5 配对请求异常", e)
            onResult(false)
        }
    }

    /** 撤销配对：尽力通知对端，清除本地密钥并解绑；本地清除失败不阻止返回 true。 */
    fun revokePairing(context: Context): Boolean {
        try {
            if (pairingService == null) bindService(context)
            pairingService?.revokePairing(context.packageName)
        } catch (e: Exception) {
            Logger.e(TAG, "远程撤销失败，仅清除本地状态", e)
        }
        isPaired = false
        FcitxClipboardCrypto.clearKeys(context)
        try {
            unbindService()
        } catch (_: Exception) {
        }
        Logger.d(TAG, "Fcitx5 配对已撤销")
        return true
    }

    /** 按本地保存的共享密钥刷新配对状态。 */
    fun restorePairedState(context: Context) {
        isPaired = FcitxClipboardCrypto.hasStoredKey(context)
    }
}
