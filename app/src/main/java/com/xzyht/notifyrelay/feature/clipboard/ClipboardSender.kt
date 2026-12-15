package com.xzyht.notifyrelay.feature.clipboard

import android.content.Context
import android.util.Base64
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.core.NativeCore
import com.xzyht.notifyrelay.core.ffi.ClipboardSendOutcome
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DeviceQueryPort
import com.xzyht.notifyrelay.feature.share.DownloadDirResolver
import com.xzyht.notifyrelay.feature.share.FileSharePortHolder
import com.xzyht.notifyrelay.shared.platform.port.file.ShareFile
import com.xzyht.notifyrelay.shared.platform.port.file.ShareKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/**
 * 剪贴板出站发送与结果回写。
 *
 * 去重、防循环与频率限制由 Rust core 的 `NativeCore.clipboardOnChanged()` 内部闭环；
 * 超过剪贴板通道阈值的内容由 [ClipboardSendOutcome.FileTransfer] 指明，按类型落成临时文件后交给文件通道。
 * 直接文本同步是「关闭同步」对后台链路生效的唯一入口。
 */
internal object ClipboardSender {
    private const val TAG = "ClipboardSyncManager"
    private const val MIME_TEXT = "text/plain"
    private const val MIME_IMAGE = "image/png"

    /** 出站发送与超限转文件通道共用的协程归属者。 */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * 把一份已读到的剪贴板内容发送给在线设备。
     *
     * @param type [CLIPBOARD_TYPE_TEXT] 或 [CLIPBOARD_TYPE_IMAGE]
     * @param force 跳过 Rust 的"内容未改变"判定；防循环仍然生效
     */
    fun send(
        deviceManager: DeviceQueryPort,
        type: String,
        content: String,
        context: Context,
        force: Boolean,
    ) {
        // 发送可能晚于调用方生命周期：只保留应用上下文
        val appContext = context.applicationContext
        scope.launch {
            try {
                val devices = deviceManager.getAuthenticatedOnlineDevices()
                if (devices.isEmpty()) {
                    Logger.d(TAG, "没有可用于发送剪贴板内容的在线设备")
                    return@launch
                }

                handleSendResult(
                    appContext,
                    NativeCore.clipboardOnChanged(
                        devices.map { it.uuid },
                        if (type == CLIPBOARD_TYPE_IMAGE) MIME_IMAGE else MIME_TEXT,
                        content,
                        System.currentTimeMillis(),
                        force,
                    ),
                    type,
                    content,
                )
            } catch (e: Exception) {
                Logger.e(TAG, "发送剪贴板失败", e)
            }
        }
    }

    /**
     * 直接同步文本内容到其他设备。
     * 不触发系统剪贴板读取，不检查前台状态，用于特定场景（如验证码复制、Fcitx5 广播）。
     *
     * 发送开关关闭时不发送：这是「关闭同步」对后台链路生效的唯一入口。
     */
    fun syncTextDirectly(
        deviceManager: DeviceQueryPort,
        text: String,
        context: Context,
    ) {
        if (text.isBlank()) return
        if (!ClipboardSyncSwitch.isEnabled()) {
            Logger.d(TAG, "剪贴板同步已关闭，跳过转发")
            return
        }
        send(deviceManager, CLIPBOARD_TYPE_TEXT, text, context, force = false)
    }

    /**
     * 处理 core 返回的发送结果。
     *
     * [ClipboardSendOutcome.FileTransfer] 表示内容超过剪贴板通道阈值：按类型把内存中的内容
     * 落成临时文件，交给文件通道选择目标设备，不再提示同步失败。
     */
    private fun handleSendResult(
        context: Context,
        result: ClipboardSendOutcome?,
        type: String,
        content: String,
    ) {
        when (result) {
            ClipboardSendOutcome.Sent -> Logger.d(TAG, "剪贴板已发送（Rust 处理）：" + type)
            is ClipboardSendOutcome.Skipped -> Logger.d(TAG, "剪贴板已跳过（Rust 处理）：" + result.reason)
            is ClipboardSendOutcome.FileTransfer -> dispatchToFileChannel(context, type, content)
            null -> Logger.d(TAG, "剪贴板结果缺失：核心未就绪")
        }
    }

    /** 把超出剪贴板通道阈值的内容写成临时文件并交给文件通道。 */
    private fun dispatchToFileChannel(
        context: Context,
        type: String,
        content: String,
    ) {
        val appContext = context.applicationContext
        scope.launch {
            try {
                val dir =
                    DownloadDirResolver
                        .cacheDir(appContext)
                val isText = type == CLIPBOARD_TYPE_TEXT
                val file =
                    File(
                        dir,
                        "clipboard_" + System.currentTimeMillis() + if (isText) ".txt" else ".png",
                    )
                if (isText) {
                    file.writeText(content)
                } else {
                    file.writeBytes(Base64.decode(content, Base64.DEFAULT))
                }
                val port = FileSharePortHolder.port
                if (port == null) {
                    Logger.w(TAG, "文件通道端口未就绪，超限剪贴板内容无法发送")
                    return@launch
                }
                port.requestShare(
                    if (isText) {
                        ShareKind.CLIPBOARD_TEXT
                    } else {
                        ShareKind.CLIPBOARD_IMAGE
                    },
                    listOf(
                        ShareFile(
                            file.name,
                            if (isText) MIME_TEXT else MIME_IMAGE,
                            file.absolutePath,
                            file.length(),
                        ),
                    ),
                )
                Logger.d(TAG, "超限剪贴板内容已转入文件通道：" + file.name)
            } catch (e: Exception) {
                Logger.e(TAG, "超限剪贴板内容转文件通道失败", e)
            }
        }
    }
}
