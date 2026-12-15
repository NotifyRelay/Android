package com.xzyht.notifyrelay.feature.notification.superisland.formatter

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.os.Bundle
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.base.util.image.ImageUtils
import com.xzyht.notifyrelay.superislandui.island.build.SuperIslandExtras
import com.xzyht.notifyrelay.superislandui.island.build.SuperIslandImageSpec
import kotlinx.coroutines.CancellationException
import java.io.ByteArrayOutputStream

/**
 * 超级岛通知图片的加载、压缩与 Icon 注入。
 *
 * 媒体图片与复刻图片各有一组尺寸和字节上限：复刻图片以 data URI 进入通知 extras 时还会膨胀约 1/3，
 * 上限更小以避免 Binder 事务超限。图片只写 `miui.focus.pics` Bundle，顶层 URL extra 由
 * [removeSupersededPicUrlExtras] 按注入结果清理。
 */
internal object SuperIslandStructuredPictures {
    private const val TAG = "SuperIslandStructuredDataHelper"

    // 媒体图片注入上限：缩放最长边并限制总字节数，避免通知事务过大
    private const val MAX_MEDIA_PIC_DIMENSION = 512
    private const val MAX_MEDIA_PIC_PER_IMAGE_BYTES = 256 * 1024
    private const val MAX_MEDIA_PIC_TOTAL_BYTES = 768 * 1024

    // 复刻（非媒体）图片上限：图片以 base64 data URI 写入，体积会再膨胀约 1/3，
    // 而系统通知 extras 的 Binder 事务有上限（实测 527KB 会抛 TransactionTooLargeException 导致通知投递失败），
    // 因此这里用更小的尺寸与总预算。
    private const val MAX_REPLICA_PIC_DIMENSION = 160
    private const val MAX_REPLICA_PIC_PER_IMAGE_BYTES = 48 * 1024
    private const val MAX_REPLICA_PIC_TOTAL_BYTES = 224 * 1024

    // PNG 超限时的 JPEG 兜底压缩质量档位（从高到低逐级试探，直到满足单张上限）
    private val JPEG_FALLBACK_QUALITIES = intArrayOf(85, 70, 55, 40)

    /** 图片加载结果：key → 已编码的图标数据（及编码后总字节数，用于上限统计）。 */
    private class PicBitmapResult(
        val icons: Map<String, ByteArray>,
        val totalBytes: Int,
    )

    /**
     * 媒体类型专用：下载图片为 Bitmap 并转为 Icon 放入 miui.focus.pics（客户端模式要求 Parcelable Icon）。
     */
    suspend fun addMediaPicMapToExtras(
        context: Context,
        extras: Bundle,
        picMap: Map<String, String>?,
    ) {
        val result =
            loadPicBitmaps(
                context,
                picMap,
                MAX_MEDIA_PIC_DIMENSION,
                MAX_MEDIA_PIC_PER_IMAGE_BYTES,
                MAX_MEDIA_PIC_TOTAL_BYTES,
            )
        if (result.icons.isEmpty()) return
        putPicsBundle(extras, result.icons)
        Logger.i(TAG, "媒体图片资源注入成功，共 ${result.icons.size} 个图片（总计 ${result.totalBytes} bytes）")
    }

    /**
     * 非媒体类型（复刻）：把图片下载/解码后以 [Icon] 写入 `miui.focus.pics` Bundle，返回实际写入的 key 集合。
     *
     * 复刻数据的图片来源可能是另一台设备（MIPUSH 场景，图片为 https URL）；本端是「客户端实现」，
     * 系统不会下载 URL，必须由应用把图片作为 Icon 资源提供，Json 里的 pic 只作为 pics Bundle 的 key。
     *
     * 这里只写 Bundle，不写单个 `miui.focus.pic_*` extra；由调用方依据返回值清理 `writePicMap`
     * 已写入的同名顶层 URL extra。
     *
     * @return 实际写入 Icon 的图片 key 集合（空集合表示未注入任何图片）
     */
    suspend fun injectPicMapIcons(
        context: Context,
        extras: Bundle,
        picMap: Map<String, String>?,
    ): Set<String> {
        val result =
            loadPicBitmaps(
                context,
                picMap,
                MAX_REPLICA_PIC_DIMENSION,
                MAX_REPLICA_PIC_PER_IMAGE_BYTES,
                MAX_REPLICA_PIC_TOTAL_BYTES,
            )
        if (result.icons.isEmpty()) return emptySet()
        // 依据《小米澎湃OS 岛通知开发指南》附录「图片数据参数：miui.focus.pics」：
        // 客户端实现把图片以 Icon 放进 miui.focus.pics Bundle，Json 里的 pic 只作为该 Bundle 的 key。
        putPicsBundle(extras, result.icons)
        Logger.i(TAG, "超级岛图片资源注入成功（Icon，仅写 pics Bundle），共 ${result.icons.size} 个图片（总计 ${result.totalBytes} bytes）")
        return result.icons.keys
    }

