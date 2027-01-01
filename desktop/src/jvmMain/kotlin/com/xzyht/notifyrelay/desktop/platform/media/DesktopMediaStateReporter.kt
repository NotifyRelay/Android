package com.xzyht.notifyrelay.desktop.platform.media

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.data.AppPreferences
import com.xzyht.notifyrelay.data.prefBoolean
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.media.MediaSessionSnapshot
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

/**
 * 桌面端本机媒体状态上报。
 *
 * 按「换曲」、固定周期与位置显著漂移触发全量状态推送，经 Rust 合并引擎发给在线设备；
 * 会话结束或关闭上报开关时只发送一次结束标记。
 */
internal class DesktopMediaStateReporter(
    private val onlineDevices: () -> List<DeviceInfo>,
    /** 向指定设备推送本机媒体全量状态；`isEnd` 为真表示会话已结束。返回是否已入队。 */
    private val sendMediaState: (DeviceInfo, String, Boolean) -> Boolean,
) {
    private companion object {
        const val TAG = "DesktopMedia"

        /** 与 Android 同键：上报本机媒体状态的总开关。 */
        const val KEY_SEND_ENABLED = "send_media_notifications_enabled"

        /**
         * 状态上报的固定周期。
         *
         * 与 Rust 媒体心跳（6s）一致：进度本身由接收端按本地时钟推进，
         * 这里定期刷新只是重发计时基准，避免长曲目累积偏差。
         */
        const val PUSH_INTERVAL_MS = 6_000L
    }

    /** 上一次上报的曲目签名（标题 + 艺术家 + 总时长）：变化即视为换曲。 */
    @Volatile
    private var lastPushedTrack: String? = null

    /** 上一次上报的时刻（毫秒）：固定周期的基准。 */
    @Volatile
    private var lastPushedAt: Long = 0L

    /** 是否已上报过本机会话：用于判定「从有到无」并发出结束标记。 */
    @Volatile
    private var localStatePublished: Boolean = false

    /** 是否上报本机媒体状态；默认开启。 */
    fun isSendEnabled(): Boolean = AppPreferences.get(prefBoolean(KEY_SEND_ENABLED), true)

    /**
     * 上报本机会话。
     *
     * 触发条件：曲目签名变化（换曲）、距上次上报已满 [PUSH_INTERVAL_MS]，
     * 或本轮读数显著偏离推算值（[force]，见 PlaybackDriftGuard）；
     * 会话结束只上报一次结束标记。
     */
    fun publishLocalState(
        mapped: MediaSessionSnapshot?,
        force: Boolean = false,
    ) {
        if (!isSendEnabled()) {
            if (localStatePublished) {
                publishEnd()
            }
            return
        }
        if (mapped == null) {
            if (localStatePublished) publishEnd()
            return
        }
        // 换曲判定用歌曲身份：歌词在标题的应用其标题每句都变，按标题会逐句上报
        val signature =
            mapped.songKey
                ?: listOf(
                    mapped.title.orEmpty(),
                    mapped.artist.orEmpty(),
                    (mapped.durationMs ?: 0L).toString(),
                ).joinToString("\u0001")
        val now = System.currentTimeMillis()
        val changed = signature != lastPushedTrack
        val due = now - lastPushedAt >= PUSH_INTERVAL_MS
        if (!changed && !due && !force) return

        val content = buildMediaFullContent(mapped)
        var enqueued = false
        onlineDevices().forEach { device ->
            val ok = sendMediaState(device, content, false)
            enqueued = enqueued || ok
            if (!ok) Logger.w(TAG, "本机媒体状态上报失败: 设备=" + device.displayName)
        }
        if (enqueued) {
            lastPushedTrack = signature
            lastPushedAt = now
            localStatePublished = true
        }
    }

    /** 上报会话结束标记；成功后清空上报状态，避免重复发送。 */
    private fun publishEnd() {
        var enqueued = false
        onlineDevices().forEach { device ->
            val ok = sendMediaState(device, "{}", true)
            enqueued = enqueued || ok
        }
        if (enqueued) {
            lastPushedTrack = null
            lastPushedAt = 0L
            localStatePublished = false
        }
    }

    /**
     * 组装媒体全量状态。
     *
     * 进度按超级岛计时器口径表达（`timerWhen`/`timerTotal`/`timerSystemCurrent`/`timerType`），
     * 与 Android 侧同一套字段：接收端据此在本地推进，发送端不按进度高频推送。
     */
    private fun buildMediaFullContent(snapshot: MediaSessionSnapshot): String {
        val pkg = snapshot.packageName.orEmpty()
        val now = System.currentTimeMillis()
        // 位置是在 [MediaSessionSnapshot.sampledAtMs] 采样并推算到那一刻的：
        // 计时字段必须用同一个时刻，否则对端会把位置错配到更晚的基准上
        val sampledAt = snapshot.sampledAtMs.takeIf { it > 0L } ?: now
        val position = snapshot.positionMs
        val total = snapshot.durationMs
        return buildJsonObject {
            put("packageName", JsonPrimitive(pkg))
            put("appName", JsonPrimitive(pkg))
            put("title", JsonPrimitive(snapshot.title.orEmpty()))
            put("text", JsonPrimitive(snapshot.artist.orEmpty()))
            put("coverUrl", JsonPrimitive(snapshot.coverUrl.orEmpty()))
            // 歌曲身份随报文下发：对端据此判定换曲，不受歌词滚动影响
            snapshot.songKey?.takeIf { it.isNotBlank() }?.let { put("songKey", JsonPrimitive(it)) }
            put("time", JsonPrimitive(now))
            put("isPlaying", JsonPrimitive(snapshot.isPlaying))
            if (position != null && position >= 0L && total != null && total > 0L) {
                put("timerType", JsonPrimitive(if (snapshot.isPlaying) 1 else 2))
                put("timerWhen", JsonPrimitive(sampledAt - position))
                put("timerTotal", JsonPrimitive(total))
                put("timerSystemCurrent", JsonPrimitive(sampledAt))
            }
        }.toString()
    }
}
