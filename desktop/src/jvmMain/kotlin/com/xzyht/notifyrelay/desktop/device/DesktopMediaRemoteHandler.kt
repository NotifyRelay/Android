package com.xzyht.notifyrelay.desktop.device

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.base.util.json.appJson
import com.xzyht.notifyrelay.base.util.time.TimerClock
import com.xzyht.notifyrelay.core.NativeCore
import com.xzyht.notifyrelay.desktop.DataLayerDesktop
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.media.MediaControlAction
import com.xzyht.notifyrelay.domain.feature.media.MediaMessageReceiveMode
import com.xzyht.notifyrelay.domain.feature.media.MediaSessionSnapshot
import com.xzyht.notifyrelay.domain.feature.media.MiPlayAudioPortRegistry
import com.xzyht.notifyrelay.domain.feature.media.lyric.SongRecognizer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import java.util.concurrent.ConcurrentHashMap

/**
 * 桌面端远端媒体报文处理。
 *
 * - `onMediaPlay`：远端播放状态回推，解析后更新媒体端口供页面展示；
 * - `onMediaControl`：远端下发的控制指令，以系统媒体键在本机执行。
 *
 * 解析复用 core 的 `parseMediaInbound`，与 Android 侧同一套归一化逻辑。
 */
internal object DesktopMediaRemoteHandler {
    private const val TAG = "DesktopMedia"

    /**
     * 各设备的单曲识别器：对端未带歌曲身份时用同一套公共识别兜底。
     *
     * 按设备分开，避免不同设备同名包互相污染字段学习状态。
     */
    private val recognizers = ConcurrentHashMap<String, SongRecognizer>()

    /** 处理远端播放状态回推。 */
    fun onMediaPlay(
        device: DeviceInfo,
        payload: String,
    ) {
        val parsed =
            runCatching {
                NativeCore
                    .parseMediaInbound(payload)
            }.getOrNull()
                ?: return

        // 接收模式在报文入口判定：不接受时不再保留会话，界面回落为无媒体。
        val mediaControl = DataLayerDesktop.mediaControl
        if (mediaControl != null && !shouldReceive(mediaControl.receiveMode())) {
            mediaControl.store.updateRemote(device, null)
            return
        }

        // 字段口径以 core 的 parse_media_inbound 为准：
        // 歌手在 text（无 artist 字段）；封面被重命名为 coverImage；isEnd 表示会话结束。
        if (parsed.isEnd) {
            mediaControl?.store?.updateRemote(device, null)
            Logger.d(TAG, "远端媒体会话已结束: device=" + device.displayName)
            return
        }

        // 进度由 core 归一为计时器口径：timerWhen 是位置归零时刻、timerSystemCurrent 是采样时刻。
        // 这里换回「采样位置 + 采样时刻」，由显示侧按本地时钟推进。
        // 歌曲身份：对端直接给出时优先采用；缺失时由公共识别器按同一套口径兜底，
        // 使歌词在标题的应用不会因每句歌词而被当成换歌。
        val payloadSongKey = parsed.songKey
        val timerTotal = parsed.timerTotal
        val timerWhen = parsed.timerWhen
        val timerSystemCurrent = parsed.timerSystemCurrent
        // 基准换算到本地时钟（与超级岛计时器同一实现）：对端两个时间戳之差是已计时长，
        // 直接拿对端时间戳当基准会把两端时钟偏差算进进度，播放时偏大、暂停时回落到真实值。
        val timerType = parsed.timerType
        val base =
            if (timerTotal > 0L) {
                TimerClock.rebase(timerType, timerWhen, timerSystemCurrent, System.currentTimeMillis())
            } else {
                null
            }
        val position = base?.let { (it.currentMs - it.whenMs).coerceIn(0L, timerTotal) }

        val title = parsed.title
        val artist = parsed.text
        val songKey =
            payloadSongKey ?: run {
                val recognizer = recognizers.computeIfAbsent(device.uuid) { SongRecognizer() }
                val position = position ?: -1L
                synchronized(recognizer) {
                    recognizer
                        .observe(
                            sourceKey = parsed.packageName.orEmpty(),
                            title = title.orEmpty(),
                            artist = artist.orEmpty(),
                            durationMs = timerTotal,
                            mediaId = "",
                            positionMs = position,
                            nowMs = System.currentTimeMillis(),
                        ).songKey
                }
            }

        val snapshot =
            MediaSessionSnapshot(
                packageName = parsed.packageName,
                title = title,
                artist = artist,
                coverUrl = parsed.coverImage,
                songKey = songKey,
                positionMs = position,
                durationMs = if (position != null) timerTotal else null,
                isPlaying = timerType == 1,
                sampledAtMs = base?.currentMs ?: 0L,
            )
        val previous = mediaControl?.store?.sessionOf(device.uuid)
        mediaControl?.store?.updateRemote(device, snapshot)
        if (!sameMediaIdentity(previous, snapshot)) {
            Logger.i(
                TAG,
                "event=remote_media_updated device=" + device.displayName +
                    " pkg=" + snapshot.packageName + " playing=" + snapshot.isPlaying,
            )
        }
    }

