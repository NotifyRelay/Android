package com.xzyht.notifyrelay.feature.notification.superisland.notification

import android.R
import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.app.NotificationCompat
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.feature.notification.superisland.SuperIslandConfigUtils
import com.xzyht.notifyrelay.feature.notification.superisland.formatter.SuperIslandStructuredPayloads
import com.xzyht.notifyrelay.feature.notification.superisland.formatter.SuperIslandStructuredPictures
import com.xzyht.notifyrelay.superislandui.island.parse.AComponent
import com.xzyht.notifyrelay.superislandui.island.parse.BComponent
import com.xzyht.notifyrelay.superislandui.island.parse.BSameWidthDigitInfo
import com.xzyht.notifyrelay.superislandui.island.parse.aContent
import com.xzyht.notifyrelay.superislandui.island.parse.aPicKey
import com.xzyht.notifyrelay.superislandui.island.parse.aTitle
import com.xzyht.notifyrelay.superislandui.island.parse.bContent
import com.xzyht.notifyrelay.superislandui.island.parse.bPicKey
import com.xzyht.notifyrelay.superislandui.island.parse.bProgress
import com.xzyht.notifyrelay.superislandui.island.parse.bProgressColorReach
import com.xzyht.notifyrelay.superislandui.island.parse.bProgressColorUnReach
import com.xzyht.notifyrelay.superislandui.island.parse.bProgressIsCCW
import com.xzyht.notifyrelay.superislandui.island.parse.bTitle
import com.xzyht.notifyrelay.superislandui.island.parse.isTimerType
import com.xzyht.notifyrelay.superislandui.island.parse.textToRender
import com.xzyht.notifyrelay.superislandui.island.render.ProgressBitmapRenderer
import com.xzyht.notifyrelay.superislandui.island.render.TextBitmapRenderer
import kotlinx.coroutines.CancellationException

/**
 * 胶囊兼容复刻通知的构建。
 *
 * 负责标准通知字段（含计时器状态文案）、点击与删除意图保留、
 * 超级岛结构化数据与图片 Icon 注入，以及小图标解析后的反射注入。
 * 非计时器与计时器两条字段路径按 B 区组件状态分流。
 */
internal object ReplicaCapsuleNotificationBuilder {
    private const val TAG = "超级岛通知生成"

