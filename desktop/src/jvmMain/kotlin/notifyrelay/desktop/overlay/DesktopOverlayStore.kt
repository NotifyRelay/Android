package notifyrelay.desktop.overlay

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import notifyrelay.domain.feature.media.MediaSessionSnapshot
import notifyrelay.domain.feature.notification.superisland.replica.ReplicaExpiry
import notifyrelay.overlay.api.BalanceSnapshot
import notifyrelay.overlay.api.BatteryDevice
import notifyrelay.overlay.api.KeyboardStateSnapshot

/** 媒体业务标识。 */
internal const val BUSINESS_MEDIA = "media"

/**
 * 叠加层显示状态。
 *
 * 数据层写入，窗口读取并渲染；双方不直接持有对方实例。
 */
internal object DesktopOverlayStore {
    init {
        // 超级岛超时回收与展开收起都由 OverlayClock 推进：
        // 挂在组合树的 LaunchedEffect 会随录制器重建被中断，条目就再也不会被清理。
        OverlayClock.register { now -> pruneSuperIslands(now) }
    }

    /** 各设备的媒体会话，键为设备 uuid；本机用 [LOCAL_KEY]。 */
    val mediaSessions = mutableStateMapOf<String, MediaSessionSnapshot>()

    /** 超级岛条目，键为 sourceKey。 */
    val superIslands = mutableStateMapOf<String, SuperIslandEntry>()

    /** 通知卡片，按到达顺序入队；收起后转图标态，超时移除。 */
    val notifications = mutableStateListOf<NotificationEntry>()

    /** 本机会话的键。 */
    const val LOCAL_KEY = "local"

    /** 媒体会话更新。 */
    fun putMedia(
        deviceUuid: String,
        snapshot: MediaSessionSnapshot,
    ) {
        mediaSessions[deviceUuid] = snapshot
    }

    /** 媒体会话移除。 */
    fun removeMedia(deviceUuid: String) {
        mediaSessions.remove(deviceUuid)
    }

    /**
     * 超级岛更新。
     *
     * 两条时刻分别推进，互不替代：
     * - [SuperIslandEntry.receivedAt] 每次报文到达都刷新，表达「来源仍然存在」，是超时回收的唯一判据；
     * - [SuperIslandEntry.updatedAt] 只在标题、正文、paramV2 或图片真正变化时刷新，表达「内容何时变化」，
     *   决定是否重新展开以及计时器的换算基准。
     *
     * 两者分开是因为对端在来源存活期间会周期性重发同一份内容：只按到达时刻回收会让条目永不消失，
     * 只按内容变化时刻回收则会让仍在重发的条目在 12 秒后被摘掉、下一轮重发又重建并重新展开。
     */
    fun putSuperIsland(entry: SuperIslandEntry) {
        val previous = superIslands[entry.sourceKey]
        if (previous == null) {
            superIslands[entry.sourceKey] = entry
            return
        }
        superIslands[entry.sourceKey] =
            if (previous.hasSameContent(entry)) {
                previous.copy(receivedAt = entry.receivedAt)
            } else {
                entry
            }
    }

    /** 超级岛移除；同时释放它的展开状态，避免按来源累积。 */
    fun removeSuperIsland(sourceKey: String) {
        superIslands.remove(sourceKey)
        SuperIslandExpansionHolder.release(sourceKey)
    }

    /**
     * 清理超过展示时限的超级岛。
     *
     * 判据是「距最近一次收到该来源报文」的时长，不区分该报文是否改变了内容：
     * 保活重发证明来源仍在，条目应当继续展示。过期判据与时限都取自公共层
     * [ReplicaExpiry] / [ReplicaTiming]，与 Android 端同一口径。
     *
     * @return 被移除的条数
     */
    fun pruneSuperIslands(now: Long = System.currentTimeMillis()): Int {
        val expired =
            superIslands
                .filterValues { entry ->
                    ReplicaExpiry.isExpired(
                        lastSeenAtMs = entry.receivedAt,
                        isMedia = entry.business == BUSINESS_MEDIA,
                        nowMs = now,
                    )
                }.keys
                .toList()
        expired.forEach { removeSuperIsland(it) }
        return expired.size
    }

    /**
     * 距最近一次条目过期还有多少毫秒；无条目时为 null。
     *
     * 供回收循环按时唤醒：固定周期轮询会让实际存活最长翻倍，
     * 因为条目到达时刻与轮询相位无关。
     */
    fun nextSuperIslandExpiryInMs(now: Long = System.currentTimeMillis()): Long? =
        superIslands.values.minOfOrNull { entry ->
            ReplicaExpiry.remainingMs(
                lastSeenAtMs = entry.receivedAt,
                isMedia = entry.business == BUSINESS_MEDIA,
                nowMs = now,
            )
        }

