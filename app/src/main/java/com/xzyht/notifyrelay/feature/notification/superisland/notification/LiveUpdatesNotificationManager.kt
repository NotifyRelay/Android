package com.xzyht.notifyrelay.feature.notification.superisland.notification

import android.app.Notification
import android.content.Context
import android.os.Build
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.domain.feature.notification.superisland.notification.SuperIslandNotificationIds
import com.xzyht.notifyrelay.feature.notification.superisland.formatter.FormattedSuperIslandData
import com.xzyht.notifyrelay.feature.notification.superisland.formatter.SuperIslandDataFormatter
import com.xzyht.notifyrelay.superislandui.island.model.core.ParamV2

/**
 * 超级岛 Live Updates 进度通知的生命周期入口。
 *
 * 持有已初始化的上下文与发布通道；资格判定委托 [LiveUpdatesNotificationPolicy]，
 * 通知构建委托 [LiveUpdatesNotificationBuilder]，HTML 文本处理委托 [LiveUpdatesNotificationText]，
 * 异步图标加载与二次更新委托 [LiveUpdatesIconLoader]。
 */
object LiveUpdatesNotificationManager {
    private const val TAG = LiveUpdatesNotificationPolicy.TAG

    internal lateinit var appContext: Context
        private set

    private var notificationChannel: LiveUpdatesNotificationChannel? = null

    /** 返回已初始化的发布通道；未初始化时抛出异常，由调用方按各自失败语义处理。 */
    internal fun requireChannel(): LiveUpdatesNotificationChannel = notificationChannel ?: error("LiveUpdatesNotificationManager未初始化")

    /** 初始化上下文与发布通道并创建渠道；低于 API 36 时只记录日志并返回。 */
    fun initialize(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) {
            Logger.w(TAG, "当前Android版本不支持Live Updates")
            return
        }
        appContext = context.applicationContext
        val channel = LiveUpdatesNotificationChannel(appContext)
        notificationChannel = channel
        channel.createChannel()
    }

    /** 发布进度类型的 Live Update 通知；非进度类型、未达版本或发布异常返回 false。 */
    fun showLiveUpdate(
        sourceId: String,
        title: String?,
        text: String?,
        appName: String?,
        formattedData: FormattedSuperIslandData,
        overrideNotificationId: Int? = null,
    ): Boolean {
        // 版本门控与开关校验位于 try 之外，异常继续向上传播
        if (!LiveUpdatesNotificationPolicy.checkPublishEligibility(notificationChannel?.notificationManager)) {
            return false
        }

        try {
            val notificationId = overrideNotificationId ?: SuperIslandNotificationIds.liveUpdates(sourceId)
            val paramV2 = formattedData.paramV2

            if (formattedData.resolvedPicMap.isNotEmpty()) {
                Logger.d(TAG, "收到picMap，包含 ${formattedData.resolvedPicMap.size} 个图标资源 ${formattedData.resolvedPicMap.keys}")
            } else {
                Logger.d(TAG, "picMap为空或null")
            }

            // 仅处理进度类型通知
            if (!SuperIslandDataFormatter.isProgressType(paramV2)) {
                Logger.i(TAG, "非进度类型通知，跳过处理 $sourceId")
                return false
            }

            val notification =
                LiveUpdatesNotificationBuilder.buildInitialNotification(
                    context = appContext,
                    sourceId = sourceId,
                    title = title,
                    text = text,
                    appName = appName,
                    formattedData = formattedData,
                    paramV2 = paramV2,
                    notificationId = notificationId,
                )

            postNotification(
                sourceId = sourceId,
                notificationId = notificationId,
                paramV2 = paramV2,
                picMap = formattedData.resolvedPicMap,
                notification = notification,
            )
            return true
        } catch (e: Exception) {
            Logger.e(TAG, "发送Live Update通知失败: ${e.message}")
            e.printStackTrace()
            return false
        }
    }

    /**
     * 校验可提升特性后发布通知，并触发异步图标加载以获得二次更新。
     *
     * `hasPromotableCharacteristics()` 不可提升时只记日志、不阻断发布；低版本跳过校验。
     */
    private fun postNotification(
        sourceId: String,
        notificationId: Int,
        paramV2: ParamV2?,
        picMap: Map<String, String>,
        notification: Notification?,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            try {
                val hasPromotable = notification?.hasPromotableCharacteristics()
                hasPromotable?.let {
                    if (!it) {
                        Logger.w(TAG, "通知不具有可提升特性 - Live Updates可能无法正常显示")
                    }
                }
            } catch (e: Exception) {
                Logger.w(TAG, "检查通知可提升特性失败 " + e.message)
            }
        }

        requireChannel().notificationManager.notify(notificationId, notification)

        // 与原实现一致：通知已发布后，即使随后图标加载启动失败也不回滚为失败
        LiveUpdatesIconLoader.loadIconsAndUpdateNotification(sourceId, notificationId, paramV2, picMap)
    }

    /**
     * Live Updates 通知撤回的唯一入口：版本门控 →（未初始化则尝试初始化）→ 取消推导 id；
     * 失败只记日志、不抛出。
     *
     * @param context 传入时先 [initialize]（幂等）；不传则沿用已初始化的状态。
     * @return true 表示已实际执行取消（或无需取消），false 表示版本不满足或缺少初始化上下文。
     */
    fun dismiss(
        sourceId: String,
        context: Context? = null,
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) {
            Logger.w(TAG, "当前Android版本不支持Live Updates")
            return false
        }
        try {
            if (context != null) {
                initialize(context)
            } else if (notificationChannel == null) {
                Logger.w(TAG, "LiveUpdatesNotificationManager未初始化，尝试初始化")
                if (::appContext.isInitialized) {
                    initialize(appContext)
                } else {
                    Logger.w(TAG, "无法初始化LiveUpdatesNotificationManager，缺少上下文")
                    return false
                }
            }
            val notificationId = SuperIslandNotificationIds.liveUpdates(sourceId)
            notificationChannel!!.notificationManager.cancel(notificationId)
            return true
        } catch (e: Exception) {
            Logger.e(TAG, "取消Live Update通知失败: ${e.message}")
            return false
        }
    }
}