    /** 构建胶囊兼容的通知，设置标准字段、结构化数据与默认小图标占位。 */
    suspend fun buildCapsuleCompatibleNotification(
        context: Context,
        builder: NotificationCompat.Builder,
        content: ReplicaContent,
        aComponent: AComponent?,
        bComponent: BComponent?,
        isTimerType: Boolean,
    ): NotificationCompat.Builder {
        val title = content.title
        val text = content.text
        val appName = content.appName
        val picMap = content.picMap
        val paramV2Raw = content.paramV2Raw
        val localSampleMs = content.localSampleMs
        try {
            val aTitle = aComponent.aTitle
            val aContent = aComponent.aContent
            val bTitle = bComponent.bTitle(localSampleMs)
            val bContent = bComponent.bContent(localSampleMs)

            // 计时器状态文案：标题显示状态，内容显示应用名
            if (isTimerType && bComponent is BSameWidthDigitInfo && bComponent.timer != null) {
                val timer = bComponent.timer
                val timerTitle =
                    timer?.let {
                        when (it.timerType) {
                            -2 -> "暂停"
                            -1 -> "倒计时中"
                            1 -> "正计时中"
                            2 -> "暂停"
                            else -> title ?: appName ?: "超级岛通知"
                        }
                    }
                val timerContent = appName ?: "超级岛通知"

                builder
                    .setContentTitle(timerTitle)
                    .setContentText(timerContent)
                    .setSubText(appName ?: "超级岛通知")
                    .setShortCriticalText(timerTitle)
            } else {
                val timerText =
                    when (bComponent) {
                        is BSameWidthDigitInfo -> {
                            null
                        }
                        else -> null
                    }

                val capsuleTitle = aTitle ?: bTitle ?: title
                val capsuleText = timerText ?: aContent ?: bContent ?: text
                val capsuleSubText = appName ?: "超级岛通知"
                val capsuleShortText = timerText ?: bTitle ?: bContent ?: aTitle ?: aContent ?: text

                builder
                    .setContentTitle(capsuleTitle ?: capsuleSubText)
                    .setContentText(capsuleText ?: "")
                    .setSubText(capsuleSubText)
                    .setShortCriticalText(capsuleShortText ?: "")
            }

            // 不设置 setRequestPromotedOngoing(true)：常驻提升态会让系统按 promoted 路径渲染，
            // 大岛展开只能看到小岛兜底数据。setOngoing 由调用方基础 builder 保留。
            builder
                .setOnlyAlertOnce(true)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setPriority(NotificationCompat.PRIORITY_HIGH)

            // 右胶囊文本写入 miui.focus.param 由公共结构化数据工具完成
            val superIslandInjectionEnabled = SuperIslandConfigUtils.isSuperIslandSpecInjectionEnabled()
            if (superIslandInjectionEnabled) {
                SuperIslandStructuredPayloads.writeReplicaPayload(
                    builder = builder,
                    context = context,
                    paramV2Raw = paramV2Raw,
                    picMap = picMap,
                    title = title,
                )
            }

            // 「客户端实现」方式下系统不下载 JSON 中 pic 引用的 URL，图片须以 Parcelable Icon 写入 miui.focus.pics，
            // 否则大岛展开态引用图片的组件会退化；仅移除确实注入成功的同名顶层 URL extra。
            if (superIslandInjectionEnabled) {
                val injectedKeys =
                    SuperIslandStructuredPictures.injectPicMapIcons(
                        context = context,
                        extras = builder.extras,
                        picMap = picMap,
                    )
                SuperIslandStructuredPictures.removeSupersededPicUrlExtras(
                    extras = builder.extras,
                    injectedKeys = injectedKeys,
                )
            }

            // 系统小图标占位，实际图标由调用方在 build 后注入
            builder.setSmallIcon(R.drawable.stat_notify_more)
        } catch (e: CancellationException) {
            // 协程取消必须原样抛出，避免被下面的 catch(Exception) 吞掉并继续走 notify 流程
            throw e
        } catch (e: Exception) {
            Logger.w(TAG, "超级岛 构建胶囊兼容通知失败: ${e.message}")
        }

        return builder
    }

    /** 构建胶囊兼容通知并注入解析出的小图标；取消原样抛出，其他异常回退为原 builder 构建的通知。 */
    suspend fun buildCapsuleCompatibleNotificationWithIconInjection(
        context: Context,
        builder: NotificationCompat.Builder,
        content: ReplicaContent,
        aComponent: AComponent?,
        bComponent: BComponent?,
        isTimerType: Boolean,
    ): Notification {
        val picMap = content.picMap
        try {
            val capsuleBuilder =
                buildCapsuleCompatibleNotification(
                    context = context,
                    builder = builder,
                    content = content,
                    aComponent = aComponent,
                    bComponent = bComponent,
                    isTimerType = isTimerType,
                )

            val notification = capsuleBuilder.build()
            val smallIconBitmap = resolveSmallIconBitmap(context, picMap, aComponent, bComponent)

            if (smallIconBitmap == null) {
                Logger.d(TAG, "超级岛 没有生成位图，使用本应用图标作为默认图标")
            } else {
                Logger.d(TAG, "超级岛 成功生成小图标")
            }

            ReplicaSmallIconWriter.injectSmallIcon(notification, smallIconBitmap)
            return notification
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(TAG, "超级岛 构建胶囊兼容通知并注入图标失败 ${e.message}")
            e.printStackTrace()
            return builder.build()
        }
    }

