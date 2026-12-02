package com.xzyht.notifyrelay.feature.scrcpy

import android.app.ActivityManager
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import notifyrelay.data.config.ScrcpyDefaults
import notifyrelay.data.config.ScrcpySettingsStore
import notifyrelay.shared.ui.common.NotifyRelayTheme
import notifyrelay.shared.ui.pages.scrcpy.ScrcpyFullscreenPage
import notifyrelay.shared.ui.port.LocalScrcpyDisplayPort
import notifyrelay.shared.ui.port.LocalScrcpyFullscreenSessionPort
import top.yukonga.miuix.kmp.basic.Scaffold

/**
 * 全屏投屏活动。
 *
 * 只承载窗口：画面、触摸、虚拟按钮与调试浮层由 [ScrcpyFullscreenPage] 渲染，
 * 引擎能力经 [AndroidScrcpyFullscreenPorts] 注入。画中画与任务描述在此处理。
 */
class ScrcpyFullscreenActivity : ComponentActivity() {
    private val pipMode = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 设备标识用于读取该设备的 scrcpy 配置；快捷方式会带上它，其它入口可能为空
        val deviceUuid = intent?.getStringExtra(EXTRA_DEVICE_UUID).orEmpty()

        val deviceIp = intent?.getStringExtra(EXTRA_DEVICE_IP) ?: intent?.getStringExtra(LEGACY_DEVICE_IP)
        val devicePort =
            intent?.getIntExtra(EXTRA_DEVICE_PORT, DEFAULT_PORT)
                ?: intent?.getIntExtra(LEGACY_DEVICE_PORT, DEFAULT_PORT)
                ?: DEFAULT_PORT
        val deviceName =
            intent?.getStringExtra(EXTRA_DEVICE_NAME)
                ?: intent?.getStringExtra(LEGACY_DEVICE_NAME)
                ?: deviceIp.orEmpty()

        if (deviceIp.isNullOrBlank()) {
            finish()
            return
        }

        setTaskDescription(
            ActivityManager.TaskDescription
                .Builder()
                .setLabel(deviceName)
                .build(),
        )

        WindowCompat.setDecorFitsSystemWindows(window, true)
        val ports = AndroidScrcpyFullscreenPorts(applicationContext, deviceIp, devicePort, deviceName)
        val settings = ScrcpySettingsStore.load(deviceUuid.ifBlank { null })

        setContent {
            val isInPip by pipMode
            NotifyRelayTheme(darkTheme = true) {
                Scaffold(contentWindowInsets = WindowInsets(0, 0, 0, 0)) { padding ->
                    Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                        CompositionLocalProvider(
                            LocalScrcpyDisplayPort provides ports.displayPort,
                            LocalScrcpyFullscreenSessionPort provides ports.sessionPort,
                        ) {
                            ScrcpyFullscreenPage(
                                settings = settings,
                                onExit = { finish() },
                            )
                        }
                        if (isInPip) {
                            // 画中画中不显示任何附加控件
                        }
                    }
                }
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipMode.value = isInPictureInPictureMode
    }

    /** 进入画中画；[Rect] 为画面在窗口中的可见区域。 */
    fun enterPictureInPicture(
        width: Int,
        height: Int,
        sourceRect: Rect?,
    ) {
        val ratio = Rational(width.coerceAtLeast(1), height.coerceAtLeast(1))
        val builder =
            PictureInPictureParams.Builder().setAspectRatio(ratio).apply {
                sourceRect?.let { setSourceRectHint(it) }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setSeamlessResizeEnabled(true)
            }
        enterPictureInPictureMode(builder.build())
    }

    companion object {
        private const val EXTRA_DEVICE_IP = "device_ip"
        private const val EXTRA_DEVICE_PORT = "device_port"
        private const val EXTRA_DEVICE_NAME = "device_name"
        private const val LEGACY_DEVICE_IP = "shortcut_device_ip"
        private const val LEGACY_DEVICE_PORT = "shortcut_device_port"
        private const val LEGACY_DEVICE_NAME = "shortcut_device_name"
        private const val EXTRA_DEVICE_UUID = "shortcut_device_uuid"
        private const val DEFAULT_PORT = ScrcpyDefaults.ADB_PORT

        /** 应用侧启动回调：虚拟显示上拉起应用时通知宿主。 */
        var appLaunchCallback: ((deviceIp: String, packageName: String, displayId: Int) -> Unit)? = null

        /**
         * 打开全屏投屏。
         *
         * @param context 调用方上下文
         * @param ip 设备地址
         * @param port adb 端口
         * @param name 设备显示名
         * @param startApp 启动后拉起的包名；空表示仅投屏
         * @param deviceUuid 设备标识，用于读取该设备的 scrcpy 配置；无关入口留空
         */
        fun start(
            context: Context,
            ip: String,
            port: Int,
            name: String,
            startApp: String = "",
            deviceUuid: String = "",
        ) {
            val intent =
                Intent(context, ScrcpyFullscreenActivity::class.java).apply {
                    putExtra(EXTRA_DEVICE_IP, ip)
                    putExtra(EXTRA_DEVICE_PORT, port)
                    putExtra(EXTRA_DEVICE_NAME, name)
                    putExtra(EXTRA_START_APP, startApp)
                    if (deviceUuid.isNotBlank()) putExtra(EXTRA_DEVICE_UUID, deviceUuid)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            context.startActivity(intent)
        }

        private const val EXTRA_START_APP = "start_app"
    }
}
