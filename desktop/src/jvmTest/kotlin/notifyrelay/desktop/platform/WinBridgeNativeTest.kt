package notifyrelay.desktop.platform

import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * WinBridge 绑定可用性：
 *
 * 断言动态库能被 JNA 加载并通过 UniFFI 的契约版本与校验和检查——
 * 库名、导出面与生成物不同步时这里会直接抛 `UnsatisfiedLinkError` 或契约不匹配。
 * 运行平台无系统媒体会话与通知授权时为空的返回属正常结果。
 */
class WinBridgeNativeTest {
    @Test
    fun bindingLoadsAndAnswersCalls() {
        assertTrue(WinBridgeNative.available, "WinBridge 动态库应能加载")
        // 无会话时应为 null，不应抛异常
        WinBridgeNative.mediaSnapshot()
        WinBridgeNative.listNotifications()
        WinBridgeNative.isAudioCapturing()
        WinBridgeNative.audioCaptureFormat()
    }
}
