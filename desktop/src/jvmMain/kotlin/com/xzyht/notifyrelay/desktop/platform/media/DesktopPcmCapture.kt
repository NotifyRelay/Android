package com.xzyht.notifyrelay.desktop.platform.media

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.desktop.platform.WinBridgeNative

/**
 * 桌面端系统声音采集器（WASAPI 回环，经 `desktop/winbridge` 的 cpal 桥）。
 *
 * 采集在原生侧完成：对默认渲染设备打开输入流即自动置
 * `AUDCLNT_STREAMFLAGS_LOOPBACK`，无需声明独占或设置虚拟声卡。
 * PCM 帧经回调交给调用方推流（对应中继模式的 send 方向）。
 */
internal object DesktopPcmCapture {
    private const val TAG = "DesktopCapture"

    /** 当前是否在采集。 */
    val isRunning: Boolean
        get() = WinBridgeNative.available && WinBridgeNative.isAudioCapturing()

    /** 采集流格式：`(采样率, 声道数)`；未运行时为 `(0, 0)`。 */
    fun format(): Pair<Int, Int> {
        if (!WinBridgeNative.available) return 0 to 0
        val format = WinBridgeNative.audioCaptureFormat() ?: return 0 to 0
        return format.sampleRate to format.channels
    }

    /**
     * 启动采集。
     *
     * @param onPcm 每帧 16 位小端交错 PCM 的回调
     * @return 是否成功启动
     */
    fun start(onPcm: (ByteArray) -> Unit): Boolean {
        if (!WinBridgeNative.available) {
            Logger.w(TAG, "音频采集库不可用")
            return false
        }
        if (isRunning) return true
        if (!WinBridgeNative.startAudioCapture(onPcm)) {
            Logger.w(TAG, "启动系统声音采集失败")
            return false
        }
        val (rate, channels) = format()
        Logger.i(TAG, "系统声音采集已启动: " + rate + "Hz/" + channels + "ch")
        return true
    }

    /** 停止采集。 */
    fun stop() {
        if (!WinBridgeNative.available) return
        WinBridgeNative.stopAudioCapture()
    }
}
