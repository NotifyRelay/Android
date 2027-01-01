package com.xzyht.notifyrelay.feature.notification

import com.xzyht.notifyrelay.data.database.entity.NotificationRecordEntity
import com.xzyht.notifyrelay.data.database.repository.DatabaseRepository
import com.xzyht.notifyrelay.domain.sync.notification.data.NotificationRecordDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class NotificationRecordStore private constructor() {
    // 数据库仓库实例
    private val repository = DatabaseRepository.getInstance().notificationRecordDao

    // 转换方法：将旧的NotificationRecordDto转换为新的Room实体
    private fun convertToRoomEntity(
        old: NotificationRecordDto,
        deviceUuid: String,
    ): NotificationRecordEntity {
        val groupPackage = DatabaseRepository.getInstance().notificationRepository.resolveGroupPackage(old.packageName)
        return NotificationRecordEntity(
            key = old.key,
            deviceUuid = deviceUuid,
            packageName = old.packageName,
            groupPackage = groupPackage,
            appName = old.appName,
            title = old.title,
            text = old.text,
            time = old.time,
        )
    }

    // 转换方法：将新的Room实体转换为旧的NotificationRecordEntity
    private fun convertFromRoomEntity(new: NotificationRecordEntity): NotificationRecordDto =
        NotificationRecordDto(
            key = new.key,
            packageName = new.packageName,
            appName = new.appName,
            title = new.title,
            text = new.text,
            time = new.time,
            device = new.deviceUuid,
        )

    internal suspend fun readAll(device: String): MutableList<NotificationRecordDto> {
        val deviceUuid = if (device == "local") "本机" else device
        return withContext(Dispatchers.IO) {
            repository.getByDevice(deviceUuid)
        }.map { convertFromRoomEntity(it) }.toMutableList()
    }

    internal suspend fun writeAll(
        list: List<NotificationRecordDto>,
        device: String,
    ) {
        val deviceUuid = if (device == "local") "本机" else device
        withContext(Dispatchers.IO) {
            val roomEntities = list.map { convertToRoomEntity(it, deviceUuid) }
            repository.insertAll(roomEntities)
        }
    }

    suspend fun insert(record: NotificationRecordDto) {
        val deviceUuid = if (record.device == "local") "本机" else record.device
        val roomEntity = convertToRoomEntity(record, deviceUuid)
        repository.insert(roomEntity)
    }

    suspend fun getAll(device: String): List<NotificationRecordDto> {
        val deviceUuid = if (device == "local") "本机" else device
        return repository
            .getByDevice(deviceUuid)
            .map { convertFromRoomEntity(it) }
            .sortedByDescending { it.time }
    }

    companion object {
        @Volatile
        private var instance: NotificationRecordStore? = null

        fun getInstance(): NotificationRecordStore =
            instance ?: synchronized(this) {
                instance ?: NotificationRecordStore().also { instance = it }
            }
    }
}
