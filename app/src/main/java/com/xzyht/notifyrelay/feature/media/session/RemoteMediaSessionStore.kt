package com.xzyht.notifyrelay.feature.media.session

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.core.NativeCore
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.media.MediaSessionSnapshot
import com.xzyht.notifyrelay.feature.media.sample.MediaStateApplier
import com.xzyht.notifyrelay.feature.media.sample.toMediaProgress
import com.xzyht.notifyrelay.feature.media.sample.toSnapshot
import com.xzyht.notifyrelay.feature.notification.superisland.replica.FloatingReplicaManager
import com.xzyht.notifyrelay.feature.notification.superisland.store.SuperIslandSourceStore
import com.xzyht.notifyrelay.superislandui.island.model.component.MediaSessionData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * 远端媒体会话状态与串行入口。
 *
 * 当前会话、当前设备与三个按设备索引的缓存只在主线程 [handler] 上读写；
 * 入站处理、清理、单设备拆卸都投递到同一 handler，保证会话状态变更串行。
 * 分设备会话映射流由本对象唯一发布，UI 端口直接暴露同一流。
 */
internal object RemoteMediaSessionStore {
    private const val TAG = "RemoteMediaSessionManager"

    /** 固定 sourceKey 前缀，以设备为单位。 */
    private const val SOURCE_KEY_PREFIX = "media_island"

    // 会话和设备信息，需要线程安全访问
    @Volatile
    private var currentSession: MediaSessionData? = null

    @Volatile
    private var currentDevice: DeviceInfo? = null

    private val _sessions = MutableStateFlow<Map<String, MediaSessionSnapshot>>(emptyMap())
    val sessions: StateFlow<Map<String, MediaSessionSnapshot>> = _sessions.asStateFlow()

    // 应用上下文，供清理循环读取。
    // @Volatile：既被 onMediaMessageReceived 的惰性初始化守卫跨线程读取，也被 CleanupHost 回调读取，
    // 保证 init() 写入对其他线程立即可见（与 currentSession / currentDevice 保持一致）。
    @Volatile
    private var applicationContext: Context? = null

    // 媒体会话特征ID缓存，用于sourceId计算
    private val mediaFeatureIdCache = ConcurrentHashMap<String, String>()

    // 媒体会话最后更新时间缓存
    private val mediaLastUpdateTime = ConcurrentHashMap<String, Long>()

    // 媒体会话数据缓存，用于定时复传（与 MediaSessionResender 共用同一份，保证 map 与 handler 同源）
    private val mediaSessionCache = ConcurrentHashMap<String, MediaSessionCacheDataHolder>()

    // 用于处理延迟任务的Handler（所有操作都在主线程串行执行）
    private val handler = Handler(Looper.getMainLooper())

    /** 保存应用上下文并绑定清理循环宿主；幂等，重复调用只覆盖同值上下文并重新绑定。 */
    fun init(context: Context) {
        applicationContext = context.applicationContext
        // 绑定清理循环宿主（提供同源 handler / 上下文 / 缓存与单设备拆卸实现）
        MediaSessionTimeoutCleaner.bind(
            object : MediaSessionTimeoutCleaner.CleanupHost {
                override val handler: Handler
                    get() = this@RemoteMediaSessionStore.handler

                override val applicationContext: Context?
                    get() = this@RemoteMediaSessionStore.applicationContext

                override val mediaLastUpdateTime: ConcurrentHashMap<String, Long>
                    get() = this@RemoteMediaSessionStore.mediaLastUpdateTime

                override fun closeSessionByUuid(deviceUuid: String) {
                    this@RemoteMediaSessionStore.closeSessionByUuid(deviceUuid)
                }
            },
        )

        val mode = RemoteMediaReceivePolicy.getReceiveMode()
        Logger.i(TAG, "远端媒体超级岛接收模式: $mode")
    }

    fun onMediaMessageReceived(
        context: Context,
        json: JSONObject,
        device: DeviceInfo,
    ) {
        // 惰性初始化：首次收到消息时兜底执行，保证 MediaSessionTimeoutCleaner.bind() 触发（host 非空），
        // 避免清理链路静默失效。init() 内部操作幂等（设 applicationContext + bind + 读 receiveMode + 日志）。
        // 刻意放在 handler.post 之外：init() 含 Storage 读盘，留在调用方线程可避免主线程 I/O 阻塞；
        // 代价是两个并发首帧可能各执行一次 init()（幂等，bind 结果相同），故不引入同步。
        if (applicationContext == null) {
            init(context)
        }
        // 所有入口逻辑都串行在 handler 上执行，保护会话状态读写和清理循环调度
        handler.post {
            processMediaMessageOnHandler(context, json, device)
        }
    }

