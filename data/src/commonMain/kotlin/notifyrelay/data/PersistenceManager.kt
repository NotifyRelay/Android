package notifyrelay.data

import notifyrelay.data.platform.LegacyStoragePortRegistry

/**
 * 旧通知记录文件的读取入口。
 *
 * 文件本身由平台侧提供（Android 为 `filesDir`，JVM 为调用方指定的目录），
 * 本对象只负责「按设备名定位文件 + 解析 JSON」，与平台无关。
 */
object PersistenceManager {
    /** 通知记录文件名前缀（实际文件名格式为：前缀 + 安全化设备名 + 后缀）。 */
    private const val NOTIFICATION_RECORDS_PREFIX = "notification_records_"

    /** 通知记录文件名的后缀（JSON 文件）。 */
    private const val NOTIFICATION_RECORDS_SUFFIX = ".json"

    /** 设备 UUID 存储键。 */
    private const val DEVICE_UUID_KEY = "device_uuid"

    /** 设备标识安全化为文件名：中文「本机」用 local 替换，其他非法字符替换为下划线。 */
    private fun safeDeviceName(device: String): String = if (device == "本机") "local" else device.replace(Regex("[^a-zA-Z0-9_]"), "_")

    /** 设备对应的旧通知记录文件名。 */
    fun notificationFileName(device: String): String = NOTIFICATION_RECORDS_PREFIX + safeDeviceName(device) + NOTIFICATION_RECORDS_SUFFIX

    /** 获取所有旧通知记录文件名。 */
    fun getAllNotificationFiles(): List<String> = LegacyStoragePortRegistry.current?.listNotificationRecordFiles() ?: emptyList()
}
