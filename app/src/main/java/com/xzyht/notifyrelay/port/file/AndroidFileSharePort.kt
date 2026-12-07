package com.xzyht.notifyrelay.port.file

import android.content.Context
import androidx.core.net.toUri
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.core.device.transfer.FileTransferClient
import com.xzyht.notifyrelay.core.device.transfer.FileTransferEventListener
import com.xzyht.notifyrelay.core.ffi.FileMeta
import com.xzyht.notifyrelay.feature.device.service.DeviceConnectionManagerSingleton
import com.xzyht.notifyrelay.feature.share.DownloadDirOpener
import com.xzyht.notifyrelay.feature.share.DownloadDirResolver
import com.xzyht.notifyrelay.feature.share.FileTransferService
import com.xzyht.notifyrelay.shared.platform.port.file.FileTransferEvents
import com.xzyht.notifyrelay.shared.platform.port.file.ShareFile
import com.xzyht.notifyrelay.shared.platform.port.file.ShareKind
import com.xzyht.notifyrelay.shared.platform.port.file.SharedFileSharePort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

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
        sendOffer = { targetUuid, kind, files ->
            // core 阻塞到对端确认才返回；调用发生在端口的 IO 作用域里，不经主线程
            val result = FileTransferClient.sendOffer(targetUuid, kind, files.map(::toCoreFileMeta))
            OfferResult(result.xid, result.errorCode, result.message)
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
        const val CONTENT_SCHEME = "content://"
    }

    private val appContext = context.applicationContext

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * 登记一批分享内容。
     *
     * `content://` 引用先复制到缓存目录：core 只按绝对路径读源文件，且授权只在启动方进程
     * 存活期间有效。复制在 IO 线程完成，调用方（含透明分享入口）不承担文件拷贝。
     */
    override fun requestShare(
        kind: ShareKind,
        files: List<ShareFile>,
    ) {
        if (files.isEmpty()) return
        val immediate = files.filterNot { it.sourceRef.startsWith(CONTENT_SCHEME) }
        val deferred = files.filter { it.sourceRef.startsWith(CONTENT_SCHEME) }
        if (deferred.isEmpty()) {
            super.requestShare(kind, immediate)
            return
        }
        scope.launch {
            val prepared = deferred.mapNotNull { file -> runCatching { materialize(file) }.getOrNull() }
            withContext(Dispatchers.Main) {
                val batch = immediate + prepared
                if (batch.isEmpty()) {
                    Logger.w(TAG, "分享内容全部无法读取，批次未登记")
                    return@withContext
                }
                super.requestShare(kind, batch)
            }
        }
    }

    override fun openDownloadDir() {
        DownloadDirOpener.open(appContext, DownloadDirResolver.resolve(appContext).path)
    }

    override fun onFileEvent(
        deviceUuid: String,
        event: String,
        data: String,
    ) {
        // 缺 xid 的失败进不了传输列表：明确提示一次，否则用户只看到传输静默结束
        FileTransferEvents.unaddressedError(deviceUuid, event, data)?.let { failure ->
            Logger.w(TAG, "文件通道失败: " + failure.errorCode + " peer=" + failure.peer)
            FileTransferService.failOnce(appContext, FileTransferEvents.errorTextOf(failure.errorCode))
            return
        }
        val parsed = FileTransferEvents.parse(deviceUuid, event, data) ?: return
        // 用登记后的条目：方向与设备名都在这一步补齐，通知与页面读同一份
        val item = upsertTransfer(parsed)
        FileTransferService.publish(appContext, item)
        if (event == "completed") {
            onFinished(item.kind, item.path)
        }
    }

    /** 复制一份内容引用到缓存目录后返回新引用；读取失败返回 null。 */
    private fun materialize(file: ShareFile): ShareFile? {
        if (!file.sourceRef.startsWith(CONTENT_SCHEME)) return file
        val target = File(DownloadDirResolver.cacheDir(appContext), file.displayName)
        appContext.contentResolver.openInputStream(file.sourceRef.toUri())?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        return file.copy(sourceRef = target.absolutePath, sizeBytes = target.length())
    }
}

/** 分享项转为 core 的文件清单条目。 */
private fun toCoreFileMeta(file: ShareFile): FileMeta =
    FileMeta(
        name = file.displayName,
        path = file.sourceRef,
        size = file.sizeBytes.toULong(),
        mime = file.mimeType,
    )
