package com.xzyht.notifyrelay.feature.share

import android.content.Context
import android.net.Uri
import com.xzyht.notifyrelay.feature.device.service.DeviceConnectionManagerSingleton
import com.xzyht.notifyrelay.nativecore.device.transfer.FileTransferClient
import com.xzyht.notifyrelay.nativecore.device.transfer.FileTransferEventListener
import notifyrelay.base.log.Logger
import notifyrelay.shared.ui.port.FileTransferEvents
import notifyrelay.shared.ui.port.ShareFile
import notifyrelay.shared.ui.port.ShareKind
import notifyrelay.shared.ui.port.SharedFileSharePort

/**
 * 安卓端分享与文件通道端口。
 *
 * 待发送批次的登记、发起与取消由 [SharedFileSharePort] 统一实现；
 * 本类只补平台侧动作：内容引用复制到缓存、剪贴板回写、前台服务与传输页入口。
 *
 * @param onFinished 传输完成回调：(kind, path)，用于按来源类型回写剪贴板
 */
class AndroidFileSharePort(
    context: Context,
    private val onFinished: (ShareKind, String?) -> Unit,
) : SharedFileSharePort(
        sendOffer = { targetUuid, kind, filesJson ->
            FileTransferClient.sendOffer(targetUuid, kind, filesJson)
        },
        cancelTransfer = { xid -> FileTransferClient.cancel(xid) },
        // 设备名来自设备查询端口；查不到时保留 uuid，便于按日志定位
        deviceNameOf = { uuid ->
            // super 构造期实例属性尚不可用，这里直接用入参 context
            val name =
                runCatching {
                    DeviceConnectionManagerSingleton
                        .getDeviceQuery(context.applicationContext)
                        .resolveDeviceInfo(uuid)
                        ?.displayName
                }.getOrNull()
            if (name == null) Logger.w(TAG, "设备名未解析: uuid=" + uuid)
            name
        },
    ),
    FileTransferEventListener {
    private companion object {
        const val TAG = "FileShare"
    }

    private val appContext = context.applicationContext

    override fun requestShare(
        kind: ShareKind,
        files: List<ShareFile>,
    ) {
        super.requestShare(kind, files.map(::materialize))
    }

    override fun openDownloadDir() {
        DownloadDirOpener.open(appContext, DownloadDirResolver.resolve(appContext).path)
    }

    override fun onFileEvent(
        deviceUuid: String,
        event: String,
        data: String,
    ) {
        val parsed = FileTransferEvents.parse(deviceUuid, event, data) ?: return
        // 用登记后的条目：方向与设备名都在这一步补齐，通知与页面读同一份
        val item = upsertTransfer(parsed)
        FileTransferService.publish(appContext, item)
        if (event == "completed") {
            onFinished(item.kind, item.path)
        }
    }

    /** 把 content:// 引用复制到缓存目录；其它引用原样保留。 */
    private fun materialize(file: ShareFile): ShareFile {
        if (!file.sourceRef.startsWith("content://")) return file
        val target = java.io.File(DownloadDirResolver.cacheDir(appContext), file.displayName)
        return try {
            appContext.contentResolver.openInputStream(Uri.parse(file.sourceRef))?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: return file
            file.copy(sourceRef = target.absolutePath, sizeBytes = target.length())
        } catch (e: Exception) {
            Logger.e(TAG, "复制分享内容失败: " + file.displayName, e)
            file
        }
    }
}