    /** 判定两次快照是否属于同一媒体身份；进度与采样时刻不参与比较。 */
    private fun sameMediaIdentity(
        previous: MediaSessionSnapshot?,
        current: MediaSessionSnapshot,
    ): Boolean {
        if (previous == null) return false
        return previous.packageName == current.packageName &&
            previous.title == current.title &&
            previous.artist == current.artist &&
            previous.isPlaying == current.isPlaying &&
            previous.durationMs == current.durationMs &&
            previous.songKey == current.songKey
    }

    /**
     * 处理远端媒体控制指令。
     *
     * 指令字段与 Windows 端一致：`playbackActionType` 取 `Play`/`Pause`/`playPause`/`Next`/`Previous`。
     */
    fun onMediaControl(
        payload: String,
        deviceUuid: String? = null,
    ) {
        val root =
            runCatching { appJson.parseToJsonElement(payload) as? JsonObject }
                .getOrNull()
                ?: return
        val actionType = root.stringField("playbackActionType") ?: root.stringField("action") ?: return

        // 音频转发控制与媒体控制共用 DATA_MEDIA_CONTROL 通道，先分派
        when (actionType.lowercase()) {
            "audiorequest" -> {
                DesktopAudioRemoteHandler.onAudioRequest(root)
                return
            }
            "audioresponse" -> {
                DesktopAudioRemoteHandler.onAudioResponse(root)
                return
            }
            "audiostart" -> {
                DesktopAudioRemoteHandler.onAudioStart(root, deviceUuid)
                return
            }
            "audiostop" -> {
                DesktopAudioRemoteHandler.onAudioStop()
                return
            }
        }

        val action =
            when (actionType.lowercase()) {
                "play", "pause", "playpause" -> MediaControlAction.PLAY_PAUSE
                "next" -> MediaControlAction.NEXT
                "previous" -> MediaControlAction.PREVIOUS
                else -> {
                    Logger.d(TAG, "忽略未支持的媒体指令: " + actionType)
                    return
                }
            }
        DataLayerDesktop.mediaControl?.localControl(action)
        Logger.i(TAG, "已执行远端媒体指令: " + actionType)
    }

    /**
     * 接收模式判定，与 Android 侧同口径。
     *
     * - [MediaMessageReceiveMode.On]：全部接收；
     * - [MediaMessageReceiveMode.Off]：不接收；
     * - [MediaMessageReceiveMode.AudioOnly]：仅在本机正在接收音频时接收。
     */
    private fun shouldReceive(mode: MediaMessageReceiveMode): Boolean =
        when (mode) {
            MediaMessageReceiveMode.On -> true
            MediaMessageReceiveMode.Off -> false
            MediaMessageReceiveMode.AudioOnly ->
                MiPlayAudioPortRegistry.current
                    ?.snapshot()
                    ?.receiver
                    ?.playing == true
        }

    /** 读取 JSON 对象的字符串字段。 */
    private fun JsonObject.stringField(field: String): String? =
        (this[field] as? JsonPrimitive)
            ?.jsonPrimitive
            ?.content
            ?.takeIf { it.isNotBlank() }
}
