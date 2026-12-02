package notifyrelay.data.database.repository

import androidx.paging.PagingSource
import androidx.room.execSQL
import androidx.room.useReaderConnection
import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import notifyrelay.base.util.sha256
import notifyrelay.data.database.AppDatabase
import notifyrelay.data.database.dao.NotificationRecordPreview
import notifyrelay.data.database.dao.PackageCount
import notifyrelay.data.database.dao.SuperIslandHistoryEntryPreview
import notifyrelay.data.database.entity.AppConfigEntity
import notifyrelay.data.database.entity.AppDeviceEntity
import notifyrelay.data.database.entity.AppEntity
import notifyrelay.data.database.entity.BlackListEntryEntity
import notifyrelay.data.database.entity.FileTransferHistoryEntity
import notifyrelay.data.database.entity.FilterEntryEntity
import notifyrelay.data.database.entity.NotificationRecordEntity
import notifyrelay.data.database.entity.PackageGroupEntity
import notifyrelay.data.database.entity.PackageGroupItemEntity
import notifyrelay.data.database.entity.SuperIslandHistoryEntity
import notifyrelay.data.database.entity.SuperIslandHistoryImageEntity
import notifyrelay.data.database.entity.SuperIslandImageBindingEntity
import notifyrelay.data.database.entity.SuperIslandImageEntity
import notifyrelay.data.database.entity.SuperIslandMirrorFilterEntity
import notifyrelay.data.database.entity.WhiteListEntryEntity

/**
 * 数据库仓库基类：封装 Room 数据库的访问逻辑
 * Android 侧入口为 androidMain 的 DatabaseRepository（单例与 Context 获取在其伴生对象中）
 */