    /**
     * 是否存在正在播放的媒体。
     *
     * 频谱与收起态进度环按时间连续推进，场景录制据此判断是否需要每帧刷新。
     */
    fun hasPlayingMedia(): Boolean = mediaSessions.values.any { it.isPlaying }

    /**
     * 入队一条通知卡片。
     *
     * 同一 id 已在队列里时替换而非追加：对端可能重发同一条通知。
     */
    fun addNotification(entry: NotificationEntry) {
        val index = notifications.indexOfFirst { it.id == entry.id }
        if (index >= 0) {
            notifications[index] = entry
        } else {
            notifications.add(entry)
        }
        // 展开起点在到达时登记：巡检有粒度，等下一轮会整体推迟收起
        NotificationCardsHolder.onArrived(entry.id)
    }

    /** 移除一条通知卡片。 */
    fun removeNotification(entry: NotificationEntry) {
        notifications.remove(entry)
    }

    /** 清空全部通知卡片。 */
    fun clearNotifications() {
        notifications.clear()
    }

    // ======== 扩展点数据（余额 / 设备电池 / 键盘 / 时间）========

    /** 当前余额快照；未启动或未配置时为 [BalanceSnapshot] 的默认值。 */
    val balance = mutableStateOf(BalanceSnapshot())

    /** 电池设备快照；空集合表示无设备。 */
    val batteryDevices = mutableStateOf<List<BatteryDevice>>(emptyList())

    /** 当前按键状态。 */
    val keyboardState = mutableStateOf(KeyboardStateSnapshot.EMPTY)

    /** 最近一次映射提示文案；为空时不显示。 */
    val keyboardHint = mutableStateOf("")

    /** 最近一次映射提示的入队时刻（毫秒），用于超时清理。 */
    val keyboardHintAt = mutableStateOf(0L)

    /** 当前时间浮窗文案；未启动时为空串。 */
    val clockText = mutableStateOf("")

    /** 写入余额快照。 */
    fun putBalance(snapshot: BalanceSnapshot) {
        balance.value = snapshot
    }

    /** 写入电池设备快照。 */
    fun putBatteryDevices(devices: List<BatteryDevice>) {
        batteryDevices.value = devices
    }

    /** 写入按键状态。 */
    fun putKeyboardState(snapshot: KeyboardStateSnapshot) {
        keyboardState.value = snapshot
    }

    /** 写入映射提示并记录时刻。 */
    fun putKeyboardHint(text: String) {
        keyboardHint.value = text
        keyboardHintAt.value = System.currentTimeMillis()
    }

    /** 清空映射提示。 */
    fun clearKeyboardHint() {
        keyboardHint.value = ""
    }

    /** 写入时间浮窗文案。 */
    fun putClockText(text: String) {
        clockText.value = text
    }

    /** 清空全部扩展点数据（停止时调用）。 */
    fun clearFeatures() {
        balance.value = BalanceSnapshot()
        batteryDevices.value = emptyList()
        keyboardState.value = KeyboardStateSnapshot.EMPTY
        keyboardHint.value = ""
        clockText.value = ""
    }
}

/** 一条超级岛显示数据。 */
internal data class SuperIslandEntry(
    val sourceKey: String,
    val deviceName: String,
    val title: String?,
    val text: String?,
    val paramV2Raw: String?,
    val pics: Map<String, String>?,
    /** 业务标识（如 media / miui_flashlight / battery）。 */
    val business: String? = null,
    /**
     * 最近一次内容变化时刻（毫秒）。
     *
     * 表达「内容何时变化」：决定是否重新展开，并作为远端计时器换算到本地时钟的基准。
     * 超时回收不看它，见 [receivedAt]。
     */
    val updatedAt: Long = System.currentTimeMillis(),
    /**
     * 最近一次收到该来源报文的时刻（毫秒）。
     *
     * 表达「来源仍然存在」：内容变化的重发与同内容的保活重发都会刷新它，是超时回收的唯一判据。
     */
    val receivedAt: Long = System.currentTimeMillis(),
) {
    /**
     * 判断两份条目是否为同一份内容。
     *
     * [updatedAt] 与 [receivedAt] 都不参与比较：前者表达内容何时变化，后者表达报文何时到达，
     * 两者都不是内容本身。
     */
    fun hasSameContent(other: SuperIslandEntry): Boolean =
        title == other.title &&
            text == other.text &&
            paramV2Raw == other.paramV2Raw &&
            business == other.business &&
            pics == other.pics
}

/** 一条通知卡片数据。 */
internal data class NotificationEntry(
    val id: Long,
    val appName: String,
    val title: String,
    val text: String,
    val deviceName: String,
    /** 来源应用图标（PNG/JPEG 原始字节）；缺失时为 null，占位不绘制。 */
    val iconPng: ByteArray? = null,
    /** 入队时刻（毫秒）。 */
    val receivedAt: Long = System.currentTimeMillis(),
) {
    /** 卡片首行的来源文案。 */
    val sourceLabel: String get() = appName + " · " + deviceName
}
