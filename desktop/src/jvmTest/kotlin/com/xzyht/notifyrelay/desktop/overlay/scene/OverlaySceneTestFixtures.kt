package com.xzyht.notifyrelay.desktop.overlay.scene

import androidx.compose.runtime.Composable
import com.xzyht.notifyrelay.desktop.overlay.DesktopOverlayStore
import com.xzyht.notifyrelay.desktop.overlay.NotificationEntry
import kotlinx.coroutines.Dispatchers

/** 桌面叠加层场景测试的公共夹具。 */
internal object OverlaySceneTestFixtures {
    /** 每个场景结束后清空通知。 */
    fun clearNotifications() {
        DesktopOverlayStore.clearNotifications()
    }

    /** 构造一条标准测试通知。 */
    fun notificationEntry(
        id: Long = 42L,
        title: String = "标题",
        text: String = "正文",
    ) = NotificationEntry(
        id = id,
        appName = "QQ",
        title = title,
        text = text,
        deviceName = "手机",
    )

    /** 写入一条标准测试通知并返回。 */
    fun addNotification(id: Long = 42L): NotificationEntry {
        val entry = notificationEntry(id)
        DesktopOverlayStore.addNotification(entry)
        return entry
    }

    /** 以固定尺寸与默认协程上下文构造录制器。 */
    fun recorder(content: @Composable () -> Unit): OverlaySceneRecorder =
        OverlaySceneRecorder(
            widthDp = 420,
            heightDp = 300,
            coroutineContext = Dispatchers.Default,
            content = content,
        )
}