open class DatabaseRepository(
    private val database: AppDatabase,
) {
    companion object {
        /** 进程内唯一实例：由平台侧在启动时注入。 */
        @Volatile
        private var instance: DatabaseRepository? = null

        /** 注入进程内唯一实例。 */
        fun initialize(repository: DatabaseRepository) {
            instance = repository
        }

        /** 是否已注入实例。 */
        fun isInitialized(): Boolean = instance != null

        /** 获取进程内唯一实例；未初始化时抛出异常。 */
        fun getInstance(): DatabaseRepository = instance ?: error("数据层未初始化：请先调用 Storage.initialize(repository)")
    }

    // 应用配置相关
    private val appConfigDao = database.appConfigDao()

    // 应用相关
    private val appDao = database.appDao()

    // 应用设备关联相关
    private val appDeviceDao = database.appDeviceDao()

    // 通知记录相关
    val notificationRecordDao = database.notificationRecordDao()

    // 超级岛历史记录相关
    private val superIslandHistoryDao = database.superIslandHistoryDao()

    // 超级岛图片去重相关
    private val superIslandImageDao = database.superIslandImageDao()

    // 超级岛镜像过滤相关
    private val superIslandMirrorFilterDao = database.superIslandMirrorFilterDao()

    // 过滤名单相关
    private val filterListDao = database.filterListDao()

    // 文件传输历史相关
    private val fileTransferHistoryDao = database.fileTransferHistoryDao()

    /**
     * 获取应用配置值
     */
    suspend fun getConfig(
        key: String,
        default: String = "",
    ): String = appConfigDao.getValue(key) ?: default

    /**
     * 设置应用配置值
     */
    suspend fun setConfig(
        key: String,
        value: String,
    ) {
        appConfigDao.insert(AppConfigEntity(key, value))
    }

    /**
     * 根据设备UUID获取通知记录
     */
    suspend fun getNotificationsByDevice(deviceUuid: String): List<NotificationRecordEntity> = notificationRecordDao.getByDevice(deviceUuid)

    // ===== 文件传输历史 =====

    /** 观察全部文件传输历史，按起始时刻倒序。 */
    fun observeFileTransferHistory(): kotlinx.coroutines.flow.Flow<List<FileTransferHistoryEntity>> = fileTransferHistoryDao.observeAll()

    /**
     * 写入一条文件传输历史并把表裁到 [keepCount] 条。
     *
     * 主键由表自增，同一笔传输重复写入会产生多行；写入与裁剪在同一事务内完成。
     */
    suspend fun saveFileTransferHistory(
        record: FileTransferHistoryEntity,
        keepCount: Int,
    ) = fileTransferHistoryDao.insertAndTrim(record, keepCount)

    /** 删除单条文件传输历史。 */
    suspend fun deleteFileTransferHistory(id: Long) = fileTransferHistoryDao.deleteById(id)

    /** 清空全部文件传输历史。 */
    suspend fun clearFileTransferHistory() = fileTransferHistoryDao.clearAll()

    // ===== 设备表退役迁移（MIGRATION_8_9 → device_migration 临时表）=====

    /**
     * 读取旧 devices 表迁移出的设备行（应用层一次性迁移至 Rust 库后清理）
     * 幂等：表已被前述迁移 DROP 时返回空列表（二次启动不再报错）
     */
    suspend fun queryDeviceMigrationRows(): List<DeviceMigrationRow> =
        withContext(Dispatchers.IO) {
            val rows = mutableListOf<DeviceMigrationRow>()
            try {
                database.useReaderConnection { connection ->
                    connection
                        .usePrepared(
                            "SELECT uuid, publicKey, sharedSecret, isAccepted, displayName, lastIp, lastPort FROM device_migration",
                        ) { statement ->
                            while (statement.step()) {
                                rows.add(
                                    DeviceMigrationRow(
                                        uuid = statement.getText(0),
                                        publicKey = statement.getText(1),
                                        sharedSecret = statement.getText(2),
                                        isAccepted = statement.getInt(3) != 0,
                                        displayName = statement.getText(4),
                                        lastIp = statement.getText(5),
                                        lastPort = statement.getInt(6),
                                    ),
                                )
                            }
                        }
                }
            } catch (e: SQLiteException) {
                // 仅表不存在视为幂等（迁移已完成，返回空）；
                // 其他查询失败必须抛出，由调用方暂缓清理旧存储并在下次启动重试，
                // 否则迁移会被静默跳过导致密钥永久丢失
                if (!e.isNoSuchTable()) {
                    throw e
                }
            }
            rows
        }

    /**
     * 删除指定 UUID 的设备迁移行（设备在迁移前被移除时）
     * 幂等：表已被前述迁移 DROP 时忽略（二次启动/删除设备不再崩溃）
     */
    suspend fun deleteDeviceMigrationByUuid(uuid: String) {
        withContext(Dispatchers.IO) {
            try {
                database.useWriterConnection { connection ->
                    connection
                        .usePrepared("DELETE FROM device_migration WHERE uuid = ?") { statement ->
                            statement.bindText(1, uuid)
                            statement.step()
                        }
                }
            } catch (e: SQLiteException) {
                // 仅忽略 "no such table" 错误（表不存在：迁移已完成），其他错误重新抛出
                if (!e.isNoSuchTable()) {
                    throw e
                }
            }
        }
    }

    /**
     * 迁移完成后丢弃临时表
     */
    suspend fun dropDeviceMigrationTable() {
        withContext(Dispatchers.IO) {
            database.useWriterConnection { connection ->
                connection.execSQL("DROP TABLE IF EXISTS device_migration")
            }
        }
    }

    /**
     * 获取通知记录的分页数据源
     */
    fun getNotificationPagingSourceByDevice(deviceUuid: String): PagingSource<Int, NotificationRecordEntity> = notificationRecordDao.getPagingSourceByDevice(deviceUuid)

    /**
     * 一次取某设备每个包名前 [perPackageLimit] 条的记录，并带出组内总数与组内序号。
     *
     * 分组列表只需要每组前几条，本方法把「分组统计 + 组内预览」收敛成一次查询。
     *
     * @param deviceUuid 设备 UUID（本机为 `local`）。
     * @param perPackageLimit 每个包名最多返回的条数。
     */
    suspend fun getNotificationPreviewsByDevice(
        deviceUuid: String,
        perPackageLimit: Int,
    ): List<NotificationRecordPreview> = notificationRecordDao.getPreviewsByDevice(deviceUuid, perPackageLimit)

    /**
     * 按包名取一页记录，组内按时间倒序。
     *
     * @param deviceUuid 设备 UUID。
     * @param packageNames 该组包含的原包名。
     * @param limit 最多返回条数。
     * @param offset 跳过条数。
     */
    suspend fun getNotificationsByPackagesPage(
        deviceUuid: String,
        packageNames: List<String>,
        limit: Int,
        offset: Int,
    ): List<NotificationRecordEntity> = notificationRecordDao.getByDeviceAndPackagesPage(deviceUuid, packageNames, limit, offset)

    /**
     * 获取设备的包名统计
     */
    suspend fun getPackageCountByDevice(deviceUuid: String): List<PackageCount> = notificationRecordDao.getPackageCountByDevice(deviceUuid)

    /**
     * 获取所有通知记录
     */
    suspend fun getAllNotifications(): List<NotificationRecordEntity> = notificationRecordDao.getAll()

    /**
     * 根据key获取通知记录
     */
    suspend fun getNotificationByKey(key: String): NotificationRecordEntity? = notificationRecordDao.getByKey(key)

    /**
     * 保存通知记录
     */
    suspend fun saveNotification(record: NotificationRecordEntity) {
        notificationRecordDao.insert(record)
    }

    /**
     * 批量保存通知记录
     */
    suspend fun saveNotifications(records: List<NotificationRecordEntity>) {
        notificationRecordDao.insertAll(records)
    }

    /**
     * 删除通知记录
     */
    suspend fun deleteNotification(record: NotificationRecordEntity) {
        notificationRecordDao.delete(record)
    }

    /**
     * 根据key删除通知记录
     */
    suspend fun deleteNotificationByKey(key: String) {
        notificationRecordDao.deleteByKey(key)
    }

    /**
     * 删除设备的所有通知记录
     */
    suspend fun deleteNotificationsByDevice(deviceUuid: String) {
        notificationRecordDao.deleteByDevice(deviceUuid)
    }

    /**
     * 删除指定时间之前的通知记录
     */
    suspend fun deleteOldNotifications(timeThreshold: Long) {
        notificationRecordDao.deleteOldRecords(timeThreshold)
    }

    /**
     * 获取设备的通知记录数量
     */
    suspend fun getNotificationCountByDevice(deviceUuid: String): Int = notificationRecordDao.countByDevice(deviceUuid)

    /**
     * 取指定时刻之后、同一包名的记录，按时间倒序限制条数。
     *
     * @param deviceUuid 为空时跨全部设备取候选
     */
    suspend fun getRecentNotificationsByPackage(
        packageName: String,
        sinceTime: Long,
        limit: Int,
        deviceUuid: String? = null,
    ): List<NotificationRecordEntity> = notificationRecordDao.getRecentByPackage(packageName, sinceTime, limit, deviceUuid)

    /**
     * 根据包名和设备UUID删除通知记录
     */
    suspend fun deleteNotificationsByPackageAndDevice(
        packageName: String,
        deviceUuid: String,
    ) {
        notificationRecordDao.deleteByPackageAndDevice(packageName, deviceUuid)
    }

    /**
     * 根据包名和设备UUID获取通知记录，按时间降序排序
     */
    suspend fun getNotificationsByPackageAndDevice(
        packageName: String,
        deviceUuid: String,
    ): List<NotificationRecordEntity> = notificationRecordDao.getByPackageAndDevice(packageName, deviceUuid)

    /**
     * 根据包名和设备UUID删除最旧的通知记录，保留最新的指定数量
     */
    suspend fun deleteOldestNotificationsByPackageAndDevice(
        packageName: String,
        deviceUuid: String,
        keepCount: Int,
    ) {
        val totalCount = notificationRecordDao.countByPackageAndDevice(packageName, deviceUuid)
        if (totalCount > keepCount) {
            val deleteCount = totalCount - keepCount
            notificationRecordDao.deleteOldestByPackageAndDevice(packageName, deviceUuid, deleteCount)
        }
    }

    /**
     * 保存通知记录并限制每个包名的通知数量
     */
    suspend fun saveNotificationWithLimit(
        record: NotificationRecordEntity,
        maxCountPerPackage: Int = 80,
    ) {
        notificationRecordDao.insert(record)
        deleteOldestNotificationsByPackageAndDevice(record.packageName, record.deviceUuid, maxCountPerPackage)
    }

    /**
     * 批量保存通知记录并限制每个包名的通知数量
     */
    suspend fun saveNotificationsWithLimit(
        records: List<NotificationRecordEntity>,
        maxCountPerPackage: Int = 80,
    ) {
        notificationRecordDao.insertAll(records)
        // 对每个唯一的包名和设备组合进行限制
        val packageDevicePairs = records.groupBy { Pair(it.packageName, it.deviceUuid) }
        for ((pair, packageRecords) in packageDevicePairs) {
            val (packageName, deviceUuid) = pair
            deleteOldestNotificationsByPackageAndDevice(packageName, deviceUuid, maxCountPerPackage)
        }
    }

    // 超级岛历史记录相关方法

    /**
     * 取每个分组最新 [perGroupLimit] 条的摘要，并带出组内总数与组内序号。
     *
     * 分组键优先 mappedPackage，为空时退到 originalPackage，两者皆空归入「(未知应用)」。
     * 图片引用按整批装配，避免逐条查库。
     *
     * @param perGroupLimit 每个分组最多返回的条数。
     */
    suspend fun getSuperIslandHistoryPreviews(perGroupLimit: Int): List<SuperIslandHistoryEntryPreview> {
        val previews = superIslandHistoryDao.getPreviewsByGroup(perGroupLimit)
        if (previews.isEmpty()) return previews
        attachImages(previews.map { it.entity })
        return previews
    }

    /**
     * 按分组取一页摘要条目，组内按 id 倒序；图片引用整批装配。
     *
     * @param groupPackage 分组键，传 null 表示「(未知应用)」组。
     * @param limit 最多返回条数。
     * @param offset 跳过条数。
     */
    suspend fun getSuperIslandHistoryGroupPage(
        groupPackage: String?,
        limit: Int,
        offset: Int,
    ): List<SuperIslandHistoryEntity> = attachImages(superIslandHistoryDao.getGroupEntriesPage(groupPackage, limit, offset))

    /**
     * 按分组键取组内全部条目，图片引用已解析为原文。
     *
     * 两个平台的超级岛历史端口都直接返回这份结果，因此实体到域模型的转换留在端口之外的一处。
     *
     * @param groupKey 分组键；null 表示「(未知应用)」组。
     * @param limit 单组取回的条数上限。
     * @returns 组内条目，按 id 倒序。
     */
    suspend fun getSuperIslandEntriesOfGroup(
        groupKey: String?,
        limit: Int,
    ): List<SuperIslandHistoryEntity> = getSuperIslandHistoryGroupPage(groupKey, limit, 0)

    /**
     * 按分组删除条目；组内条目关联的图片引用随外键级联删除。
     *
     * @param groupPackage 分组键，传 null 表示「(未知应用)」组。
     */
    suspend fun deleteSuperIslandHistoryByGroup(groupPackage: String?) {
        superIslandHistoryDao.deleteByGroup(groupPackage)
        pruneUnreferencedSuperIslandImages()
    }

    /**
     * 把图片关联行装回实体的 [SuperIslandHistoryEntity.picMap]。
     *
     * 关联值是图片行 id；原文留在 `super_island_images`，由调用方按需解析。
     * 一次查询取回整批引用，避免逐条查库。
     *
     * @param entries 已从表读出的历史条目。
     * @returns 填好 `picMap` 的同一批条目。
     */
    private suspend fun attachImages(entries: List<SuperIslandHistoryEntity>): List<SuperIslandHistoryEntity> {
        if (entries.isEmpty()) return entries
        val refs = superIslandHistoryDao.imagesOf(entries.map { it.id })
        if (refs.isEmpty()) return entries
        val byHistory = refs.groupBy { it.historyId }
        for (entry in entries) {
            val rows = byHistory[entry.id] ?: continue
            entry.picMap = rows.associate { it.imageKey to it.imageId.toString() }
        }
        return entries
    }

    /**
     * 获取完整的超级岛历史记录（包含 rawPayload），仅用于迁移与后台处理
     */
    suspend fun getSuperIslandHistoryFull(): List<SuperIslandHistoryEntity> = superIslandHistoryDao.getAllHistory()

    /**
     * 获取每个特征ID对应的最新一条超级岛历史记录
     * 用于去重显示，避免重复数据
     */
    suspend fun getLatestSuperIslandHistoryByFeature(): List<SuperIslandHistoryEntity> {
        // 直接使用数据库层面的去重查询
        return superIslandHistoryDao.getLatestByDistinctFeatureId()
    }

    // 删除不需要的isSameContent方法，因为现在使用数据库层面的去重

    /**
     * 根据特征ID获取最新的超级岛历史记录
     */
    suspend fun getLatestSuperIslandHistoryByFeatureId(featureId: String): SuperIslandHistoryEntity? = superIslandHistoryDao.getLatestByFeatureId(featureId)

    /**
     * 按事件身份查找既有历史，返回其 id。
     *
     * 指纹由 [notifyrelay.data.database.history.SuperIslandContentFingerprint] 计算：
     * 进度、计时误差等随活动推进的字段已归一化，因此指纹相同即同一次事件。
     *
     * @param contentFingerprint 事件身份指纹。
     * @returns 既有条目 id；没有同事件的历史时返回 null。
     */
    suspend fun findSuperIslandHistoryIdByFingerprint(contentFingerprint: String): Long? = superIslandHistoryDao.findIdByFingerprint(contentFingerprint)

    /**
     * 用新记录替换一条同内容的既有历史。
     *
     * 历史是事件的时间序列：同内容再次发生时，记录的时刻应当是**最近一次**。
     * 主键即发生时刻，因此不能就地改写旧行，只能删旧行再写新行，让该条目回到列表的当前时间位置。
     * 旧行的图片引用随之清理，避免指向已不存在的历史。
     *
     * @param oldId 被替换的既有条目 id。
     * @param history 待写入的新条目。
     */
    suspend fun replaceSuperIslandHistory(
        oldId: Long,
        history: SuperIslandHistoryEntity,
    ) {
        superIslandHistoryDao.deleteImagesOf(oldId)
        superIslandHistoryDao.deleteById(oldId)
        saveSuperIslandHistory(history)
        // 旧行引用的图片可能已无其他引用，写入完成后回收
        pruneUnreferencedSuperIslandImages()
    }

    /**
     * 保存单条超级岛历史记录，并把 [SuperIslandHistoryEntity.picMap] 拆成图片关联行。
     *
     * 图片先按内容去重落 `super_island_images` 再写关联；同键旧关联先清后写，
     * 使保存整条记录的语义与直接覆盖一致。
     */
    suspend fun saveSuperIslandHistory(history: SuperIslandHistoryEntity) {
        superIslandHistoryDao.insert(history)
        superIslandHistoryDao.deleteImagesOf(history.id)
        if (history.picMap.isEmpty()) return
        val now = System.currentTimeMillis()
        val refs = mutableListOf<SuperIslandHistoryImageEntity>()
        for ((key, value) in history.picMap) {
            if (key.isBlank() || value.isBlank()) continue
            val imageId = upsertSuperIslandImageBinding(history.id, key, value, now)
            if (imageId > 0) refs.add(SuperIslandHistoryImageEntity(history.id, key, imageId))
        }
        if (refs.isNotEmpty()) superIslandHistoryDao.upsertImages(refs)
    }

    /**
     * 根据特征ID和内容更新或插入超级岛历史记录
     * 相同特征ID但内容不同的记录会被保留
     */
    suspend fun upsertSuperIslandHistoryByFeatureAndContent(history: SuperIslandHistoryEntity) {
        superIslandHistoryDao.upsertByFeatureAndContent(history)
    }

    /**
     * 根据特征ID获取最新的超级岛历史记录
     */
    suspend fun getSuperIslandHistoryByFeatureId(featureId: String): List<SuperIslandHistoryEntity> = superIslandHistoryDao.getAllHistory().filter { it.featureId == featureId }

    /**
     * 清空所有超级岛历史记录
     */
    suspend fun clearSuperIslandHistory() {
        superIslandHistoryDao.clearAll()
        pruneUnreferencedSuperIslandImages()
    }

    /**
     * 按 id 获取完整的超级岛历史记录（包含 rawPayload），按需调用以避免一次性加载大字段
     */
    suspend fun getSuperIslandHistoryById(id: Long): SuperIslandHistoryEntity? = superIslandHistoryDao.getById(id)?.let { attachImages(listOf(it)).first() }

    /**
     * 获取指定 id 的 rawPayload（仅字符串），按需使用以减少内存峰值
     */
    suspend fun getRawPayloadById(id: Long): String? = superIslandHistoryDao.getRawPayloadById(id)

    /**
     * 删除旧的超级岛历史记录，只保留最新的指定数量记录
     */
    suspend fun deleteOldSuperIslandHistory(keepCount: Int) {
        superIslandHistoryDao.deleteOldestRecords(keepCount)
        // 被裁掉的历史留下的图片没有其他引用，一并回收
        pruneUnreferencedSuperIslandImages()
    }

    /**
     * 删除单条超级岛历史记录
     */
    suspend fun deleteSuperIslandHistory(history: SuperIslandHistoryEntity) {
        superIslandHistoryDao.delete(history)
    }

    /**
     * 按ID删除单条历史记录
     */
    suspend fun deleteSuperIslandHistoryById(id: Long) {
        superIslandHistoryDao.deleteById(id)
        pruneUnreferencedSuperIslandImages()
    }

    /**
     * 获取超级岛历史记录总数
     */
    suspend fun getSuperIslandHistoryCount(): Int = superIslandHistoryDao.getCount()

    // 超级岛图片去重相关方法

    private suspend fun upsertOrReuseImage(
        contentHash: String,
        data: String,
        lastUpdated: Long,
    ): Long {
        val existingId = superIslandImageDao.getImageIdByHash(contentHash)
        return if (existingId != null) {
            superIslandImageDao.touchImage(existingId, lastUpdated)
            existingId
        } else {
            val insertedId =
                superIslandImageDao.insertImage(
                    SuperIslandImageEntity(
                        contentHash = contentHash,
                        data = data,
                        lastUpdated = lastUpdated,
                    ),
                )
            if (insertedId == -1L) {
                superIslandImageDao.getImageIdByHash(contentHash) ?: -1L
            } else {
                insertedId
            }
        }
    }

    /**
     * 插入或复用图片并更新绑定，返回图片ID
     */
    suspend fun upsertSuperIslandImageBinding(
        packageName: String,
        imageKey: String,
        contentHash: String,
        data: String,
        lastUpdated: Long,
    ): Long {
        val imageId = upsertOrReuseImage(contentHash, data, lastUpdated)

        if (imageId > 0) {
            superIslandImageDao.upsertBinding(
                SuperIslandImageBindingEntity(
                    packageName = packageName,
                    imageKey = imageKey,
                    imageId = imageId,
                    lastUpdated = lastUpdated,
                ),
            )
        }

        return imageId
    }

    /**
     * 插入或复用图片，并把它绑定到一条历史记录的图片键上。
     *
     * 与按包名绑定的重载分开：历史条目按自身 id 归属图片，包名绑定服务的是
     * 「同一应用的图标跨条目复用」那条路径，两者互不覆盖。
     *
     * @param historyId 历史条目 id。
     * @param imageKey 图片键。
     * @param data 图片原文；同内容图片只存一份。
     * @param lastUpdated 本次写入时间。
     * @returns 图片行 id；写入失败时为 -1。
     */
    suspend fun upsertSuperIslandImageBinding(
        historyId: Long,
        imageKey: String,
        data: String,
        lastUpdated: Long,
    ): Long = upsertOrReuseImage(sha256(data), data, lastUpdated)

    /**
     * 插入或复用图片（无绑定）并返回图片ID
     */
    suspend fun upsertSuperIslandImage(
        contentHash: String,
        data: String,
        lastUpdated: Long,
    ): Long = upsertOrReuseImage(contentHash, data, lastUpdated)

    /**
     * 根据图片ID获取原始数据
     */
    suspend fun resolveSuperIslandImageById(imageId: Long): String? = superIslandImageDao.getImageDataById(imageId)

    /**
     * 根据包名与图片键获取原始数据
     */
    suspend fun resolveSuperIslandImageByBinding(
        packageName: String,
        imageKey: String,
    ): String? = superIslandImageDao.getImageDataByBinding(packageName, imageKey)

    /**
     * 删除已无历史引用的超级岛图片。
     *
     * 图片按内容哈希只存一行，存活条件是被历史引用。历史行合并、删除或裁剪后本方法回收其图片，
     * 避免旧图片长期占用存储——图片本体可达数十 KB，无主图片会让库迅速膨胀。
     *
     * @returns 删除的行数。
     */
    suspend fun pruneUnreferencedSuperIslandImages(): Int = superIslandImageDao.deleteUnreferencedImages()

    /**
     * 当前图片行数。
     *
     * 图片按内容哈希只存一行，行数即去重后的图片种类数；配合历史删除可验证回收是否生效。
     *
     * @returns 图片行数。
     */
    suspend fun getSuperIslandImageRowCount(): Int = superIslandImageDao.countImages()

    /**
     * 清理超级岛图片。
     *
     * 只回收没有任何历史引用的图片，不按时间或数量无差别裁剪：
     * 图片是历史条目的一部分，按 `lastUpdated` 保留最近 N 张会删掉仍在展示的图片。
     *
     * @returns 删除的行数。
     */
    suspend fun pruneSuperIslandImages(): Int = pruneUnreferencedSuperIslandImages()

    /**
     * 清空所有超级岛图片与绑定
     */
    suspend fun clearSuperIslandImages() {
        superIslandImageDao.clearAllBindings()
        superIslandImageDao.clearAllImages()
    }

    // 超级岛镜像过滤相关方法

    suspend fun getEnabledMirrorFilterPackages(): List<String> = superIslandMirrorFilterDao.getEnabledPackages().map { it.packageName }

    suspend fun getAllMirrorFilterPackages(): List<SuperIslandMirrorFilterEntity> = superIslandMirrorFilterDao.getAllPackages()

    suspend fun upsertMirrorFilterPackage(pkg: SuperIslandMirrorFilterEntity) {
        superIslandMirrorFilterDao.upsert(pkg)
    }

    suspend fun setMirrorFilterEnabled(
        packageName: String,
        enabled: Boolean,
    ) {
        superIslandMirrorFilterDao.setEnabled(packageName, enabled)
    }

    suspend fun deleteMirrorFilterPackage(packageName: String) {
        superIslandMirrorFilterDao.delete(packageName)
    }

    // 过滤名单相关方法

    suspend fun getBlackList(): List<BlackListEntryEntity> = filterListDao.getAllBlackList()

    suspend fun replaceBlackList(entries: List<BlackListEntryEntity>) {
        filterListDao.replaceBlackList(entries)
    }

    suspend fun getWhiteList(): List<WhiteListEntryEntity> = filterListDao.getAllWhiteList()

    suspend fun replaceWhiteList(entries: List<WhiteListEntryEntity>) {
        filterListDao.replaceWhiteList(entries)
    }

    suspend fun getLocalFilterEntries(): List<FilterEntryEntity> = filterListDao.getAllFilterEntries()

    suspend fun replaceLocalFilterEntries(entries: List<FilterEntryEntity>) {
        filterListDao.replaceFilterEntries(entries)
    }

    suspend fun getPackageGroups(): List<PackageGroupEntity> = filterListDao.getAllPackageGroups()

    suspend fun getPackageGroupItems(): List<PackageGroupItemEntity> = filterListDao.getAllPackageGroupItems()

    suspend fun replacePackageGroups(
        groups: List<PackageGroupEntity>,
        itemPackages: List<List<String>>,
    ) {
        filterListDao.replacePackageGroups(groups, itemPackages)
    }

    // 应用相关方法

    /**
     * 获取所有应用
     */
    fun getAllApps() = appDao.getAll()

    /**
     * 根据包名获取应用
     */
    suspend fun getAppByPackageName(packageName: String): AppEntity? = appDao.getByPackageName(packageName)

    /**
     * 按应用显示名反查应用（用于本机通知的应用名 → 远端包名映射）
     */
    suspend fun getAppByAppName(appName: String): AppEntity? = appDao.getByAppName(appName)

    /**
     * 批量根据包名获取应用
     */
    suspend fun getAppsByPackageNames(packageNames: List<String>): List<AppEntity> = appDao.getByPackageNames(packageNames)

    /**
     * 保存应用
     */
    suspend fun saveApp(app: AppEntity) {
        appDao.insert(app)
    }

    /**
     * 批量保存应用
     */
    suspend fun saveApps(apps: List<AppEntity>) {
        appDao.insertAll(apps)
    }

    /**
     * 删除应用
     */
    suspend fun deleteApp(app: AppEntity) {
        appDao.delete(app)
    }

    /**
     * 根据包名删除应用
     */
    suspend fun deleteAppByPackageName(packageName: String) {
        appDao.deleteByPackageName(packageName)
    }

    /**
     * 取指定来源设备登记过的应用关联（用于「历史出现过」的应用列表）。
     */
    suspend fun getAppDeviceLinks(deviceUuid: String): List<AppDeviceEntity> = appDeviceDao.getByDeviceUuid(deviceUuid).first()

    /**
     * 获取缺失图标的应用
     */
    fun getIconMissingApps() = appDao.getIconMissingApps()

    /**
     * 更新应用图标
     */
    suspend fun updateAppIcon(
        packageName: String,
        iconBytes: ByteArray,
    ) {
        appDao.updateIcon(packageName, iconBytes, System.currentTimeMillis())
    }

    /**
     * 标记应用图标为缺失
     */
    suspend fun markAppIconAsMissing(packageName: String) {
        appDao.markIconAsMissing(packageName, System.currentTimeMillis())
    }

    /**
     * 获取过期的应用数据
     */
    suspend fun getExpiredApps(expiryTime: Long): List<AppEntity> = appDao.getExpiredApps(expiryTime)

    // 应用设备关联相关方法

    /**
     * 根据包名获取应用设备关联
     */
    fun getAppDevicesByPackageName(packageName: String) = appDeviceDao.getByPackageName(packageName)

    /**
     * 批量根据包名获取应用设备关联
     */
    suspend fun getAppDevicesByPackageNames(packageNames: List<String>): List<AppDeviceEntity> = appDeviceDao.getByPackageNames(packageNames)

    /**
     * 根据设备UUID获取应用设备关联
     */
    fun getAppDevicesByDeviceUuid(deviceUuid: String) = appDeviceDao.getByDeviceUuid(deviceUuid)

    /**
     * 获取所有应用设备关联
     */
    fun getAllAppDeviceAssociations() = appDeviceDao.getAll()

    /**
     * 检查应用与设备是否存在关联
     */
    suspend fun checkAppDeviceAssociation(
        packageName: String,
        deviceUuid: String,
    ): AppDeviceEntity? = appDeviceDao.getByPackageNameAndDeviceUuid(packageName, deviceUuid)

    /**
     * 保存应用设备关联
     */
    suspend fun saveAppDeviceAssociation(appDevice: AppDeviceEntity) {
        appDeviceDao.insert(appDevice)
    }

    /**
     * 批量保存应用设备关联
     */
    suspend fun saveAppDeviceAssociations(appDevices: List<AppDeviceEntity>) {
        appDeviceDao.insertAll(appDevices)
    }

    /**
     * 删除应用设备关联
     */
    suspend fun deleteAppDeviceAssociation(appDevice: AppDeviceEntity) {
        appDeviceDao.delete(appDevice)
    }

    /**
     * 根据包名删除应用设备关联
     */
    suspend fun deleteAppDeviceAssociationsByPackageName(packageName: String) {
        appDeviceDao.deleteByPackageName(packageName)
    }

    /**
     * 根据设备UUID删除应用设备关联
     */
    suspend fun deleteAppDeviceAssociationsByDeviceUuid(deviceUuid: String) {
        appDeviceDao.deleteByDeviceUuid(deviceUuid)
    }

    /**
     * 根据包名和设备UUID删除应用设备关联
     */
    suspend fun deleteAppDeviceAssociation(
        packageName: String,
        deviceUuid: String,
    ) {
        appDeviceDao.deleteByPackageNameAndDeviceUuid(packageName, deviceUuid)
    }

    /** 判断是否为「表不存在」错误：迁移已完成后访问临时表属幂等场景。 */
    private fun SQLiteException.isNoSuchTable(): Boolean = message?.contains("no such table", ignoreCase = true) == true
}

/** 旧 devices 表迁移行（MIGRATION_8_9 → device_migration 临时表） */
data class DeviceMigrationRow(
    val uuid: String,
    val publicKey: String,
    val sharedSecret: String,
    val isAccepted: Boolean,
    val displayName: String,
    val lastIp: String,
    val lastPort: Int,
)
