package com.xzyht.notifyrelay.data

import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpyOptions
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpySettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** scrcpy 参数串契约测试：断言参数集合与顺序，防止拼装漂移。 */
class ScrcpyOptionsTest {
    @Test
    fun defaultSettingsProduceExpectedArguments() {
        val args = ScrcpyOptions.buildArguments(ScrcpySettings(), "192.168.1.5:5555")
        assertEquals(
            listOf(
                "-s",
                "192.168.1.5:5555",
                "--video-codec=h264",
                "--video-bit-rate=8M",
                "--audio-codec=opus",
                "--audio-bit-rate=128K",
                "--audio-source=playback",
                "--audio-dup",
            ),
            args,
        )
    }

    @Test
    fun disabledAudioAddsNoAudioFlag() {
        val args = ScrcpyOptions.buildArguments(ScrcpySettings(audioEnabled = false), "serial")
        assertTrue(args.contains("--no-audio"))
        assertTrue(args.none { it.startsWith("--audio-bit-rate") })
    }

    @Test
    fun disabledVideoAddsNoVideoFlagAndSkipsVideoOptions() {
        val args = ScrcpyOptions.buildArguments(ScrcpySettings(noVideo = true, maxSize = "1920"), "serial")
        assertTrue(args.contains("--no-video"))
        assertTrue(args.none { it.startsWith("--max-size") })
    }

    @Test
    fun startAppIsPlacedAfterSerial() {
        val args = ScrcpyOptions.buildArguments(ScrcpySettings(), "serial", startApp = "com.example")
        assertEquals("--start-app=com.example", args[2])
    }

    @Test
    fun codecIdentifiersArePassedThrough() {
        val args =
            ScrcpyOptions.buildArguments(
                ScrcpySettings(
                    videoCodec = "h265",
                    videoEncoder = "c2.android.hevc.encoder",
                    audioCodec = "aac",
                    audioEncoder = "c2.android.aac.encoder",
                ),
                "serial",
            )
        assertTrue(args.contains("--video-codec=h265"))
        assertTrue(args.contains("--video-encoder=c2.android.hevc.encoder"))
        assertTrue(args.contains("--audio-codec=aac"))
        assertTrue(args.contains("--audio-encoder=c2.android.aac.encoder"))
    }

    @Test
    fun emptyCodecOmitted() {
        val args = ScrcpyOptions.buildArguments(ScrcpySettings(videoCodec = "", audioCodec = ""), "serial")
        assertTrue(args.none { it.startsWith("--video-codec") || it.startsWith("--audio-codec") })
    }

    @Test
    fun bitrateWithoutUnitGetsSuffix() {
        val args = ScrcpyOptions.buildArguments(ScrcpySettings(videoBitrate = "8.0", audioBitrate = "128"), "s")
        assertTrue(args.contains("--video-bit-rate=8M"))
        assertTrue(args.contains("--audio-bit-rate=128K"))
    }

    @Test
    fun bitrateWithUnitIsPreserved() {
        val args = ScrcpyOptions.buildArguments(ScrcpySettings(videoBitrate = "16M", audioBitrate = "256K"), "s")
        assertTrue(args.contains("--video-bit-rate=16M"))
        assertTrue(args.contains("--audio-bit-rate=256K"))
    }

    @Test
    fun invalidBitrateIsSkipped() {
        val args = ScrcpyOptions.buildArguments(ScrcpySettings(videoBitrate = "abc"), "s")
        assertTrue(args.none { it.startsWith("--video-bit-rate") })
    }

    @Test
    fun cropRequiresAllFourPositions() {
        val full = ScrcpyOptions.buildArguments(ScrcpySettings(cropWidth = "100", cropHeight = "200", cropX = "0", cropY = "10"), "s")
        assertTrue(full.contains("--crop=100:200:0:10"))
        val partial = ScrcpyOptions.buildArguments(ScrcpySettings(cropWidth = "100", cropHeight = "200"), "s")
        assertTrue(partial.none { it.startsWith("--crop") })
    }

    @Test
    fun virtualDisplayOnlyAppliesWhenStartingApp() {
        val withoutApp = ScrcpyOptions.buildArguments(ScrcpySettings(newDisplayWidth = "1920", newDisplayHeight = "1080"), "serial")
        assertTrue(withoutApp.none { it.startsWith("--new-display") })

        val withApp =
            ScrcpyOptions.buildArguments(
                ScrcpySettings(newDisplayWidth = "1920", newDisplayHeight = "1080", newDisplayDpi = "420"),
                "serial",
                startApp = "com.example",
            )
        assertTrue(withApp.contains("--new-display=1920x1080/420"))
    }

    @Test
    fun virtualDisplayWithoutSizeAddsBareFlag() {
        val args = ScrcpyOptions.buildArguments(ScrcpySettings(), "serial", startApp = "com.example")
        assertTrue(args.contains("--new-display"))
    }

    @Test
    fun virtualDisplayDisabledOmitsFlag() {
        val args =
            ScrcpyOptions.buildArguments(
                ScrcpySettings(virtualDisplayEnabled = false, newDisplayWidth = "1920", newDisplayHeight = "1080"),
                "serial",
                startApp = "com.example",
            )
        assertTrue(args.none { it.startsWith("--new-display") })
    }

    @Test
    fun customCameraSizeOverridesPreset() {
        val custom =
            ScrcpyOptions.buildArguments(
                ScrcpySettings(cameraSize = ScrcpyOptions.CAMERA_SIZE_CUSTOM, cameraSizeCustom = "1280x720"),
                "serial",
            )
        assertTrue(custom.contains("--camera-size=1280x720"))
        val preset = ScrcpyOptions.buildArguments(ScrcpySettings(cameraSize = "1920x1080"), "serial")
        assertTrue(preset.contains("--camera-size=1920x1080"))
    }

    @Test
    fun startAppCarriesWindowTitle() {
        val args = ScrcpyOptions.buildArguments(ScrcpySettings(), "serial", startApp = "com.example", windowTitle = "示例应用")
        assertTrue(args.contains("--start-app=com.example"))
        assertTrue(args.contains("--window-title=示例应用"))
    }
}
