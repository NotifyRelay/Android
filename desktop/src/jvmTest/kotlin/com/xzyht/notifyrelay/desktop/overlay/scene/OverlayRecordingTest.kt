package com.xzyht.notifyrelay.desktop.overlay.scene

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sun.jna.Pointer
import com.xzyht.notifyrelay.desktop.overlay.DesktopOverlayStore
import com.xzyht.notifyrelay.desktop.overlay.NotificationEntry
import kotlinx.coroutines.Dispatchers
import top.yukonga.miuix.kmp.basic.Text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 验证叠加层实际使用的绘制原语能录成位图。
 *
 * 覆盖卡片底色、圆角裁切与文本：这些是接收端必须能消费的内容。
 */
class OverlayRecordingTest {
    @Test
    fun recordsOverlayPrimitives() {
        val width = 420
        val height = 160
        val recorder =
            OverlaySceneRecorder(
                widthDp = width,
                heightDp = height,
                coroutineContext = Dispatchers.Unconfined,
            ) {
                Box(
                    Modifier
                        .width(420.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xE6000000))
                        .padding(12.dp),
                ) {
                    Column {
                        Text(text = "微信 · 手机", color = Color(0xB3FFFFFF), fontSize = 11.sp)
                        Text(text = "新消息", color = Color.White, fontSize = 14.sp)
                        Text(text = "这是一条测试通知", color = Color(0xE6FFFFFF), fontSize = 12.sp)
                    }
                }
            }

        var frameWidth = 0
        var frameHeight = 0
        var stride = 0
        var nonZero = 0
        recorder.render(System.nanoTime()) { frame ->
            frameWidth = frame.width
            frameHeight = frame.height
            stride = frame.stride
            val sample = ByteArray(frame.byteCount)
            Pointer(frame.address).read(0, sample, 0, frame.byteCount)
            nonZero = sample.count { it.toInt() != 0 }
        }
        recorder.close()

        println("FRAME=" + frameWidth + "x" + frameHeight + " stride=" + stride + " nonZero=" + nonZero)

        assertEquals(width, frameWidth, "帧宽应与录制尺寸一致")
        assertEquals(height, frameHeight, "帧高应与录制尺寸一致")
        // BGRA 每像素四字节，行距不得小于像素宽度
        assertTrue(stride >= width * 4, "行距应至少容纳一行像素")
        assertTrue(nonZero > 0, "画面应有内容，不能是空白帧")
    }
}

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
