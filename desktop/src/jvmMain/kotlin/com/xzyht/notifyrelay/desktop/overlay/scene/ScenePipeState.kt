package com.xzyht.notifyrelay.desktop.overlay.scene

import com.sun.jna.platform.win32.WinNT
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * 单个场景管道服务端的会话共享状态。
 *
 * 监听线程、渲染线程与发送线程通过这些字段交换订阅、视口与待发控制报文。
 */
internal class ScenePipeState {
    /** 服务端是否在运行；置为 false 后会话循环与发送线程退出。 */
    val running = AtomicBoolean(false)

    /** 待发的控制报文（如心跳回应）。 */
    val pendingControl = AtomicReference<SceneMessage?>(null)

    /**
     * 当前会话的管道句柄；无会话时为 null。
     *
     * 帧由渲染线程直接写出，不经队列：像素缓冲复用且只在渲染回调内有效，
     * 排队会让缓冲在写出前被下一帧覆盖。
     */
    @Volatile
    var activePipe: WinNT.HANDLE? = null

    /** 当前会话是否已有客户端订阅；无客户端时不录制场景。 */
    val subscribed = AtomicBoolean(false)

    /** 最近一次被接受的订阅尺寸，供渲染侧按需录制。 */
    val clientSize = AtomicReference<ClientViewport?>(null)

    /** 最近一次已推送的场景版本。 */
    var lastRevision: Long = 0L

    /** 是否需要录制场景；为 true 表示已有客户端订阅且尺寸已知。 */
    fun isSubscribed(): Boolean = subscribed.get()

    /** 当前客户端声明的画布尺寸；未订阅时为 null。 */
    fun viewport(): ClientViewport? = clientSize.get()
}
