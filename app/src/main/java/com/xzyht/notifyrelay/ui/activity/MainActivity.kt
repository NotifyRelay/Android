package com.xzyht.notifyrelay.ui.activity

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.base.util.PermissionHelper
import com.xzyht.notifyrelay.base.util.ToastUtils
import com.xzyht.notifyrelay.data.config.DeviceInfoManager
import com.xzyht.notifyrelay.feature.appslist.AppLaunchManager
import com.xzyht.notifyrelay.feature.appslist.InstalledAppsRepository
import com.xzyht.notifyrelay.feature.device.service.DeviceConnectionManagerSingleton
import com.xzyht.notifyrelay.feature.notification.NotificationRepository
import com.xzyht.notifyrelay.feature.notification.superisland.notification.LiveUpdatesNotificationManager
import com.xzyht.notifyrelay.feature.scrcpy.ScrcpyFullscreenActivity
import com.xzyht.notifyrelay.feature.share.FileSharePortHolder
import com.xzyht.notifyrelay.feature.share.FileTransferService
import com.xzyht.notifyrelay.feature.share.ShareIntakeParser
import com.xzyht.notifyrelay.feature.share.ShareIntakeRouter
import com.xzyht.notifyrelay.port.ProvideAndroidUiPorts
import com.xzyht.notifyrelay.port.ProvidePairingDependencies
import com.xzyht.notifyrelay.shared.platform.port.file.FilePickerPort
import com.xzyht.notifyrelay.shared.platform.port.file.LocalFileSharePort
import com.xzyht.notifyrelay.shared.ui.navigation.HistoryTabRequest
import com.xzyht.notifyrelay.shared.ui.navigation.LocalHistoryTabRequest
import com.xzyht.notifyrelay.shared.ui.navigation.Route
import com.xzyht.notifyrelay.shared.ui.navigation.rememberNavigator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    internal val showAutoStartBanner = mutableStateOf(false)
    internal val bannerMessage = mutableStateOf<String?>(null)

    override fun onResume() {
        super.onResume()
        screenCaptureCoordinator.processPendingScreenCapture()
        // 后台执行权限检查和服务启动，避免阻塞 UI 线程
        lifecycleScope.launch(Dispatchers.Default) {
            permissions.checkPermissionsAndStartServices()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        screenCaptureCoordinator.release()
    }

    // 权限与服务启动协调器：内部 guideLauncher 需在本 Activity 字段初始化期注册，
    // 故该字段保持在此处初始化（与原 guideLauncher 同位置）。
    private val permissions = MainActivityPermissions(this)

    // 屏幕捕获协调器：其内部三个 registerForActivityResult 必须在本 Activity 字段初始化期注册，
    // 故该字段保持在此处初始化（与原先的 screenCaptureLauncher / recordAudioPermissionLauncher 同位置）。
    private val screenCaptureCoordinator = ScreenCaptureCoordinator(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        ScrcpyFullscreenActivity.appLaunchCallback = { deviceIp, packageName, displayId ->
            val deviceManager = DeviceConnectionManagerSingleton.getDeviceMessage(this)
            val devices = deviceManager.getAuthenticatedOnlineDevices()
            val targetDevice = devices.find { it.ip == deviceIp }
            if (targetDevice != null) {
                Logger.d("MainActivity", "发送应用启动请求: $packageName 到 ${targetDevice.displayName}, displayId: $displayId")
                AppLaunchManager.sendAppLaunchRequest(deviceManager, targetDevice, packageName, displayId)
            } else {
                Logger.w("MainActivity", "未找到目标设备: $deviceIp")
            }
        }

        // 调试入口：通过 intent 直接触发超级岛测试样本（仅 debug 构建生效，见 SuperIslandTestLauncher）
        SuperIslandTestLauncher.tryLaunchFromIntent(this)

        PermissionHelper.AppForegroundDetector.initialize()

        WindowCompat.setDecorFitsSystemWindows(this.window, false)
        this.window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)

        // 权限门控放在 setContent 之前：权限缺失时直接拉起引导页并返回，
        // 避免主界面先完成一次组合（首帧闪一下）再跳到引导页。
        // 其余步骤（回调注册、调试初始化、后台初始化）顺序均保持不变。
        if (!permissions.ensurePermissionsOrLaunchGuide()) {
            return
        }

        // 通知点击带 navigate=file_transfers 时进入传输页
        val navigateToFileTransfers =
            intent?.getStringExtra("navigate") ==
                FileTransferService.NAVIGATE_FILE_TRANSFERS

        setContent {
            // 本机文件选取：系统文档选择器，结果与系统分享走同一条分流
            val filePickerLauncher =
                rememberLauncherForActivityResult(
                    ActivityResultContracts
                        .OpenMultipleDocuments(),
                ) { uris ->
                    if (uris.isEmpty()) return@rememberLauncherForActivityResult
                    val intake =
                        ShareIntakeParser.ShareIntake(
                            text = null,
                            uris = uris,
                            mimeTypes = uris.mapNotNull { this.contentResolver.getType(it) },
                        )
                    ShareIntakeRouter(applicationContext) {
                        FileSharePortHolder.port
                            ?: error("FileSharePort 未初始化")
                    }.route(intake)
                }
            val filePicker =
                remember(filePickerLauncher) {
                    object : FilePickerPort {
                        override fun pickFilesToShare() {
                            filePickerLauncher.launch(arrayOf("*/*"))
                        }
                    }
                }
            // 发起失败在端口上落地：确认发送后回传错误码，界面据此提示一次
            ProvideAndroidUiPorts(filePicker = filePicker) {
                val sharePort = LocalFileSharePort.current
                if (sharePort != null) {
                    val sendError by sharePort.sendError.collectAsState()
                    LaunchedEffect(sendError) {
                        val message = sendError ?: return@LaunchedEffect
                        ToastUtils
                            .showShortToast(this@MainActivity, "发送失败：" + message)
                        sharePort.clearSendError()
                    }
                }
                val historyTabRequest =
                    remember {
                        HistoryTabRequest()
                    }
                CompositionLocalProvider(
                    LocalHistoryTabRequest provides historyTabRequest,
                ) {
                    ProvidePairingDependencies {
                        val navigator = rememberNavigator(Route.Main)
                        if (navigateToFileTransfers) {
                            LaunchedEffect(Unit) {
                                // 传输历史是历史大页的子页签，不再压栈独立路由
                                historyTabRequest.request(HistoryTabRequest.FILE_TRANSFERS)
                            }
                        }
                        MainActivityContent(navigator)
                    }
                }
            }
        }

        screenCaptureCoordinator.registerProjectionRequestCallback()

        // 后台初始化，避免阻塞 UI 线程
        lifecycleScope.launch(Dispatchers.Default) {
            val deviceManager = DeviceConnectionManagerSingleton.getDeviceMessage(this@MainActivity)
            DeviceInfoManager.generateDeviceInfoFile(deviceManager.localUuid)
            LiveUpdatesNotificationManager.initialize(this@MainActivity)
            NotificationRepository.init(this@MainActivity)
            InstalledAppsRepository.loadApps(this@MainActivity)
            permissions.startServicesAndUpdateBanner()
        }
    }
}
