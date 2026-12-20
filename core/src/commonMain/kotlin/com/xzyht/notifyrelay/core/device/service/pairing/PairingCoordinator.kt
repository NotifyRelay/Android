package com.xzyht.notifyrelay.core.device.service.pairing

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.core.NativeCore
import com.xzyht.notifyrelay.core.device.DeviceTargetRegistry
import com.xzyht.notifyrelay.core.device.service.state.DeviceSnapshotStore
import com.xzyht.notifyrelay.domain.feature.device.model.AuthInfo
import com.xzyht.notifyrelay.domain.feature.device.model.PendingPairing

/**
 * 配对流程的平台侧状态与收尾。
 *
 * 职责：
 * - 暂存待确认的配对请求（[pendingPairing]，由 UI 读取并展示配对码输入框）；
 * - 取消待处理配对（同时清理 core 侧配对码）；
 * - 配对码校验通过后，用**长期** ECDH 密钥完成密钥交换并登记设备目标。
 *
 * 密钥派生、认证状态与「公钥变更需重新配对」判定的唯一实现在 core
 * （`completePairingWithLongTermKeys` / `evaluatePresentedKey`）；
 * 平台侧的 [authenticatedDeviceTable] 只是 core 快照与平台侧拒绝集合的投影，不再自持判定口径。
 */
class PairingCoordinator(
    private val registry: DeviceTargetRegistry,
    private val snapshotStore: DeviceSnapshotStore,
    private val authenticatedDeviceTable: MutableMap<String, AuthInfo>,
    private val onAuthChanged: () -> Unit,
) {
    companion object {
        private const val TAG = "死神-NotifyRelay"
    }

    private val pendingLock = Any()
    private var pending: PendingPairing? = null

    /** 待处理的配对请求。 */
    var pendingPairing: PendingPairing?
        get() = synchronized(pendingLock) { pending }
        set(value) {
            synchronized(pendingLock) { pending = value }
        }

    /**
     * 取消当前待处理的配对请求，并清理 core 侧配对码。
     */
    fun cancelPendingPairing() {
        val current = pendingPairing
        if (current != null) {
            Logger.d(TAG, "取消配对: ${current.remoteUuid}")
        }
        pendingPairing = null
        if (NativeCore.isReady()) NativeCore.clearPairingCode()
    }

    /**
     * 使用长期 ECDH 密钥完成标准密钥交换（配对码校验通过后调用）。
     *
     * core 侧写认证状态与落库；成功后平台侧只需投影到内存表、登记重连目标并请求快照刷新。
     *
     * @param uuid 远端设备 UUID
     * @param remoteLtPubKey 远端长期 ECDH 公钥 Base64
     * @param displayName 设备显示名称
     * @param lastIp 设备 IP（用于登记重连/扫描目标）
     * @return 是否成功
     */
    fun completeWithLongTermKeys(
        uuid: String,
        remoteLtPubKey: String,
        displayName: String,
        lastIp: String?,
    ): Boolean {
        return try {
            if (!NativeCore.isReady()) {
                Logger.e(TAG, "Rust core 上下文不可用，长期密钥配对失败: $uuid")
                return false
            }
            if (!NativeCore.completePairingWithLongTermKeys(uuid, remoteLtPubKey, displayName, lastIp.orEmpty())) {
                Logger.e(TAG, "长期密钥派生失败: $uuid")
                return false
            }
            synchronized(authenticatedDeviceTable) {
                authenticatedDeviceTable[uuid] =
                    AuthInfo(
                        publicKey = remoteLtPubKey,
                        sharedSecret = "",
                        isAccepted = true,
                        displayName = displayName,
                        lastIp = lastIp,
                    )
            }
            onAuthChanged()
            registry.registerReconnectTarget(uuid, lastIp ?: "")
            // 不能同步刷新——本方法可能从 `NativeCore.connectDevice()` 的回调中触发，
            // 同步调用 `NativeCore.getDeviceList()` 会导致 Rust 核心重入崩溃
            snapshotStore.requestRefresh()
            Logger.d(TAG, "长期密钥配对完成: $uuid")
            true
        } catch (e: Exception) {
            Logger.e(TAG, "长期密钥配对失败: $uuid", e)
            false
        }
    }
}
