package com.xzyht.notifyrelay.feature.notification.superisland.notification

import android.R
import android.app.Notification
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.IconCompat
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.feature.notification.superisland.SuperIslandConfigUtils
import com.xzyht.notifyrelay.feature.notification.superisland.formatter.FormattedSuperIslandData
import com.xzyht.notifyrelay.feature.notification.superisland.formatter.SuperIslandStructuredPayloads
import com.xzyht.notifyrelay.superislandui.island.model.core.ParamV2

/**
 * Live Updates 通知构建：渠道基础字段、首次展示通知与结构化数据注入。
 *
 * 仅构建通知对象，不发布、不下载图标；首次展示优先使用已缓存的小图标，
 * 异步图标加载后由 [LiveUpdatesIconLoader] 重建通知。
 */
internal object LiveUpdatesNotificationBuilder {
    private const val TAG = LiveUpdatesNotificationPolicy.TAG

    /** 渠道基础字段：常驻、服务类别、公开可见与提升通知标记。 */
    fun buildBaseNotification(context: Context): NotificationCompat.Builder =
        NotificationCompat
            .Builder(context, LiveUpdatesNotificationText.CHANNEL_ID)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setRequestPromotedOngoing(true)

    /**
     * 构建首次展示的通知（基础样式 + 缓存图标 + 关键文本 + 操作按钮 + 进度样式 + 结构化数据）。
     *
     * 进度样式构建失败时由 [LiveUpdatesProgressStyleBuilder] 返回基础构建器；
     * 无 `paramV2` 时返回 null。
     */
    fun buildInitialNotification(
        context: Context,
        sourceId: String,
        title: String?,
        text: String?,
        appName: String?,
        formattedData: FormattedSuperIslandData,
        paramV2: ParamV2?,
        notificationId: Int,
    ): Notification? {
        // 浮窗开启时为通知设置点击与删除意图；列表模式（浮窗关闭）也需要点击意图用于切换
        val needClickIntent = SuperIslandConfigUtils.needClickIntent()

        val deleteIntent =
            if (needClickIntent) {
                NotificationIntentFactory.createDeleteIntent(context, notificationId)
            } else {
                null
            }

        val contentIntent =
            if (needClickIntent) {
                NotificationIntentFactory.createPendingContentIntent(
                    context = context,
                    notificationId = notificationId,
                    sourceId = sourceId,
                    title = title,
                    text = text,
                    appName = appName,
                    paramV2Raw = formattedData.paramV2Raw,
                )
            } else {
                null
            }

        val notificationBuilder =
            buildBaseNotification(context)
                .setContentTitle(title ?: appName ?: "超级岛通知")
                .setContentText(text ?: "未知")
                .setSmallIcon(R.drawable.stat_notify_more)

        if (needClickIntent) {
            notificationBuilder
                .setDeleteIntent(deleteIntent)
                .setContentIntent(contentIntent)
        }

        // 优先用已缓存的前进指示器图标作为小图标
        if (formattedData.resolvedPicMap.isNotEmpty()) {
            val possibleIconKeys =
                listOf(
                    paramV2?.progressInfo?.picForward,
                    paramV2?.multiProgressInfo?.picForward,
                    paramV2?.multiProgressInfo?.picForwardBox,
                    paramV2?.progressInfo?.picMiddle,
                    paramV2?.multiProgressInfo?.picMiddle,
                )

            val iconKey =
                possibleIconKeys.firstOrNull { key ->
                    key != null && formattedData.resolvedPicMap.containsKey(key)
                }

            if (iconKey != null) {
                val iconUrl = formattedData.resolvedPicMap[iconKey]
                if (iconUrl != null) {
                    val cachedBitmap = LiveUpdatesIconLoader.iconCache.get(iconUrl)
                    if (cachedBitmap != null) {
                        notificationBuilder.setSmallIcon(IconCompat.createWithBitmap(cachedBitmap))
                    }
                }
            }
        }

        val (processedTitle, processedContent) =
            LiveUpdatesNotificationText.processHtmlText(
                paramV2?.baseInfo?.title,
                paramV2?.baseInfo?.content,
            )

        // 状态栏关键文本优先用处理后的标题，再依次回退到内容、标题、应用名；空白与缺失同义
        val shortText =
            when {
                processedTitle.isNotBlank() -> processedTitle
                processedContent.isNotBlank() -> processedContent
                title?.isNotBlank() == true -> title
                appName?.isNotBlank() == true -> appName
                else -> " "
            }
        notificationBuilder.setShortCriticalText(shortText)

        // 操作按钮只展示标题，单个按钮添加失败只记日志
        paramV2?.actions?.let {
            for (action in it) {
                try {
                    notificationBuilder.addAction(
                        NotificationCompat.Action
                            .Builder(
                                null,
                                action.actionTitle ?: "操作",
                                null,
                            ).build(),
                    )
                } catch (e: Exception) {
                    Logger.w(TAG, "添加操作按钮失败: ${e.message}")
                }
            }
        }

        val finalBuilder =
            paramV2?.let { LiveUpdatesProgressStyleBuilder.buildProgressStyleNotification(notificationBuilder, it, formattedData.resolvedPicMap) }

        finalBuilder?.let { addSuperIslandStructuredData(context, it, paramV2, formattedData.paramV2Raw, formattedData.resolvedPicMap) }

        return finalBuilder?.build()
    }

    private fun addSuperIslandStructuredData(
        context: Context,
        builder: NotificationCompat.Builder,
        paramV2: ParamV2?,
        paramV2Raw: String?,
        picMap: Map<String, String>?,
    ) {
        if (SuperIslandConfigUtils.isSuperIslandSpecInjectionEnabled()) {
            SuperIslandStructuredPayloads.writeReplicaPayload(
                builder = builder,
                context = context,
                paramV2Raw = paramV2Raw,
                picMap = picMap,
                title = paramV2?.baseInfo?.title,
            )
        }
    }
}
