package com.xzyht.notifyrelay.domain.feature.notification.superisland.replica

/**
 * 超级岛复刻展示的时限契约（两端唯一来源）。
 *
 * 时限以「来源存活期间最长可能的报文间隔」为参照。来源存在时有两类报文：
 * 内容变化推送，以及按保活周期重发的同内容保活包；展示侧的撤回时限必须**长于**这个间隔，
 * 否则来源仍在也会先撤一次，表现为胶囊周期性消失再出现。关闭侧的屏蔽窗口则必须**覆盖**
 * 内容重发的采样周期，否则关闭后下一轮刷新把已关闭的条目又拉起来。
 */
object ReplicaTiming {
    /**
     * 来源刷新周期：通知监听服务定时拉取活跃通知的间隔。
     *
     * 媒体通知不参与已处理缓存去重，只要来源通知仍在通知栏，每轮都会重新走一次展示。
     * 关闭屏蔽窗口以它为参照。
     */
    const val SOURCE_REFRESH_INTERVAL_MS = 30_000L

    /**
     * 展示兜底撤回时限，以「最近一次收到该来源报文」起算。
     *
     * 媒体条目：长于刷新周期，稳态下每次刷新先重置计时器而不撤回。
     *
     * 非媒体条目：来源存在期间同样会收到保活重发的同内容报文，撤回时限只需长于保活周期；
     * 停止收到报文一个时限后回收。
     */
    const val MEDIA_VIEW_TTL_MS = 45_000L

    /** 非媒体条目的展示时限：一次性展示，停止收到报文后按此回收。 */
    const val NON_MEDIA_VIEW_TTL_MS = 12_000L

    /** 关闭后的屏蔽窗口：须覆盖刷新周期。 */
    const val CLOSED_SOURCE_TTL_MS = SOURCE_REFRESH_INTERVAL_MS + 15_000L

    /** 用户主动隐藏后的静默窗口。 */
    const val BLOCKED_INSTANCE_TTL_MS = 15_000L

    /** 超级岛展开态的持续时间；超时后收起为摘要胶囊。 */
    const val EXPANDED_DURATION_MS = 3_000L

    /**
     * 取某类业务条目的展示时限。
     *
     * @param isMedia 是否媒体类；媒体须长于刷新周期，否则每轮刷新前先撤回一次。
     */
    fun viewTtlMs(isMedia: Boolean): Long = if (isMedia) MEDIA_VIEW_TTL_MS else NON_MEDIA_VIEW_TTL_MS
}
