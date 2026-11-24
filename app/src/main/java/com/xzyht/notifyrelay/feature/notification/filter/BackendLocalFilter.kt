package com.xzyht.notifyrelay.feature.notification.filter

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.service.notification.StatusBarNotification
import com.xzyht.notifyrelay.feature.device.model.NotificationTextReader
import kotlinx.coroutines.runBlocking
import notifyrelay.base.log.Logger
import notifyrelay.data.filter.LocalFilterRepository
import notifyrelay.domain.feature.appslist.AppLabelPortRegistry
import notifyrelay.domain.feature.notification.filter.FilterEntry
import notifyrelay.domain.feature.notification.filter.LocalForwardPortRegistry

/**
 * 本机通知过滤判定（Android 侧）。
 *
 * 条目与开关的读写位于公共端 [LocalFilterRepository]；「是否应转发」的规则由 Rust core
 * 判定，本类只负责从 [StatusBarNotification] 取出判定所需字段（含常驻、重要性等
 * 只在平台侧可读的标志），以及为通知监听服务的同步回调提供的阻塞兜底。
 */
object BackendLocalFilter {
    /** 自身应用标识，与 core `notify_forward::SELF_INDICATOR` 同义：用于判断是否需要取应用名。 */
    private const val SELF_INDICATOR = "notifyrelay"

    /** 过滤本应用通知。 */
    var filterSelf: Boolean
        get() = LocalFilterRepository.filterSelf
        set(value) {
            LocalFilterRepository.filterSelf = value
        }

    /** 过滤持久化（常驻）通知。 */
    var filterOngoing: Boolean
        get() = LocalFilterRepository.filterOngoing
        set(value) {
            LocalFilterRepository.filterOngoing = value
        }

    /** 过滤无标题或无内容通知。 */
    var filterNoTitleOrText: Boolean
        get() = LocalFilterRepository.filterNoTitleOrText
        set(value) {
            LocalFilterRepository.filterNoTitleOrText = value
        }

    /** 过滤重要性为无的通知。 */
    var filterImportanceNone: Boolean
        get() = LocalFilterRepository.filterImportanceNone
        set(value) {
            LocalFilterRepository.filterImportanceNone = value
        }

    /** 内置关键词集合。 */
    fun getBuiltinKeywords(): Set<String> = LocalFilterRepository.builtinKeywords()

    /** 默认包名过滤集合。 */
    fun getDefaultPackageFilters(): Set<String> = LocalFilterRepository.defaultPackageFilters()

    /** 全部过滤条目。 */
    suspend fun getFilterEntries(context: Context): Set<FilterEntry> = LocalFilterRepository.entries()

    /** 已启用的过滤条目。 */
    suspend fun getEnabledFilterEntries(context: Context): Set<FilterEntry> = LocalFilterRepository.enabledEntries()

    /** 设置条目启用状态。 */
    suspend fun setFilterEntryEnabled(
        context: Context,
        entry: FilterEntry,
        enabled: Boolean,
    ) = LocalFilterRepository.setEntryEnabled(entry, enabled)

    /** 新增条目。 */
    suspend fun addFilterEntry(
        context: Context,
        keyword: String,
        packageName: String,
    ) = LocalFilterRepository.addEntry(keyword, packageName)

    /** 删除条目。 */
    suspend fun removeFilterEntry(
        context: Context,
        keyword: String,
        packageName: String,
    ) = LocalFilterRepository.removeEntry(keyword, packageName)

    /**
     * 判断本机通知是否应该被转发（suspend 版本，热路径仅一次查询）。
     *
     * 自身通知、启用条目命中与标题或正文为空由 Rust core 判定；常驻与重要性为无
     * 依赖通知对象与服务查询，仍在平台侧先行短路。
     *
     * @param isFromPeriodicCheck 是否来自定时检查，避免调试日志刷屏
     */
    suspend fun shouldForward(
        sbn: StatusBarNotification,
        context: Context,
        isFromPeriodicCheck: Boolean = false,
    ): Boolean {
        val flags = sbn.notification.flags
        val title = NotificationTextReader.getStringCompat(sbn.notification.extras, "android.title") ?: ""
        // 使用 getNotificationTextWithVerifyCode 读取文本，优先读取 verify_code 字段
        val text = NotificationTextReader.getNotificationTextWithVerifyCode(sbn) ?: ""
        if (!isFromPeriodicCheck) {
            val titlePreview = if (title.length > 10) title.take(10) + "..." else title
            Logger.v("NotifyRelay-Filter", "shouldForward: packageName='" + sbn.packageName + "', titlePreview='" + titlePreview + "'")
        }

        // 持久化/前台服务过滤
        if (LocalFilterRepository.filterOngoing) {
            val isOngoing = sbn.isOngoing || (flags and Notification.FLAG_ONGOING_EVENT) != 0 || (flags and 0x00000200) != 0
            if (isOngoing) return false
        }

        if (LocalFilterRepository.filterImportanceNone) {
            val channelId = sbn.notification.channelId
            if (channelId != null) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val channel = nm.getNotificationChannel(channelId)
                if (channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE) return false
            }
        }

        // 自身通知、启用条目命中与空字段：唯一实现在 core。
        val port = LocalForwardPortRegistry.current ?: return true
        val filterSelf = LocalFilterRepository.filterSelf
        // 自身判定同时看包名与应用名：应用名取通知所属应用的显示名。
        // 包名已含自身标识时不必再查标签，标签查询会落到包管理器。
        val isSelfPackage = sbn.packageName.contains(SELF_INDICATOR, ignoreCase = true)
        val appName = if (filterSelf && !isSelfPackage) AppLabelPortRegistry.current?.labelOf(sbn.packageName).orEmpty() else ""
        val entries = LocalFilterRepository.enabledEntries().map { entry -> entry.keyword to entry.packageName }
        return port.shouldForward(
            filterSelf = filterSelf,
            filterNoTitleOrText = LocalFilterRepository.filterNoTitleOrText,
            packageName = sbn.packageName,
            appName = appName,
            title = title,
            text = text,
            entries = entries,
        ) ?: true
    }

    /**
     * 同步兜底版本：供 NotificationListenerService 的非挂起回调使用。
     *
     * 仅在无法改造为协程的同步入口使用，新代码应优先调用 suspend 版本。
     */
    fun shouldForwardBlocking(
        sbn: StatusBarNotification,
        context: Context,
        isFromPeriodicCheck: Boolean = false,
    ): Boolean = runBlocking { shouldForward(sbn, context, isFromPeriodicCheck) }
}
