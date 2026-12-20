package com.xzyht.notifyrelay.core.device.service.state

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.core.NativeCore
import com.xzyht.notifyrelay.core.device.DeviceTargetRegistry
import com.xzyht.notifyrelay.core.device.service.callback.StateQueryPort
import com.xzyht.notifyrelay.data.database.dao.AppDeviceDao
import com.xzyht.notifyrelay.data.database.dao.NotificationRecordDao
import com.xzyht.notifyrelay.data.database.repository.DeviceMigrationRepository
import com.xzyht.notifyrelay.domain.feature.device.model.AuthInfo

/**
 * 移除已配对设备。
 *
 * 顺序（顺序即一致性保证）：
 * 1. 清除协议不兼容标记与状态查询缓存；
 * 2. `NativeCore.removeDevice()` 删除 core 侧密钥与 registry 状态 —— **落库失败则中止**，
 *    否则内存已删但库未同步，重启后设备会经旧 state/行复活，造成两端不一致；
 * 3. 断开会话、移除重连与扫描目标（心跳调度随之停止）；
 * 4. 可等待地清理关联数据（迁移残留行 / 通知历史 / 应用关联），全部成功后才移除内存记录与快照投影；
 *    数据库清理失败则返回 false 并保留内存状态不变。
 */
class PairedDeviceRemover(
    private val registry: DeviceTargetRegistry,
    private val snapshotStore: DeviceSnapshotStore,
    private val stateQueryResponder: StateQueryPort,
    private val incompatibleDeviceIds: MutableSet<String>,
    private val authenticatedDeviceTable: MutableMap<String, AuthInfo>,
    private val deviceMigrationRepository: DeviceMigrationRepository,
    private val notificationRecordDao: NotificationRecordDao,
    private val appDeviceDao: AppDeviceDao,
) {
    companion object {
        private const val TAG = "死神-NotifyRelay"
    }

    /**
     * @return true 表示该设备存在并已移除；
     * false 表示没有该 uuid，或 core 持久化删除未完成（已中止平台侧清理）
     */
    suspend fun remove(
        uuid: String,
        deleteHistory: Boolean = false,
    ): Boolean {
        try {
            var existed = false

            try {
                incompatibleDeviceIds.remove(uuid)
            } catch (_: Exception) {
            }

            if (!NativeCore.isReady() || !NativeCore.removeDevice(uuid)) {
                Logger.w(TAG, "removeAuthenticatedDevice: Rust 删除未完成，中止平台侧清理: $uuid")
                return false
            }

            registry.removeAllTargets(uuid)

            val present = synchronized(authenticatedDeviceTable) { authenticatedDeviceTable.containsKey(uuid) }
            if (present) {
                // 先完成数据库清理（可等待）：迁移残留行与 deleteHistory=true 的通知/关联数据全部成功后，
                // 才移除内存记录与快照投影，避免 db 失败时内存已删但库未同步（重启后经旧行复活）
                try {
                    deviceMigrationRepository.deleteDeviceMigrationByUuid(uuid)
                    if (deleteHistory) {
                        notificationRecordDao.deleteByDevice(uuid)
                        appDeviceDao.deleteByDeviceUuid(uuid)
                    }
                } catch (e: Exception) {
                    Logger.w(TAG, "removeAuthenticatedDevice 数据库清理失败，保留内存状态: ${e.message}")
                    return false
                }
                synchronized(authenticatedDeviceTable) {
                    if (authenticatedDeviceTable.remove(uuid) != null) existed = true
                }
            }

            // 清理快照投影与状态查询缓存
            snapshotStore.forget(uuid)
            stateQueryResponder.removeKeysForDevice(uuid)
            snapshotStore.requestRefresh()
            return existed
        } catch (e: Exception) {
            Logger.w(TAG, "removeAuthenticatedDevice failed: ${e.message}")
            return false
        }
    }
}
