package notifyrelay.data.config

/** scrcpy 参数预设档位。 */
object ScrcpyPresets {
    /** 最大分辨率候选值（像素）；0 表示关闭限制。 */
    val MaxSize = listOf(0, 720, 1080, 1280, 1600, 1920, 2160, 2560, 3200, 3840)

    /** 最大帧率候选值；0 表示关闭限制。 */
    val MaxFPS = listOf(0, 24, 30, 45, 60, 90, 120)

    /** 摄像头帧率候选值；0 表示默认。 */
    val CameraFPS = listOf(0, 10, 15, 24, 30, 60, 120, 240, 480, 960)

    /** 音频码率候选值（Kbps）。 */
    val AudioBitRate = listOf(32, 64, 96, 128, 160, 192, 256, 320, 384, 512)
}
