package com.xzyht.notifyrelay.domain.feature.notification.superisland.replica

/**
 * 超级岛条目的存活判定（两端唯一实现）。
 *
 * 展示侧的「该消失了」只有一条口径：从最近一次**收到该来源报文**的时刻起算，超过该业务类型的时限即过期。
 * 对端在来源仍存在时按保活周期重发同一份内容，这些重发不改变内容但证明来源仍在，因此同样推进存活时刻。
 * 内容是否变化只决定重新展开与计时器基准，见 [ReplicaTiming] 与桌面端的 `SuperIslandEntry`。
 *
 * 时限取值见 [ReplicaTiming.viewTtlMs]。
 */
object ReplicaExpiry {
    /**
     * 下一条目是否已过展示时限。
     *
     * @param lastSeenAtMs 最近一次收到该来源报文的时刻（毫秒）：内容变化与同内容保活都算
     * @param isMedia 是否媒体类业务
     * @param nowMs 当前时刻（毫秒）
     */
    fun isExpired(
        lastSeenAtMs: Long,
        isMedia: Boolean,
        nowMs: Long,
    ): Boolean = nowMs - lastSeenAtMs > ReplicaTiming.viewTtlMs(isMedia)

    /**
     * 距离该条目过期还剩多少毫秒；已过期时为 0。
     *
     * 供单循环驱动方计算下次唤醒时刻，避免固定周期轮询带来的相位误差。
     */
    fun remainingMs(
        lastSeenAtMs: Long,
        isMedia: Boolean,
        nowMs: Long,
    ): Long = (lastSeenAtMs + ReplicaTiming.viewTtlMs(isMedia) - nowMs).coerceAtLeast(0L)
}
