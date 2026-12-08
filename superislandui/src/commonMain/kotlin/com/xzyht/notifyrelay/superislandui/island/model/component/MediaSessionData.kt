package com.xzyht.notifyrelay.superislandui.island.model.component

import com.xzyht.notifyrelay.base.util.time.PlaybackProgressSource
import com.xzyht.notifyrelay.base.util.time.nowMillis

// 媒体会话快照：字段均为平台无关数据，时间戳默认值取跨源集的当前时间。
data class MediaSessionData(
    val packageName: String,
    val appName: String?,
    val title: String,
    val text: String,
    val coverUrl: String?,
    val appIconUrl: String? = null,
    val deviceName: String,
    val timestamp: Long = nowMillis(),
    /** 采样时的播放位置（毫秒）；null 表示无进度信息。 */
    override val positionMs: Long? = null,
    /** 曲目总时长（毫秒）；null 表示未知或直播。 */
    override val durationMs: Long? = null,
    /** 是否正在播放。 */
    override val isPlaying: Boolean = false,
    /** 上面 [positionMs] 的采样时刻（epoch 毫秒）；0 表示未标注，按不推进处理。 */
    override val sampledAtMs: Long = 0L,
) : PlaybackProgressSource