    /**
     * 解析小图标位图，优先级：进度位图 → 文本位图（非计时器）→ A/B 区图片键 → 应用图标 → null。
     */
    private suspend fun resolveSmallIconBitmap(
        context: Context,
        picMap: Map<String, String>?,
        aComponent: AComponent?,
        bComponent: BComponent?,
    ): Bitmap? {
        val aPicKey = aComponent.aPicKey
        val bPicKey = bComponent.bPicKey
        val bProgress = bComponent.bProgress
        val bProgressColorReach = bComponent.bProgressColorReach
        val bProgressColorUnReach = bComponent.bProgressColorUnReach
        val bProgressIsCCW = bComponent.bProgressIsCCW

        Logger.d(TAG, "超级岛 处理小图标位图 - bProgress: $bProgress")
        if (bProgress != null) {
            Logger.d(TAG, "超级岛 使用进度数据生成位图")
            val bitmap = ProgressBitmapRenderer.progressToBitmap(bProgress, bProgressColorReach, bProgressColorUnReach, bProgressIsCCW)?.asAndroidBitmap()
            Logger.d(TAG, "超级岛 进度位图生成结果: ${bitmap != null}")
            if (bitmap != null) return bitmap
        }

        val isTimerType = bComponent.isTimerType
        if (!isTimerType) {
            val aText = aComponent.aTitle ?: aComponent.aContent
            val textToRender =
                if (!aText.isNullOrBlank()) {
                    aText
                } else {
                    bComponent.textToRender
                }

            Logger.d(TAG, "超级岛 处理文本位图 - textToRender: $textToRender")
            if (!textToRender.isNullOrBlank()) {
                Logger.d(TAG, "超级岛 使用文本生成位图")
                val albumBitmap = ReplicaIconBitmapLoader.loadAlbumBitmapOrNull(context, picMap, textToRender.length)
                val bitmap = TextBitmapRenderer.textToBitmap(textToRender, BitmapTextMeasurer.get(context), albumBitmap = albumBitmap?.asImageBitmap())?.asAndroidBitmap()
                Logger.d(TAG, "超级岛 文本位图生成结果: ${bitmap != null}")
                if (bitmap != null) return bitmap
            }
        } else {
            Logger.d(TAG, "超级岛 计时器类型，保留之前的小图标，不生成文本位图")
        }

        val picKeyToUse = aPicKey ?: bPicKey
        Logger.d(TAG, "超级岛 处理 A 区图标或B区图标 - picKeyToUse: $picKeyToUse, picMap: ${picMap?.keys}")
        if (!picKeyToUse.isNullOrBlank() && !picMap.isNullOrEmpty()) {
            val picUrl = picMap[picKeyToUse]
            if (!picUrl.isNullOrBlank()) {
                Logger.d(TAG, "超级岛 使用 A 区图标或B区图标作为小图标")
                val bitmap = ReplicaIconBitmapLoader.downloadBitmap(context, picUrl)
                if (bitmap != null) {
                    Logger.d(TAG, "超级岛 A 区图标或B区图标加载成功")
                    return bitmap
                } else {
                    Logger.w(TAG, "超级岛 A 区图标或B区图标加载失败")
                }
            }
        }

        val appIconKey = "miui.focus.pic_app_icon"
        Logger.d(TAG, "超级岛 处理应用图标 - appIconKey: $appIconKey, picMap: ${picMap?.keys}")
        if (!picMap.isNullOrEmpty() && picMap.containsKey(appIconKey)) {
            val appIconUrl = picMap[appIconKey]
            if (!appIconUrl.isNullOrBlank()) {
                Logger.d(TAG, "超级岛 使用应用图标作为小图标")
                val bitmap = ReplicaIconBitmapLoader.downloadBitmap(context, appIconUrl)
                if (bitmap != null) {
                    Logger.d(TAG, "超级岛 应用图标加载成功")
                    return bitmap
                } else {
                    Logger.w(TAG, "超级岛 应用图标加载失败")
                }
            }
        }

        Logger.d(TAG, "超级岛 没有生成小图标")
        return null
    }
}
