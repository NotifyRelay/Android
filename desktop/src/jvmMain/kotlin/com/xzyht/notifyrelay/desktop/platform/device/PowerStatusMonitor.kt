package com.xzyht.notifyrelay.desktop.platform.device

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.desktop.platform.WinBridgeNative

/**
 * 本机电源状态快照：电量百分比（0-100）与是否充电。
 */
internal data class PowerSnapshot(
    val percent: Int,
    val charging: Boolean,
)

/**
 * 桌面端电源状态读取与监听。
 *
 * 数据来自子模块 `desktop/winbridge`：读取经 kernel32 的 `GetSystemPowerStatus`，
 * 变化监听经 powrprof 的 `PowerSettingRegisterNotification`（电池余量与交流电来源两项）。
 *
 * 监听回调在原生侧的独立交付线程上触发，平台侧只做快照刷新与通知。
 * 原生库不可用时读数回落默认值（电量 100、未充电），与 Windows 端各分支的默认值一致。
 */
internal object PowerStatusMonitor {
    private const val TAG = "DesktopPower"

    /** 取不到电量时的回落值。 */
    private const val FALLBACK_PERCENT = 100

    private val snapshotState = mutableStateOf(readSnapshot())

    /** 当前电源状态（Compose 可观察，变化时驱动重组）。 */
    val snapshot: State<PowerSnapshot> = snapshotState

    /** 状态变化后的通知（用于把带符号电量推给 core 心跳调度器）。 */
    @Volatile
    private var listener: ((PowerSnapshot) -> Unit)? = null

    /** 监听是否已注册。 */
    @Volatile
    private var watching = false

    /**
     * 电量百分比（0-100，无符号；供界面展示）。
     */
    fun percent(): Int = snapshotState.value.percent

    /**
     * 是否处于充电状态。
     */
    fun isCharging(): Boolean = snapshotState.value.charging

    /**
     * 带符号电量：正=充电、负=放电（core 的 `battery`/[isCharging] 以符号区分，见 device_registry）。
     *
     * 上报 core 的启动参数、周期广播、配对应答与心跳调度器参数一律用本方法。
     */
    fun signedPercent(): Int {
        val level = snapshotState.value
        return if (level.charging) level.percent else -level.percent
    }

    /**
     * 注册电源状态变化监听；重复调用无副作用。
     *
     * @param onChanged 状态变化回调（在原生侧的交付线程上执行）
     */
    @Synchronized
    fun start(onChanged: (PowerSnapshot) -> Unit) {
        listener = onChanged
        if (watching) return
        watching =
            WinBridgeNative.startPowerWatch { next ->
                refresh(next)
            }
        if (!watching) {
            Logger.w(TAG, "电源状态监听注册失败，界面仅在重组时刷新")
        } else {
            Logger.i(TAG, "电源状态监听已注册")
        }
    }

    /** 注销电源状态监听；重复调用无副作用。 */
    @Synchronized
    fun stop() {
        listener = null
        if (!watching) return
        watching = false
        WinBridgeNative.stopPowerWatch()
    }

    /**
     * 刷新快照并通知监听者。
     *
     * @param next 新读数；为空时按当前快照重读
     */
    private fun refresh(next: PowerSnapshot? = null) {
        val resolved = next ?: readSnapshot()
        if (resolved == snapshotState.value) return
        snapshotState.value = resolved
        runCatching { listener?.invoke(resolved) }
            .onFailure { Logger.w(TAG, "电源状态回调失败", it) }
    }

    /** 读一次电源状态；原生库不可用或读取失败时回落默认值。 */
    private fun readSnapshot(): PowerSnapshot =
        WinBridgeNative.powerStatus()
            ?: PowerSnapshot(percent = FALLBACK_PERCENT, charging = false)
}
