package com.xzyht.notifyrelay.data.database.repository

import com.xzyht.notifyrelay.data.database.entity.AppDeviceEntity
import com.xzyht.notifyrelay.data.database.entity.AppEntity
import kotlinx.coroutines.flow.first

/**
 * 应用实体落库入口。
 *
 * 统一「读取已有应用 → 按需合并字段 → 保存应用 → 保存应用与设备关联」的写入序列，
 * 各仓库只提供字段差异与事件通知。
 */
object AppEntityStore {
    /**
     * 新增或更新应用实体，并写入一条设备关联。
     *
     * @param packageName 应用包名。
     * @param deviceUuid 关联的设备标识；写入 [AppDeviceEntity.sourceDevice]。
     * @param now 本次写入使用的时间戳（毫秒）。
     * @param update 已有应用记录时的合并函数。
     * @param create 不存在时创建新实体的工厂。
     */
    suspend fun upsertWithDevice(
        packageName: String,
        deviceUuid: String,
        now: Long = System.currentTimeMillis(),
        update: (AppEntity) -> AppEntity,
        create: () -> AppEntity,
    ) {
        val repo = DatabaseRepository.getInstance()
        val existing = repo.getAppByPackageName(packageName)
        val entity = if (existing != null) update(existing) else create()
        repo.saveApp(entity)
        repo.saveAppDeviceAssociations(
            listOf(
                AppDeviceEntity(
                    packageName = packageName,
                    sourceDevice = deviceUuid,
                    lastUpdated = now,
                ),
            ),
        )
    }

    /**
     * 批量新增或更新应用，并写入对应的设备关联。
     *
     * 每个包名读取一次已有记录，再分别交给 [update] 或 [create]；全部实体收集后一次保存。
     *
     * @param apps 包名到应用名的映射。
     * @param deviceUuid 关联的设备标识。
     * @param now 本次写入使用的时间戳（毫秒）。
     * @param update 已有应用记录时的合并函数。
     * @param create 不存在时创建新实体的工厂。
     */
    suspend fun upsertAllWithDevice(
        apps: Map<String, String>,
        deviceUuid: String,
        now: Long = System.currentTimeMillis(),
        update: (AppEntity, String) -> AppEntity,
        create: (String, String) -> AppEntity,
    ) {
        val repo = DatabaseRepository.getInstance()
        val appEntities = mutableListOf<AppEntity>()
        val appDeviceEntities = mutableListOf<AppDeviceEntity>()
        apps.forEach { (packageName, appName) ->
            val existing = repo.getAppByPackageName(packageName)
            appEntities.add(if (existing != null) update(existing, appName) else create(packageName, appName))
            appDeviceEntities.add(
                AppDeviceEntity(
                    packageName = packageName,
                    sourceDevice = deviceUuid,
                    lastUpdated = now,
                ),
            )
        }
        if (appEntities.isNotEmpty()) repo.saveApps(appEntities)
        if (appDeviceEntities.isNotEmpty()) repo.saveAppDeviceAssociations(appDeviceEntities)
    }

    /**
     * 用本机已安装应用重建应用表并写入 local 设备关联。
     *
     * saveApps 的 REPLACE 会触发外键级联删除，因此先保存全部远程设备关联，
     * 保存应用后再恢复，最后写入本次的 local 关联。
     *
     * @param apps 包名到待保存实体的映射（已按应用名排序）。
     * @param localAssociations 本次要写入的 local 关联。
     */
    suspend fun replaceLocalApps(
        apps: List<AppEntity>,
        localAssociations: List<AppDeviceEntity>,
    ) {
        if (apps.isEmpty()) return
        val repo = DatabaseRepository.getInstance()
        val existingRemoteAssociations =
            repo
                .getAllAppDeviceAssociations()
                .first()
                .filter { it.sourceDevice != "local" }
        repo.saveApps(apps)
        if (existingRemoteAssociations.isNotEmpty()) {
            repo.saveAppDeviceAssociations(existingRemoteAssociations)
        }
        if (localAssociations.isNotEmpty()) {
            repo.saveAppDeviceAssociations(localAssociations)
        }
    }
}
