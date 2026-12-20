package com.xzyht.notifyrelay.base

/**
 * 超级岛参数中随时间推进、不构成新事件的重发字段。
 *
 * 这些字段的生命周期跟随同一次活动：进度条每前进一格、计时误差每校准一次，发送端就会重发整包。
 * 它们不改变「发生了什么」，因此不参与历史条目的事件身份判定；字段定义见
 * [超级岛模板库](../Docs/参考/超级岛/模板库.md)。
 *
 * 路径表达式语法：段之间用 `.` 分隔，`*` 匹配数组元素或对象的任意子键。
 * 例如 `actions.*.progressInfo.progress` 覆盖每个进度按钮各自的进度。
 */
object SuperIslandVolatileFields {
    /**
     * 随活动推进变化的字段路径。
     *
     * 计时起点 `timerWhen`、总时长 `timerTotal` 与计时类型 `timerType` 不在其中：
     * 它们一旦改变即为另一次计时事件。
     */
    val PATHS: List<String> =
        listOf(
            // 进度组件与多节点进度
            "progressInfo.progress",
            "multiProgressInfo.progress",
            // 进度按钮
            "actions.*.progressInfo.progress",
            // 进度文本组件
            "progressTextInfo.progressInfo.progress",
            // 计时误差（计时起点的校准值，不改变事件身份）
            "timerSystemCurrent",
            // 岛屿各分区的进度（精确路径未知，按后缀匹配）
            "*.progressInfo.progress",
        )

    /** 参与归一化的占位值；仅用于指纹计算，不写入历史。 */
    const val PLACEHOLDER = "\u0000"
}
