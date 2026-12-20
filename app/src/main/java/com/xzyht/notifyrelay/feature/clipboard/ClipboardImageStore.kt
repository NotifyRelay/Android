package com.xzyht.notifyrelay.feature.clipboard

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Base64
import com.xzyht.notifyrelay.base.log.Logger
import java.io.File

/**
 * 剪贴板图片的临时文件存取。
 *
 * 图片解码后落在应用缓存目录的 `clipboard` 子目录，供 FileProvider 以内容 URI 暴露给系统剪贴板；
 * 每次写入新图片后清掉其余临时图片，避免缓存目录堆积。
 */
internal object ClipboardImageStore {
    private const val TAG = "ClipboardSyncManager"

    /** 剪贴板图片临时目录名，与 `res/xml/clipboard_paths.xml` 的 `path` 必须一致。 */
    private const val IMAGE_DIR_NAME = "clipboard"

    /**
     * 把 [base64] 解码后写入剪贴板图片目录，返回文件；内容不是可解码的图片时返回 null。
     *
     * 只解码图片头（`inJustDecodeBounds`）校验，不分配整张位图。
     */
    fun write(
        context: Context,
        base64: String,
    ): File? {
        val bytes =
            try {
                Base64.decode(base64, Base64.DEFAULT)
            } catch (e: Exception) {
                Logger.e(TAG, "剪贴板图片 Base64 解码失败", e)
                return null
            }
        if (bytes.isEmpty()) {
            Logger.w(TAG, "剪贴板图片内容为空")
            return null
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            Logger.w(TAG, "剪贴板图片无法解码，跳过写入")
            return null
        }
        val dir = File(context.cacheDir, IMAGE_DIR_NAME)
        if (!dir.exists() && !dir.mkdirs()) {
            Logger.w(TAG, "剪贴板图片目录创建失败：" + dir.absolutePath)
            return null
        }
        return try {
            File(dir, "clipboard_" + System.currentTimeMillis() + ".png").also { it.writeBytes(bytes) }
        } catch (e: Exception) {
            Logger.e(TAG, "剪贴板图片落盘失败", e)
            null
        }
    }

    /** 清掉本次写入之外的剪贴板图片，避免缓存目录堆积。 */
    fun removeOthers(
        context: Context,
        keep: File,
    ) {
        try {
            File(context.cacheDir, IMAGE_DIR_NAME)
                .listFiles()
                ?.filter { it.isFile && it.absolutePath != keep.absolutePath }
                ?.forEach { it.delete() }
        } catch (e: Exception) {
            Logger.w(TAG, "清理剪贴板图片失败：" + e.message)
        }
    }
}
