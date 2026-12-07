package com.xzyht.notifyrelay.data

import com.xzyht.notifyrelay.data.platform.LegacyStoragePortRegistry

/**
 * 旧通知记录文件的读取入口。
 *
 * 文件本身由平台侧提供（Android 为 `filesDir`，JVM 为调用方指定的目录），
 * 本对象只负责列出这些文件，解析与平台无关。
 */
object PersistenceManager {
    /** 获取所有旧通知记录文件名。 */
    fun getAllNotificationFiles(): List<String> = LegacyStoragePortRegistry.current?.listNotificationRecordFiles() ?: emptyList()
}
