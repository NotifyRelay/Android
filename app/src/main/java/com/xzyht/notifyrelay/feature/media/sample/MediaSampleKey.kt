package com.xzyht.notifyrelay.feature.media.sample

/**
 * 媒体采样去重键。

 * 决定「这次采样是否需要向上游报一次」。除元数据与播放态外，位置也参与判定：
 * 拖动进度条不改变标题、歌手、时长、封面与播放态，若位置不参与，
 * 跳转将被判为重复而整条丢弃，接收端永远看不到新的进度。
 *
 * 位置按固定粒度量化后再参与：平台可能给出细微抖动的位置读数，
 * 逐毫秒参与会让每秒都产生新键，退化成高频上报。
 */
internal object MediaSampleKey {
    /** 位置参与去重的量化粒度（毫秒）。 */
    const val POSITION_GRANULARITY_MS = 1_000L

    /**
     * 构造去重键。
     *
     * @param positionMs 采样位置；未知传负数，此时不参与位置比较
     */
    fun of(
        title: String?,
        artist: String?,
        packageName: String?,
        durationMs: Long,
        artHash: Int,
        playbackState: Int?,
        positionMs: Long,
    ): Int {
        val positionBucket =
            if (positionMs < 0L) -1L else positionMs / POSITION_GRANULARITY_MS
        return listOf(
            title,
            artist,
            packageName,
            durationMs,
            artHash,
            playbackState,
            positionBucket,
        ).hashCode()
    }
}
