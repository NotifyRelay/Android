package com.xzyht.notifyrelay.feature.clipboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.content.FileProvider
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.base.util.image.ImageUtils
import com.xzyht.notifyrelay.core.NativeCore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 系统剪贴板的平台读写：读取当前主条目，并把收到的内容写回本机剪贴板。
 *
 * 写回形态决定它会不会被 Fcitx5 的剪贴板广播原样带回：文本按原样写入，回灌由 Rust 的
 * 防循环按内容排除；图片写成内容 URI，Fcitx5 只广播条目文本非空的剪贴板，图片因此不进入
 * 这条回灌路径。
 *
 * 入站报文由 Rust 解析、归一化类型并登记防循环时间窗后交给本对象写回本机剪贴板；
 * 暂停同步只停止发送，入站内容仍写回本机剪贴板。
 *
 * 剪贴板服务句柄在首次访问时缓存并复用。
 */
internal object ClipboardContentIo {
    private const val TAG = "ClipboardSyncManager"

    /** FileProvider authority，与 `AndroidManifest.xml` 中的声明必须一致。 */
    private const val AUTHORITY_SUFFIX = ".clipboard"

    /** 图片异步写回共用的协程归属者。 */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var clipboardManager: ClipboardManager? = null

    /**
     * 处理接收到的剪贴板消息。
     * Rust 解析报文、归一化类型并登记防循环时间窗，返回内容供写入系统剪贴板。
     *
     * 暂停同步只停止发送：入站内容仍写回本机剪贴板，否则对端发来的内容会静默丢失。
     */
    fun handleReceivedMessage(
        jsonData: String,
        context: Context,
    ) {
        try {
            val result =
                NativeCore.clipboardOnReceived(
                    jsonData,
                    System.currentTimeMillis(),
                ) ?: return
            val type = result.clipboardType
            val content = result.content
            if (content.isEmpty()) return

            // 防循环由 Rust 内部闭环处理，平台端直接更新本地剪贴板
            updateLocalClipboardContent(type, content, context)
        } catch (e: Exception) {
            Logger.e(TAG, "处理剪贴板消息失败", e)
        }
    }

    private fun getClipboardManager(context: Context): ClipboardManager? {
        if (clipboardManager == null) {
            // 使用 applicationContext 避免间接持有 Activity/Service 导致无法回收
            clipboardManager =
                context.applicationContext
                    .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        }
        return clipboardManager
    }

    /**
     * 读取系统剪贴板当前内容：文本优先，其次图片；返回（类型, 内容），读不到时为 null。
     *
     * 不做前台/Fcitx 判定：调用方（透明 Activity）已经拿到前台，Android 10+ 只有前台才能读剪贴板。
     */
    fun readPrimaryClip(context: Context): Pair<String, String>? {
        try {
            getClipboardManager(context)?.let { cm ->
                // 尝试获取剪贴板内容，捕获可能的权限异常
                val clip = cm.primaryClip
                if (clip == null) {
                    return null
                }

                val clipDescription = clip.description
                val item = clip.getItemAt(0)

                if (clipDescription != null && item != null) {
                    // 处理文本类型剪贴板内容
                    if (clipDescription.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) ||
                        clipDescription.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML)
                    ) {
                        try {
                            val text = item.text?.toString()
                            if (!text.isNullOrEmpty()) {
                                // 检查是否为图片的data URL格式
                                if (text.startsWith("data:image/") && text.contains(",")) {
                                    // 从data URL中提取纯base64部分
                                    val commaIndex = text.indexOf(',')
                                    if (commaIndex > 0) {
                                        val base64Image = text.substring(commaIndex + 1)
                                        return Pair(CLIPBOARD_TYPE_IMAGE, base64Image)
                                    }
                                }
                                return Pair(CLIPBOARD_TYPE_TEXT, text)
                            }
                        } catch (_: SecurityException) {
                            // 忽略权限异常，直接返回null
                            return null
                        }
                    }

                    // 处理图片类型剪贴板内容
                    // 检查是否支持图片类型
                    var hasImageType = false
                    for (i in 0 until clipDescription.mimeTypeCount) {
                        if (clipDescription.getMimeType(i).startsWith("image/")) {
                            hasImageType = true
                            break
                        }
                    }

                    if (hasImageType) {
                        try {
                            // 尝试获取Bitmap
                            val imageBitmap: Bitmap? =
                                item.uri?.let { uri ->
                                    try {
                                        val inputStream = context.contentResolver.openInputStream(uri)
                                        inputStream?.use {
                                            BitmapFactory.decodeStream(it)
                                        }
                                    } catch (_: Exception) {
                                        // 忽略异常，返回null
                                        null
                                    }
                                }
                            if (imageBitmap != null) {
                                return Pair(CLIPBOARD_TYPE_IMAGE, ImageUtils.bitmapToBase64(imageBitmap))
                            }
                        } catch (_: SecurityException) {
                            // 忽略权限异常，直接返回null
                            return null
                        }
                    }
                }
            }
        } catch (_: SecurityException) {
            // 忽略权限异常，直接返回null
        } catch (_: Exception) {
            // 忽略其他异常，直接返回null
        }
        return null
    }

    /**
     * 更新本地剪贴板。
     *
     * 图片写成内容 URI：剪贴板里的图片必须是 URI，写成 data URL 文本会被 Fcitx5 记成剪贴板条目
     * 并由它的剪贴板广播当作文本转发回对端。
     */
    fun updateLocalClipboardContent(
        type: String,
        content: String,
        context: Context,
    ) {
        val appContext = context.applicationContext
        try {
            getClipboardManager(appContext)?.let { cm ->
                when (type) {
                    CLIPBOARD_TYPE_TEXT -> {
                        // 使用便捷方法创建文本剪贴板内容
                        val clip = ClipData.newPlainText("synced_text", content)
                        cm.setPrimaryClip(clip)
                        Logger.d(TAG, "已更新本地剪贴板为文本内容")
                    }
                    CLIPBOARD_TYPE_IMAGE -> {
                        scope.launch {
                            try {
                                val file = ClipboardImageStore.write(appContext, content)
                                if (file == null) {
                                    Logger.w(TAG, "剪贴板图片写入失败，保持原剪贴板内容")
                                    return@launch
                                }
                                val uri =
                                    FileProvider.getUriForFile(
                                        appContext,
                                        appContext.packageName + AUTHORITY_SUFFIX,
                                        file,
                                    )
                                cm.setPrimaryClip(ClipData.newUri(appContext.contentResolver, "synced_image", uri))
                                ClipboardImageStore.removeOthers(appContext, file)
                                Logger.d(TAG, "已更新剪贴板为图片：" + uri)
                            } catch (e: Exception) {
                                Logger.e(TAG, "更新剪贴板图片失败", e)
                            }
                        }
                    }
                }
            }
        } catch (e: SecurityException) {
            Logger.e(TAG, "更新剪贴板失败：访问被拒绝。应用可能未处于前台状态。", e)
        } catch (e: Exception) {
            Logger.e(TAG, "更新剪贴板失败", e)
        }
    }
}