    /**
     * 清理已被 Icon 取代的顶层 `miui.focus.pic_*` URL extra。
     *
     * `writePicMap` 会为每张图片同时写入顶层 URL extra 与 `miui.focus.pics` Bundle。
     * 同一 key 已成功注入 Parcelable Icon 后，顶层 URL 是重复数据。
     * 仅移除确实注入成功的 key：注入失败、未执行注入或未被 Icon 使用的图片保留原有顶层 extra，
     * 以维持系统直接读取 URL 的兼容路径。
     *
     * @param extras 通知 extras
     * @param injectedKeys [injectPicMapIcons] 返回的、已成功写入 Icon 的图片 key 集合
     * @return 实际移除的 extra 数量
     */
    fun removeSupersededPicUrlExtras(
        extras: Bundle,
        injectedKeys: Set<String>,
    ): Int {
        if (injectedKeys.isEmpty()) return 0
        var removed = 0
        injectedKeys.forEach { key ->
            if (!key.startsWith(SuperIslandExtras.PIC_KEY_PREFIX)) return@forEach
            if (extras.containsKey(key)) {
                extras.remove(key)
                removed++
            }
        }
        if (removed > 0) {
            Logger.i(TAG, "已移除被 Icon 取代的顶层图片 URL extra，共 $removed 个")
        }
        return removed
    }

    /**
     * 下载/解码并缩放图片：仅处理规范的 `miui.focus.pic_` 前缀与合法链接，
     * 受数量（[SuperIslandImageSpec.MAX_IMAGE_COUNT]）、单张尺寸与总大小上限约束。
     */
    private suspend fun loadPicBitmaps(
        context: Context,
        picMap: Map<String, String>?,
        maxDimension: Int,
        maxPerImageBytes: Int,
        maxTotalBytes: Int,
    ): PicBitmapResult {
        if (picMap.isNullOrEmpty()) return PicBitmapResult(emptyMap(), 0)
        val icons = LinkedHashMap<String, ByteArray>()
        var totalBytes = 0
        picMap.forEach { (picKey, picUrl) ->
            if (icons.size >= SuperIslandImageSpec.MAX_IMAGE_COUNT) return@forEach
            if (!picKey.startsWith(SuperIslandExtras.PIC_KEY_PREFIX)) return@forEach
            if (!SuperIslandImageSpec.isPicEntryValid(picUrl)) return@forEach
            if (totalBytes >= maxTotalBytes) {
                Logger.w(TAG, "图片总大小已达上限，跳过后续图片: $picKey")
                return@forEach
            }
            val bitmap =
                try {
                    ImageUtils.loadBitmap(context, picUrl)
                } catch (e: CancellationException) {
                    // 协程取消必须原样抛出，避免被当作普通异常吞掉
                    throw e
                } catch (e: Exception) {
                    Logger.w(TAG, "图片加载失败 $picKey: ${e.message}")
                    null
                }
            if (bitmap != null) {
                // 按比例缩放到上限尺寸
                val scaled = ImageUtils.scaleDown(bitmap, maxDimension)
                // 单张必须真正落在上限内：encodePicData 内部逐级降质重压，
                // 仍无法满足上限时返回 null，此时拒绝该图片（不能只做总量检查）。
                val data =
                    encodePicData(scaled, maxPerImageBytes)
                        ?: run {
                            Logger.w(TAG, "图片超过单张大小限制($maxPerImageBytes bytes)，跳过: $picKey")
                            return@forEach
                        }
                if (totalBytes + data.size > maxTotalBytes) {
                    Logger.w(TAG, "图片超过总大小限制，跳过: $picKey (${data.size} bytes)")
                    return@forEach
                }
                icons[picKey] = data
                totalBytes += data.size
            }
        }
        return PicBitmapResult(icons, totalBytes)
    }

    /**
     * 将位图编码为图标数据，并保证结果不超过 [maxBytes]：
     * 优先 PNG 保留透明度；PNG 超限时改用 JPEG，并从高到低逐级降质重压；
     * 仍无法满足上限时返回 null，由调用方拒绝该图片（避免超限图片进入通知 extras）。
     *
     * @return 编码后的字节数组；无法压到 [maxBytes] 以内时返回 null
     */
    private fun encodePicData(
        bitmap: Bitmap,
        maxBytes: Int = MAX_MEDIA_PIC_PER_IMAGE_BYTES,
    ): ByteArray? {
        val pngOut = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, pngOut)
        val png = pngOut.toByteArray()
        if (png.size <= maxBytes) return png
        // PNG 过大时改用 JPEG（体积小得多；会丢透明通道，仅作体积兜底），逐级降质直到满足上限
        for (quality in JPEG_FALLBACK_QUALITIES) {
            val jpegOut = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, jpegOut)
            val jpeg = jpegOut.toByteArray()
            if (jpeg.size <= maxBytes) return jpeg
        }
        return null
    }

    /**
     * 把已编码的图标写入 `miui.focus.pics` Bundle。
     *
     * Json 里的 pic 只作为该 Bundle 的 key，系统按 key 取图。
     *
     * @param extras 目标 extras。
     * @param icons 图片键到已编码图标数据的映射。
     */
    private fun putPicsBundle(
        extras: Bundle,
        icons: Map<String, ByteArray>,
    ) {
        val picsBundle = Bundle()
        icons.forEach { (key, data) ->
            picsBundle.putParcelable(key, Icon.createWithData(data, 0, data.size))
        }
        extras.putBundle(SuperIslandExtras.KEY_PICS, picsBundle)
    }
}
