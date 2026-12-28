package com.xzyht.notifyrelay.desktop.platform.media

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.base.util.time.PlaybackPositionTracker
import com.xzyht.notifyrelay.desktop.platform.WinBridgeNative
import com.xzyht.notifyrelay.domain.feature.media.MediaSessionSnapshot
import com.xzyht.notifyrelay.domain.feature.media.MiPlayAudioPortRegistry
import com.xzyht.notifyrelay.domain.feature.media.lyric.SongRecognizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * 桌面端本机会话轮询。
 *
 * 原生桥只提供读取接口、无变更事件，故按固定间隔取快照：
 * 经 [DesktopMediaSessionSource] 读取系统媒体会话，推算播放位置、识别歌曲身份后
 * 写入 [store]，再交给 [reporter] 决定是否上报。
 */
internal class DesktopLocalMediaSessionPoller(
    private val store: DesktopMediaSessionStore,
    private val reporter: DesktopMediaStateReporter,
    /** 读到外部本机会话后的回调；由端口决定接收端活跃时是否覆盖。 */
    private val onSession: (MediaSessionSnapshot?, Boolean) -> Unit = { snapshot, drifted ->
        store.updateLocal(snapshot)
        reporter.publishLocalState(snapshot, force = drifted)
    },
) {
    private companion object {
        const val TAG = "DesktopMedia"

        /** 会话轮询间隔：原生桥只提供读取接口，无变更事件，故周期取快照。 */
        const val POLL_INTERVAL_MS = 1_000L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 本机会话的单曲识别器：与接收侧同一套口径，歌词在标题时不会误判换歌。 */
    private val recognizer = SongRecognizer()

    /** 本机播放位置推算：原生桥只给快照，播放中需按经过时间推进（与安卓共用公共实现）。 */
    private val playbackPosition = PlaybackPositionTracker()

    private var pollJob: Job? = null

    /** 启动本机会话轮询。 */
    fun start() {
        if (pollJob != null) return
        if (!WinBridgeNative.available) {
            Logger.w(TAG, "WinBridge 不可用，媒体会话不刷新")
            return
        }
        pollJob =
            scope.launch {
                while (true) {
                    refresh()
                    delay(POLL_INTERVAL_MS.milliseconds)
                }
            }
    }

    /** 停止轮询。 */
    fun stop() {
        pollJob?.cancel()
        pollJob = null
    }

    /** 读取一次本机会话并更新状态。 */
    private fun refresh() {
        MiPlayAudioPortRegistry.current?.refresh()
        val snapshot =
            DesktopMediaSessionSource.read()?.takeUnless {
                DesktopSystemMediaControl.isOwnPublishedText(it.title, it.artist)
            }
        val readAt = System.currentTimeMillis()
        // 原生桥的位置是快照：按经过时间推进到本次读数时刻，
        // 否则每轮上报都会把接收端的基准重置回旧位置
        val estimatedPosition =
            playbackPosition.estimate(
                reportedPositionMs = snapshot?.positionMs ?: -1L,
                playing = snapshot?.playing == true,
                nowMs = readAt,
            )
        // 本轮读数显著偏离推算值时立即补发：等固定间隔会让对端错位一整个周期
        val drifted = playbackPosition.driftedThisRound
        if (snapshot == null) playbackPosition.reset()
        val mapped =
            snapshot?.let {
                val sourceAppId = it.sourceAppId.orEmpty()
                val songKey =
                    synchronized(recognizer) {
                        recognizer
                            .observe(
                                sourceKey = sourceAppId,
                                title = it.title.orEmpty(),
                                artist = it.artist.orEmpty(),
                                durationMs = it.durationMs,
                                mediaId = "",
                                positionMs = estimatedPosition,
                                nowMs = readAt,
                            ).songKey
                    }
                MediaSessionSnapshot(
                    packageName = it.sourceAppId,
                    title = it.title,
                    artist = it.artist,
                    coverUrl = it.coverDataUrl,
                    positionMs = estimatedPosition.takeIf { position -> position >= 0L },
                    durationMs = it.durationMs.takeIf { duration -> duration > 0L },
                    isPlaying = it.playing,
                    sampledAtMs = if (estimatedPosition >= 0L) readAt else 0L,
                    songKey = songKey,
                )
            }
        onSession(mapped, drifted)
    }
}
