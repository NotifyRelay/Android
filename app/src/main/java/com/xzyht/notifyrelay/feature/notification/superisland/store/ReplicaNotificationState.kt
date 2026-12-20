package com.xzyht.notifyrelay.feature.notification.superisland.store

import android.app.NotificationManager
import android.content.Context
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.base.util.text.sha256
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * 超级岛展示与通知投递的派生状态登记表。
 *
 * 按 sourceId 保存展示版本、最近接受的展示内容标识、通知内容指纹与上次发送所用的注入模式。
 * 这些状态可由入站载荷重新生成，通道切换清空映射时一并清理；远端载荷本身由 [SuperIslandSourceStore] 持有。
 */
internal object ReplicaNotificationState {
    private const val TAG = "超级岛映射管理"

    private val sourceVersions = ConcurrentHashMap<String, AtomicLong>()

    // 最近一次被接受的展示内容标识（sourceId → 标识）。
    // 关闭时据此区分「同一份内容被刷新周期重复驱动」与「来源真正换了内容」：
    // 前者必须继续被关闭窗口挡住，后者应允许重新展示。
    val lastShownContentKeys = ConcurrentHashMap<String, String>()

    // 上次成功发出的系统通知内容指纹（sourceId → 指纹）。
    // 保活包内容无变更时跳过 notify()，仅重置内部撤回计时器；通知撤回时同步清理，保证撤回后会重新发出
    val lastNotificationFingerprints = ConcurrentHashMap<String, String>()

    // 每个 sourceId 上次发送通知时所用的注入模式（存 SpecInjectionMode.ordinal）。
    // 注入模式决定通知走「超级岛通道」还是「Live Updates 通道」（两者通知 id 与渲染方式均不同），
    // 模式切换后必须重发，否则旧通知会残留并与新通知并存。
    val sourceIdToInjectionMode = ConcurrentHashMap<String, Int>()

    /**
     * 指纹命中时用于二次确认：此前发出的通知是否确实仍在本应用的活动通知中。
     *
     * 若上次 notify 被系统拦下（焦点通知膨胀失败 / 鉴权未就绪等）或通知已被撤回，
     * 则不应跳过刷新，否则后续保活包与重复触发将永远不再重发。
     */
    fun isAnyNotificationActive(
        context: Context,
        ids: List<Int>?,
    ): Boolean =
        !ids.isNullOrEmpty() &&
            try {
                val notificationManager =
                    context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val ownPackage = context.packageName
                notificationManager.activeNotifications.any { sbn -> sbn.packageName == ownPackage && sbn.id in ids }
            } catch (e: Exception) {
                Logger.w(TAG, "查询活动通知失败: ${e.message}")
                false
            }

    /**
     * 计算通知内容指纹：注入模式 + 标题 + 正文 + paramV2Raw + 图片映射。
     *
     * 注入模式必须参与指纹：不同模式走不同通道（超级岛 / Live Updates），
     * 渲染结果与通知 id 均不同；若模式变化而指纹不变，canSkipRefresh 会误判为
     * 「内容无变更」而跳过重发，导致切换注入模式后通知不更新。
     *
     * @param injectionModeOrdinal 当前注入模式序号（`SuperIslandConfigUtils.SpecInjectionMode`）
     */
    fun computeNotificationFingerprint(
        title: String?,
        text: String?,
        paramV2Raw: String?,
        picMap: Map<String, String>?,
        injectionModeOrdinal: Int = -1,
    ): String {
        val pics =
            picMap
                ?.entries
                ?.sortedBy { it.key }
                ?.joinToString(",") { "${it.key}=${it.value}" }
                .orEmpty()
        val input =
            injectionModeOrdinal.toString() + "\u0001" +
                title.orEmpty() + "\u0001" + text.orEmpty() + "\u0001" + paramV2Raw.orEmpty() + "\u0001" + pics
        return sha256(input)
    }

    /** 分配指定来源的下一个展示版本号。 */
    fun nextVersion(sourceId: String): Long = sourceVersions.computeIfAbsent(sourceId) { AtomicLong(0) }.incrementAndGet()

    /** 指定版本号是否仍为该来源的最新展示版本。 */
    fun isLatestVersion(
        sourceId: String,
        version: Long,
    ): Boolean = sourceVersions[sourceId]?.get() == version

    /** 清除指定来源的版本、展示内容标识、内容指纹与注入模式。 */
    fun clearSource(sourceId: String) {
        sourceVersions.remove(sourceId)
        lastShownContentKeys.remove(sourceId)
        lastNotificationFingerprints.remove(sourceId)
        sourceIdToInjectionMode.remove(sourceId)
    }

    /** 清空全部派生状态（关闭远端显示 / 通道切换时使用）。 */
    fun clearAll() {
        sourceVersions.clear()
        lastShownContentKeys.clear()
        lastNotificationFingerprints.clear()
        sourceIdToInjectionMode.clear()
    }
}
