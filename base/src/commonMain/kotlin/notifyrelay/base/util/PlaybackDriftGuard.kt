package notifyrelay.base.util

/**
 * 采样位置与推算位置的偏离判定。

 * 发送端按计时器口径低频推送，接收端据此在本地推进；两者在稳态下只会缓慢累积误差。
 * 但平台读数会因播放器内部跳转、缓冲、变速等原因突然偏离推算值，
 * 若只依赖固定间隔重发，对端要等满一个周期才能纠正。
 *
 * 本判定给出「是否需要立即补发一次」的口径：偏离超过阈值即视为需要纠正。
 * 两端共用同一实现，避免各自定义阈值。
 */
object PlaybackDriftGuard {
    /**
     * 偏离阈值（毫秒）。
     *
     * 取 1 秒：低于此值的差异会被对端误差与采样抖动掩盖，
     * 高于此值用户已能在进度条上看出错位。
     */
    const val DRIFT_THRESHOLD_MS = 1_000L

    /**
     * 判断实际位置是否已显著偏离推算位置。
     *
     * @param sampledPositionMs 本轮平台读数（毫秒）；未知传负数
     * @param predictedPositionMs 按上一次基准推算到同一时刻的位置（毫秒）
     * @return 需要立即补发时为 true
     */
    fun needsResync(
        sampledPositionMs: Long,
        predictedPositionMs: Long,
    ): Boolean {
        if (sampledPositionMs < 0L || predictedPositionMs < 0L) return false
        return kotlin.math.abs(sampledPositionMs - predictedPositionMs) >= DRIFT_THRESHOLD_MS
    }
}