    private fun processMediaMessageOnHandler(
        context: Context,
        json: JSONObject,
        device: DeviceInfo,
    ) {
        if (!RemoteMediaReceivePolicy.shouldReceiveMediaMessage()) {
            Logger.d(TAG, "远端媒体消息未接收或未满足音频条件，伪造结束以关闭浮窗")
            closeSessionForDevice(device)
            return
        }

        try {
            val frame = RemoteMediaInboundParser.parse(json, System.currentTimeMillis()) ?: return
            val sourceKey = SOURCE_KEY_PREFIX + "_" + device.uuid

            if (frame.isEnd) {
                Logger.i(TAG, "收到媒体会话结束包，关闭浮窗: ${device.displayName}")
                closeSessionForDevice(device)
                return
            }

            val title = frame.title
            val text = frame.text
            val hasProgress = frame.progressPositionMs != null
            if (title.isBlank() && text.isBlank()) {
                Logger.w(TAG, "收到空的媒体会话数据，继续处理以保持浮窗活跃")
            }

            val oldSession = mediaSessionCache[device.uuid]?.session
            val finalTitle = title.ifBlank { oldSession?.title ?: "" }
            val finalText = text.ifBlank { oldSession?.text ?: "" }
            val finalCoverUrl = frame.coverUrl.ifBlank { oldSession?.coverUrl }

            currentSession =
                MediaSessionData(
                    packageName = frame.packageName,
                    appName = frame.appName,
                    title = finalTitle,
                    text = finalText,
                    coverUrl = finalCoverUrl,
                    deviceName = device.displayName,
                    timestamp = frame.timestamp,
                    positionMs = frame.progressPositionMs ?: oldSession?.positionMs,
                    durationMs = frame.progressDurationMs ?: oldSession?.durationMs,
                    isPlaying = if (hasProgress) frame.progressPlaying else oldSession?.isPlaying ?: false,
                    sampledAtMs = if (hasProgress) frame.progressSampledAtMs else oldSession?.sampledAtMs ?: 0L,
                )
            currentDevice = device

            val currentFeatureId =
                NativeCore.computeFeatureId(
                    frame.packageName,
                    "",
                    title,
                    text,
                    "",
                )

            mediaFeatureIdCache[device.uuid] = currentFeatureId
            mediaLastUpdateTime[device.uuid] = System.currentTimeMillis()
            MediaSessionTimeoutCleaner.cleanupTimeoutSessionsOnHandler()
            MediaSessionResender.setupResendTask(
                handler = handler,
                mediaLastUpdateTime = mediaLastUpdateTime,
                mediaSessionCache = mediaSessionCache,
                sourceKeyPrefix = SOURCE_KEY_PREFIX,
                context = context,
                deviceUuid = device.uuid,
                session = currentSession!!,
                device = device,
                timeoutMs = MEDIA_SESSION_TIMEOUT_MS,
            )
            // 有活跃会话，确保清理循环运行（已在 handler 线程，直接执行）
            MediaSessionTimeoutCleaner.ensureCleanupLoopOnHandler()

            publishSessions()

            val currentState = MediaStateApplier.buildMediaState(finalTitle, finalText, finalCoverUrl)
            MediaStateApplier.applyMediaSessionState(
                sourceKey,
                currentState,
                frame.appName,
                context,
                currentSession?.toMediaProgress(),
            )

            Logger.i(TAG, "更新远端媒体会话: $title - $text (来自 ${device.displayName})")
        } catch (e: Exception) {
            Logger.e(TAG, "处理远端媒体消息失败", e)
        }
    }

    /**
     * 清除所有设备的媒体会话。
     *
     * 会话状态（currentSession/currentDevice/三个 map）与清理循环均由 handler 线程串行读写，
     * 故此处先 post 到同源 handler 再执行，避免与入站处理并发操作同一批字段
     * 导致会话「复活」或读到中间态。
     */
    fun clearSession() {
        handler.post { clearSessionOnHandler() }
    }

    private fun clearSessionOnHandler() {
        mediaFeatureIdCache.keys.forEach { deviceUuid ->
            val sourceKey = SOURCE_KEY_PREFIX + "_" + deviceUuid
            try {
                closeSessionByUuid(deviceUuid)
            } catch (e: Exception) {
                Logger.e(TAG, "关闭媒体超级岛浮窗失败: $sourceKey", e)
            }
        }
        mediaFeatureIdCache.clear()
        mediaLastUpdateTime.clear()
        mediaSessionCache.clear()
        currentSession = null
        currentDevice = null
        _sessions.value = emptyMap()
        MediaSessionTimeoutCleaner.stopCleanupLoop()
    }

    private fun closeSessionForDevice(device: DeviceInfo) {
        // 无活跃会话时跳过，避免反复 dismiss 已关闭的 sourceKey 产生无谓日志
        if (!mediaSessionCache.containsKey(device.uuid) &&
            !mediaFeatureIdCache.containsKey(device.uuid) &&
            currentDevice?.uuid != device.uuid
        ) {
            return
        }
        closeSessionByUuid(device.uuid)
    }

    /**
     * 关闭单个设备会话的统一拆卸（供清理循环与 closeSessionForDevice 共用，并作为 CleanupHost 实现）。
     * 取消复传、移除 Store、关闭浮窗、清三个 map、清当前指针，保持原时序语义不变。
     */
    fun closeSessionByUuid(deviceUuid: String) {
        val sourceKey = SOURCE_KEY_PREFIX + "_" + deviceUuid
        try {
            // 取消复传任务（依赖同源 handler + 同源 mediaSessionCache）
            MediaSessionResender.cancelResendTask(handler, mediaSessionCache, deviceUuid)
            // 从Store中移除
            SuperIslandSourceStore.removeExact(sourceKey)
            // 关闭浮窗
            FloatingReplicaManager
                .dismissBySource(sourceKey)
            // 清除缓存
            mediaFeatureIdCache.remove(deviceUuid)
            mediaLastUpdateTime.remove(deviceUuid)
            mediaSessionCache.remove(deviceUuid)
            // 如果是当前会话，清除当前会话
            if (currentDevice?.uuid == deviceUuid) {
                currentSession = null
                currentDevice = null
                _sessions.value = emptyMap()
            }
        } catch (e: Exception) {
            Logger.e(TAG, "关闭媒体超级岛浮窗失败: $sourceKey", e)
        }
    }

    fun getCurrentSession(): MediaSessionData? = currentSession

    fun getCurrentDevice(): DeviceInfo? = currentDevice

    /** 把当前会话发布到分设备映射流；由 handler 线程在会话写入后调用。 */
    private fun publishSessions() {
        val device = currentDevice ?: return
        val session = currentSession ?: return
        _sessions.value = mapOf(device.uuid to session.toSnapshot())
    }
}
