package com.xzyht.notifyrelay.desktop.overlay.feature

import com.xzyht.notifyrelay.overlay.api.OverlayFeature
import com.xzyht.notifyrelay.overlay.api.OverlayFeatureRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.Closeable
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration.Companion.milliseconds

/**
 * 可订阅数据源的叠加层扩展点骨架。
 *
 * [start] 与 [stop] 幂等；订阅在 [stop] 时释放。子类在自身 init 中调用 [register]，
 * 使注册发生在构造参数就绪之后。
 *
 * @param featureId 注册 id。
 */
abstract class DesktopOverlayFeature(
    private val featureId: String,
) : OverlayFeature,
    Closeable {
    override val id: String get() = featureId

    override val available: Boolean get() = true

    private var subscription: AutoCloseable? = null

    @Volatile
    private var started = false

    /** 订阅数据源，返回取消订阅句柄。 */
    protected abstract fun subscribe(): AutoCloseable

    /** 启动数据源。 */
    protected abstract fun startSource()

    /** 停止数据源。 */
    protected abstract fun stopSource()

    /** 清空该能力写入的叠加层状态。 */
    protected abstract fun clearSink()

    /** 订阅前的准备，例如推送最新配置。 */
    protected open fun beforeSubscribe() {}

    /** 注册到 [OverlayFeatureRegistry]。 */
    protected fun register() {
        OverlayFeatureRegistry.register(this)
    }

    override fun start() {
        if (started) return
        started = true
        beforeSubscribe()
        subscription = subscribe()
        startSource()
    }

    override fun stop() {
        if (!started) return
        started = false
        stopSource()
        runCatching { subscription?.close() }
        subscription = null
        clearSink()
    }

    override fun syncSwitch(enabled: Boolean) {
        if (enabled) startSource() else stopSource()
    }

    override fun close() {
        stop()
        OverlayFeatureRegistry.unregister(id)
    }
}

/**
 * 桌面叠加层后台轮询骨架。
 *
 * 持有作用域、运行标志与轮询任务：启动后立即执行一次 [tick]，随后每隔 [intervalMs] 毫秒重复；
 * 停止时取消轮询任务并清除引用。[start] 与 [stop] 幂等，[running] 反映服务是否处于运行态。
 *
 * @param tag 日志 tag。
 * @param intervalMs 两次轮询之间的间隔（毫秒）。
 * @param tick 单次轮询；在后台协程中执行，异常由调用方自行捕获。
 */
internal class DesktopPollingLoop(
    private val tag: String,
    private val intervalMs: Long,
    private val tick: suspend () -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val running = AtomicBoolean(false)

    private var pollJob: Job? = null

    /** 是否正在轮询。 */
    val isRunning: Boolean get() = running.get()

    /** 在后台作用域执行一次异步任务。 */
    fun launch(block: suspend CoroutineScope.() -> Unit): Job = scope.launch(block = block)

    /**
     * 启动轮询；已启动时返回 false。
     *
     * @param onStart 启动轮询前执行的同步准备；返回 false 表示放弃启动。
     * @return 本次是否真正启动。
     */
    fun start(onStart: () -> Boolean = { true }): Boolean {
        if (!onStart()) return false
        if (!running.compareAndSet(false, true)) return false
        pollJob =
            scope.launch {
                while (isActive) {
                    tick()
                    delay(intervalMs.milliseconds)
                }
            }
        return true
    }

    /**
     * 停止轮询；已停止时返回 false。
     *
     * @param onStopped 停止轮询后执行的同步收尾。
     * @return 本次是否真正停止。
     */
    fun stop(onStopped: () -> Unit = {}): Boolean {
        if (!running.compareAndSet(true, false)) return false
        pollJob?.cancel()
        pollJob = null
        onStopped()
        return true
    }
}
