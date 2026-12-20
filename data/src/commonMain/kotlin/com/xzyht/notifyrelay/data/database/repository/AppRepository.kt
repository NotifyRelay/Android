package com.xzyht.notifyrelay.data.database.repository

import com.xzyht.notifyrelay.data.database.dao.AppDao
import com.xzyht.notifyrelay.data.database.dao.AppDeviceDao
import com.xzyht.notifyrelay.data.database.entity.AppDeviceEntity
import com.xzyht.notifyrelay.data.database.entity.AppEntity
import kotlinx.coroutines.flow.first

/**
 * 应用与设备关联的联合写入编排：应用与关联的跨表 upsert，以及本机应用表重建。
 *
 * 联合写入保持既有顺序：逐个读取已有应用，收集后一次批量保存应用与关联；`apps` 的 REPLACE
 * 会触发外键级联删除，因此重建本机应用前先取回远程设备关联，保存应用后再恢复。
 */
class AppRepository(
    private val appDao: AppDao,
    private val appDeviceDao: AppDeviceDao,
) {
    /**
     * 新增或更新应用实体，并写入一条设备关联。
     *
     * @param packageName 应用包名。
     * @param deviceUuid 关联的设备标识；写入 [AppDeviceEntity.sourceDevice]。
     * @param now 本次写入使用的时间戳（毫秒）。
     * @param update 已有应用记录时的合并函数。
     * @param create 不存在时创建新实体的工厂。
     */
    suspend fun upsertAppWithDevice(
        packageName: String,
        deviceUuid: String,
        now: Long = System.currentTimeMillis(),
        update: (AppEntity) -> AppEntity,
        create: () -> AppEntity,
    ) {
        val existing = appDao.getByPackageName(packageName)
        val entity = if (existing != null) update(existing) else create()
        appDao.insert(entity)
        appDeviceDao.insertAll(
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
    suspend fun upsertAppsWithDevice(
        apps: Map<String, String>,
        deviceUuid: String,
        now: Long = System.currentTimeMillis(),
        update: (AppEntity, String) -> AppEntity,
        create: (String, String) -> AppEntity,
    ) {
        val appEntities = mutableListOf<AppEntity>()
        val appDeviceEntities = mutableListOf<AppDeviceEntity>()
        apps.forEach { (packageName, appName) ->
            val existing = appDao.getByPackageName(packageName)
            appEntities.add(if (existing != null) update(existing, appName) else create(packageName, appName))
            appDeviceEntities.add(
                AppDeviceEntity(
                    packageName = packageName,
                    sourceDevice = deviceUuid,
                    lastUpdated = now,
                ),
            )
        }
        if (appEntities.isNotEmpty()) appDao.insertAll(appEntities)
        if (appDeviceEntities.isNotEmpty()) appDeviceDao.insertAll(appDeviceEntities)
    }

    /**
     * 用本机已安装应用重建应用表并写入 local 设备关联。
     *
     * 应用表的 REPLACE 会触发外键级联删除，因此先保存全部远程设备关联，
     * 保存应用后再恢复，最后写入本次的 local 关联。
     *
     * @param apps 待保存实体（已按应用名排序）。
     * @param localAssociations 本次要写入的 local 关联。
     */
    suspend fun replaceLocalApps(
        apps: List<AppEntity>,
        localAssociations: List<AppDeviceEntity>,
    ) {
        if (apps.isEmpty()) return
        val existingRemoteAssociations =
            appDeviceDao
                .getAll()
                .first()
                .filter { it.sourceDevice != "local" }
        appDao.insertAll(apps)
        if (existingRemoteAssociations.isNotEmpty()) {
            appDeviceDao.insertAll(existingRemoteAssociations)
        }
        if (localAssociations.isNotEmpty()) {
            appDeviceDao.insertAll(localAssociations)
        }
    }
}
