package com.xzyht.notifyrelay.desktop.overlay.scene

import com.sun.jna.Pointer
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.WinNT
import com.xzyht.notifyrelay.base.log.Logger
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * 矢量场景的命名管道服务端。
 *
 * 单实例管道：Gamebar 小组件同一时刻只有一个。连接、握手、订阅、推场景与心跳
 * 全部在一条守护线程里推进，外部只通过 `publish` 提交「有新场景可推」这一事实，
 * 渲染与录制留在调用线程之外执行，避免与 Compose 的界面线程争用。
 *
 * 存活判定用显式心跳：管道可读只说明「暂时没有报文」，无法区分对端卡死与空闲。
 */
internal class NamedPipeSceneServer(
    private val pipeName: String = SCENE_PIPE_NAME,
    private val onClientGone: () -> Unit = {},
) : AutoCloseable {
    /** 会话共享状态：运行标志、订阅视口与待发控制报文。 */
    private val state = ScenePipeState()

    /** 报文与帧写出；与心跳回应共用同一写锁。 */
    private val writer = ScenePipeWriter()

    private var worker: Thread? = null
    private var pipe: WinNT.HANDLE? = null

    /**
     * 监听线程当前持有的实例句柄。
     *
     * 与 [pipe] 的区别：构造阶段 [pipe] 尚未发布，
     * 而关闭要在任意时刻都能打断阻塞中的 CreateNamedPipe/ConnectNamedPipe。
     */
    @Volatile
    private var workerHandle: WinNT.HANDLE? = null

    /** 安全描述符与属主结构的持有者；必须与管道同生命周期。 */
    private val pipeSecurity = ScenePipeSecurity()

    /** 最近一次建管道的 Win32 错误码；0 表示成功。供诊断读取。 */
    var lastCreateError: Int = 0
        private set

    /** 最近一次成功创建的完整管道名；供诊断读取。 */
    var lastCreatedName: String = ""
        private set

    /** 是否需要录制场景；为 true 表示已有客户端订阅且尺寸已知。 */
    fun isSubscribed(): Boolean = state.isSubscribed()

    /** 当前客户端声明的画布尺寸；未订阅时为 null。 */
    fun viewport(): ClientViewport? = state.viewport()

    /**
     * 推送一帧位图：先写一行报文头，再原样写出像素。
     *
     * 像素从 [RasterFrame.address] 直接写出，不经 Java 堆中转。
     * 必须在渲染回调内调用：该地址在那之后即失效。
     */
    fun sendFrame(
        revision: Long,
        width: Int,
        height: Int,
        contentHeight: Int,
        regions: List<SceneRegion>,
        frame: RasterFrame,
    ): Boolean {
        val handle = state.activePipe
        if (handle == null || !state.subscribed.get()) {
            return false
        }
        return writer.sendFrame(handle, revision, width, height, contentHeight, regions, frame)
    }

    /** 启动监听线程。 */
    fun start() {
        if (!state.running.compareAndSet(false, true)) return
        worker =
            thread(isDaemon = true, name = "overlay-scene-pipe") {
                serveLoop()
            }
    }

    /**
     * 停止服务端。
     *
     * 不阻塞调用线程：关闭会打断在途 I/O，而被打断的 I/O 未必能立刻从内核返回，
     * 若在界面线程上等待就会拖住整帧的重组。等待监听线程退出转由独立线程承担。
     */
    override fun close() {
        state.running.set(false)

        // 唤醒可能空闲中的发送线程，并让会话循环尽快看到停止标志
        state.pendingControl.set(null)
        state.activePipe = null

        // 先取消在途 I/O：未完成的写会让随后的 CloseHandle 停在内核里等它结束
        cancelInflight()

        // 再关句柄：无客户端时线程阻塞在 ConnectNamedPipe 上，
        // 仅置标志位无法让它返回，必须由关闭句柄打断。
        val current = pipe ?: workerHandle
        closePipe(current)

        // 只发出等待请求，不在此处 join
        Thread(
            {
                worker?.join(CLOSE_JOIN_TIMEOUT_MS)
                if (worker?.isAlive == true) {
                    Logger.w(TAG, "监听线程未在 " + CLOSE_JOIN_TIMEOUT_MS + "ms 内退出")
                }
            },
            "overlay-scene-close",
        ).apply {
            isDaemon = true
            start()
        }
    }

    /**
     * 取消会话中未完成的管道 I/O。
     *
     * 只对当前活动句柄生效；无会话时无操作。
     */
    private fun cancelInflight() {
        val handle = state.activePipe ?: workerHandle
        if (handle == null) return
        runCatching { overlappedApi.CancelIoEx(handle, null) }
            .onFailure { Logger.w(TAG, "取消管道 I/O 失败", it) }
    }

    // ======== 会话主循环 ========

    private fun serveLoop() {
        while (state.running.get()) {
            val handle = createPipe()
            if (handle == null) {
                Thread.sleep(RETRY_INTERVAL_MS)
                continue
            }
            pipe = handle
            workerHandle = handle
            try {
                serveSession(handle)
            } catch (t: Throwable) {
                Logger.w(TAG, "场景会话异常结束", t)
            } finally {
                teardown(handle)
            }
        }
    }

    /**
     * 一次完整会话：握手 → 订阅 → 循环收发。
     *
     * 握手与订阅都设超时，避免连上却不说话的客户端长期占住唯一实例。
     */
    private fun serveSession(handle: WinNT.HANDLE) {
        // 重叠句柄上 ConnectNamedPipe 必须带 OVERLAPPED：
        // 传 null 会让内核按同步语义处理，句柄被关闭时该调用无法返回。
        val connectIo = OverlappedIo()
        try {
            if (!kernel32.ConnectNamedPipe(handle, connectIo.overlapped)) {
                when (val error = kernel32.GetLastError()) {
                    // 客户端在 ConnectNamedPipe 之前就已连上，属正常
                    ERROR_PIPE_CONNECTED -> Unit
                    ERROR_IO_PENDING -> {
                        // 等待连接；关闭句柄会让等待立刻返回
                        val wait = kernel32.WaitForSingleObject(connectIo.overlapped.hEvent, CONNECT_WAIT_MS.toInt())
                        if (wait != WAIT_OBJECT_0) {
                            // WAIT_TIMEOUT(258) 是空闲超时正常路径，仅非预期结果记录
                            if (wait != WAIT_TIMEOUT) {
                                Logger.w(TAG, "等待客户端连接失败 结果=" + wait)
                            }
                            return
                        }
                    }
                    else -> {
                        Logger.w(TAG, "等待客户端连接失败 错误码=" + error)
                        return
                    }
                }
            }
        } finally {
            connectIo.close()
        }

        val reader = LineReader(handle)

        // ---- 握手 ----
        val hello = reader.readMessage(HANDSHAKE_TIMEOUT_MS) ?: return
        if (hello.type != SceneMessage.TYPE_HELLO) {
            writer.sendError(handle, "expected_hello", "首条报文必须是 " + SceneMessage.TYPE_HELLO)
            return
        }
        val version = hello.protocolVersion ?: -1
        if (version != SCENE_PROTOCOL_VERSION) {
            writer.sendLine(
                handle,
                SceneMessage(
                    type = SceneMessage.TYPE_REJECT,
                    reason = "protocol_version_mismatch",
                    protocolVersion = SCENE_PROTOCOL_VERSION,
                ).encodeLine(),
            )
            Logger.w(TAG, "协议版本不匹配 客户端=" + version + " 服务端=" + SCENE_PROTOCOL_VERSION)
            return
        }
        if (!writer.sendLine(
                handle,
                SceneMessage(
                    type = SceneMessage.TYPE_WELCOME,
                    protocolVersion = SCENE_PROTOCOL_VERSION,
                ).encodeLine(),
            )
        ) {
            return
        }

        // ---- 订阅 ----
        val subscribe = reader.readMessage(HANDSHAKE_TIMEOUT_MS) ?: return
        if (subscribe.type != SceneMessage.TYPE_SUBSCRIBE) {
            writer.sendError(handle, "expected_subscribe", "握手后必须订阅画布尺寸")
            return
        }
        val width = subscribe.width ?: 0f
        val height = subscribe.height ?: 0f
        if (width <= 0f || height <= 0f) {
            writer.sendError(handle, "invalid_viewport", "画布尺寸必须为正")
            return
        }
        state.clientSize.set(ClientViewport(width, height, subscribe.dpi ?: 1f, subscribe.theme))
        state.subscribed.set(true)
        Logger.i(TAG, "客户端已订阅 尺寸=" + width + "x" + height + " dpi=" + subscribe.dpi)

        // ---- 收发循环 ----
        // 心跳回应独立成线程：管道写满时 WriteFile 会阻塞到对端读取为止，
        // 若与读取、心跳判定同线程，写阻塞会让心跳停摆，双方互相判定失效。
        // 帧不走这条线程：像素缓冲复用且只在渲染回调内有效，排队会被下一帧覆盖。
        val sendRunning =
            AtomicBoolean(true)
        val sender =
            thread(isDaemon = true, name = "overlay-scene-sender") {
                while (sendRunning.get() && state.running.get()) {
                    val control =
                        state.pendingControl.getAndSet(null) ?: run {
                            Thread.sleep(SEND_POLL_MS)
                            continue
                        }
                    if (!writer.sendControl(handle, control)) {
                        sendRunning.set(false)
                        return@thread
                    }
                }
            }

        state.activePipe = handle
        var lastInboundAt = System.currentTimeMillis()
        try {
            while (state.running.get()) {
                val message = reader.readMessage(POLL_INTERVAL_MS)
                if (message != null) {
                    lastInboundAt = System.currentTimeMillis()
                    when (message.type) {
                        SceneMessage.TYPE_PING ->
                            // 回包同样交给发送线程，读线程不直接写管道
                            state.pendingControl.set(
                                SceneMessage(
                                    type = SceneMessage.TYPE_PONG,
                                    revision = state.lastRevision,
                                ),
                            )

                        SceneMessage.TYPE_CLICK -> {
                            val key = message.key ?: continue
                            val phase = message.phase ?: PHASE_UP
                            clickListener?.invoke(key, phase, message.x, message.y)
                        }

                        SceneMessage.TYPE_SUBSCRIBE -> {
                            // 尺寸变化不重建会话：按新约束重新录制即可
                            val newWidth = message.width ?: continue
                            val newHeight = message.height ?: continue
                            if (newWidth > 0f && newHeight > 0f) {
                                state.clientSize.set(
                                    ClientViewport(newWidth, newHeight, message.dpi ?: 1f, message.theme),
                                )
                            }
                        }

                        else -> Unit
                    }
                } else if (reader.closed) {
                    break
                }

                // 心跳：超过判定阈值未收到任何对端报文即视为僵尸会话
                val silentMs = System.currentTimeMillis() - lastInboundAt
                if (silentMs > SCENE_HEARTBEAT_TIMEOUT_MS) {
                    Logger.w(TAG, "心跳超时 " + silentMs + "ms，结束会话")
                    break
                }

                // 空闲会话与「对端已退出」在管道上表现相同，故在空闲时主动探查。
                // 只在无报文的分支执行：有报文说明对端仍在。
                if (message == null && reader.closed) {
                    break
                }
                if (message == null && silentMs > PROBE_IDLE_MS && reader.probeDisconnected()) {
                    Logger.i(TAG, "对端已断开，结束会话")
                    break
                }
            }
        } finally {
            sendRunning.set(false)
            sender.join(1_000)
        }
    }

    /** 点击回调：由渲染侧注入；参数为区域 key、阶段与场景坐标（dp）。 */
    var clickListener: ((String, String, Float?, Float?) -> Unit)? = null

    private fun teardown(handle: WinNT.HANDLE) {
        state.subscribed.set(false)
        state.clientSize.set(null)
        if (workerHandle === handle) workerHandle = null

        // 会话结束即清掉待发内容，避免旧报文串入新会话
        state.pendingControl.set(null)
        state.activePipe = null

        closePipe(handle)
        onClientGone()
    }

    // ======== 管道与发送 ========

    private fun createPipe(): WinNT.HANDLE? {
        // SECURITY_ATTRIBUTES 必须连同 nLength 一起传，故取结构体自身指针
        val security = pipeSecurity.build()
        val fullName = PIPE_PREFIX + pipeName
        val handle =
            kernel32.CreateNamedPipe(
                fullName,
                PIPE_ACCESS_DUPLEX or FILE_FLAG_OVERLAPPED,
                PIPE_TYPE_BYTE or PIPE_READMODE_BYTE or PIPE_WAIT,
                MAX_INSTANCES,
                BUFFER_SIZE,
                BUFFER_SIZE,
                0,
                security,
            )
        val raw = if (handle?.pointer == null) -1L else Pointer.nativeValue(handle.pointer)
        if (raw == -1L) {
            lastCreateError = kernel32.GetLastError()
            Logger.w(TAG, "创建命名管道失败 错误码=" + lastCreateError + " name=" + fullName)
            return null
        }
        lastCreateError = 0
        lastCreatedName = fullName
        return handle
    }

    /**
     * 关闭管道实例。
     *
     * 只调 CloseHandle：它本身就会终止连接并唤醒阻塞中的读写。
     * 不先调 DisconnectNamedPipe——该调用在对端尚未确认断开时会阻塞，
     * 而本方法常从会话收尾与关闭路径调用，阻塞会让调用方（含 UI 线程与测试线程）卡死。
     * 每次会话都重建实例，不需要复用同一个实例。
     */
    private fun closePipe(handle: WinNT.HANDLE? = pipe) {
        if (handle == null) return
        runCatching { kernel32.CloseHandle(handle) }
        if (handle === pipe) pipe = null
    }

    private companion object {
        private const val TAG = "OverlayScenePipe"

        private const val PIPE_ACCESS_DUPLEX = 0x00000003
        private const val PIPE_TYPE_BYTE = 0x00000000
        private const val PIPE_READMODE_BYTE = 0x00000000
        private const val PIPE_WAIT = 0x00000000

        /**
         * 管道实例上限。
         *
         * 取 2 而非 1：旧会话的句柄释放与内核回收之间有一段重叠，
         * 单实例会让新客户端在这段窗口内只能拿到 ERROR_PIPE_BUSY。
         */
        private const val MAX_INSTANCES = 2

        /** 管道缓冲：按典型一帧场景的大小留出数帧余量，吸收突发推送。 */
        private const val BUFFER_SIZE = 4 * 1024 * 1024

        /** 以重叠方式打开读写端，使读写互不阻塞。 */
        private const val FILE_FLAG_OVERLAPPED = 0x40000000

        private const val ERROR_PIPE_CONNECTED = 535

        /** 重叠操作已排入队列，需等待完成事件。 */
        private const val ERROR_IO_PENDING = 997

        /** WaitForSingleObject 的返回结果。 */
        private const val WAIT_OBJECT_0 = 0

        /** WaitForSingleObject 等待超时。 */
        private const val WAIT_TIMEOUT = 258

        /** 点击报文的默认阶段：缺省按抬起处理。 */
        private const val PHASE_UP = "up"

        private const val HANDSHAKE_TIMEOUT_MS = 10_000L
        private const val POLL_INTERVAL_MS = 250L

        /** 等待客户端连接的上限；超时即重建实例，避免空实例长期占用。 */
        private const val CONNECT_WAIT_MS = 60_000L

        /** 空闲超过该时长才探查对端连接，避免每个轮询都查询句柄状态。 */
        private const val PROBE_IDLE_MS = 1_500L
        private const val RETRY_INTERVAL_MS = 500L

        /** 发送线程空闲时的轮询间隔。 */
        private const val SEND_POLL_MS = 2L

        /** 关闭时等待监听线程退出的上限。 */
        private const val CLOSE_JOIN_TIMEOUT_MS = 5_000L

        /** 命名管道完整路径前缀。 */
        private val PIPE_PREFIX = "\\\\.\\pipe\\"

        /** 命名管道与文件调用；JNA 自带实现的创建与连接均已验证可用。 */
        private val kernel32: Kernel32 = Kernel32.INSTANCE
    }
}

internal data class ClientViewport(
    val widthDp: Float,
    val heightDp: Float,
    val dpi: Float,
    val theme: String?,
)
