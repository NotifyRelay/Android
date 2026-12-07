package com.xzyht.notifyrelay.desktop.overlay.feature

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.desktop.platform.WinBridgeNative
import com.xzyht.notifyrelay.overlay.api.KeyMapping
import com.xzyht.notifyrelay.overlay.api.KeyboardSource
import com.xzyht.notifyrelay.overlay.api.KeyboardStateSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration.Companion.milliseconds

/**
 * 键盘监控数据源。
 *
 * 全局键盘监听由子模块 `desktop/winbridge` 安装：事件在原生侧的独立交付线程上
 * 送达本类，故系统输入路径不经过平台线程，应用卡顿不会拖慢系统键盘输入。
 *
 * 平台侧只持有状态与映射判定：按键状态、切换键锁定状态与映射命中提示。
 */
class DesktopKeyboardSource(
    private val mappingsProvider: () -> List<KeyMapping> = { emptyList() },
    private val enabledProvider: () -> Boolean = { true },
) : KeyboardSource {
    private companion object {
        const val TAG = "DesktopKeyboard"

        /** 修饰键自愈轮询间隔（毫秒）。 */
        const val MODIFIER_POLL_MS = 50L

        /** 切换键的键位标识：Caps Lock / Num Lock / Scroll Lock。 */
        val TOGGLE_KEYS = listOf("CapsLock", "NumLock", "ScrollLock")

        /** 修饰键的键位标识：Shift / Ctrl / Alt；事件漏掉边沿时按实时状态补偿。 */
        val MODIFIER_KEYS = listOf("ShiftLeft", "ShiftRight", "ControlLeft", "ControlRight", "AltLeft", "AltRight")
    }

    /** 按键状态：键位标识 → 是否按下。 */
    private val keyStates = ConcurrentHashMap<String, Boolean>()

    /** 切换键状态：键位标识 → 是否锁定。 */
    private val toggleStates = ConcurrentHashMap<String, Boolean>()

    /** 映射命中状态：映射 id → 已按下的源键集合。 */
    private val mappingStates = ConcurrentHashMap<String, MutableSet<String>>()

    /** 已触发的映射 id，避免长按期间重复提示。 */
    private val triggeredMappings = ConcurrentHashMap.newKeySet<String>()

    private val stateListeners = CopyOnWriteArrayList<(KeyboardStateSnapshot) -> Unit>()

    private val hintListeners = CopyOnWriteArrayList<(String) -> Unit>()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val running = AtomicBoolean(false)

    /** 按键推送是否已在途：合并高频按键，避免每次按下都触发界面重组。 */
    private val pushPending = AtomicBoolean(false)

    /** 上次推送的快照：等值跳过，避免轮询空转触发界面重组。 */
    @Volatile
    private var lastPushed: KeyboardStateSnapshot? = null

    override val available: Boolean
        get() = WinBridgeNative.available

    override fun state(): KeyboardStateSnapshot {
        val pressed =
            buildList {
                // 修饰键以全局异步真值为准：事件漏掉按下/抬起边沿时也能在下次快照自愈
                MODIFIER_KEYS.forEach { key ->
                    val down = WinBridgeNative.isKeyAsyncDown(key) || (keyStates[key] == true)
                    if (down) add(key)
                }
                keyStates.forEach { (key, down) ->
                    if (down && key !in MODIFIER_KEYS) add(key)
                }
            }.distinct()
        return KeyboardStateSnapshot(
            pressedKeys = pressed,
            capsLockToggled = toggleStates["CapsLock"] ?: false,
            numLockToggled = toggleStates["NumLock"] ?: false,
            scrollLockToggled = toggleStates["ScrollLock"] ?: false,
        )
    }

    override fun mappings(): List<KeyMapping> = mappingsProvider()

    override fun setMappings(mappings: List<KeyMapping>) {
        mappingStates.clear()
        triggeredMappings.clear()
        Logger.d(TAG, "映射规则已更新，共 " + mappings.count { it.enabled } + " 条启用")
    }

    /** 安装监听；已安装时幂等。 */
    override fun install() {
        if (!available) {
            Logger.w(TAG, "原生库不可用，跳过键盘监听安装")
            return
        }
        if (!running.compareAndSet(false, true)) return

        // 安装前先读取切换键初始锁定状态，避免首次提示前状态为空
        TOGGLE_KEYS.forEach { key ->
            toggleStates[key] = WinBridgeNative.isKeyToggled(key)
        }

        val started =
            WinBridgeNative.startKeyboardHook { key, isDown ->
                onKeyEvent(key, isDown)
            }
        if (!started) {
            Logger.w(TAG, "键盘监听启动失败")
            running.set(false)
            return
        }
        Logger.i(TAG, "键盘监听已启动")

        // 修饰键自愈轮询：事件漏掉抬起边沿时，靠全局异步真值在下次轮询清除
        scope.launch {
            while (running.get()) {
                delay(MODIFIER_POLL_MS.milliseconds)
                notifyState()
            }
        }
    }

    /** 卸载监听；未安装时幂等。 */
    override fun uninstall() {
        if (!running.compareAndSet(true, false)) return
        WinBridgeNative.stopKeyboardHook()
        keyStates.clear()
        mappingStates.clear()
        triggeredMappings.clear()
        Logger.i(TAG, "键盘监听已停止")
    }

    /** 按当前开关安装或卸载；由调用方在开关或叠加层总开关变化时触发。 */
    override fun syncState() {
        if (enabledProvider()) install() else uninstall()
    }

    override fun observeState(listener: (KeyboardStateSnapshot) -> Unit): AutoCloseable {
        stateListeners.add(listener)
        listener(state())
        return AutoCloseable { stateListeners.remove(listener) }
    }

    override fun observeMappingHint(listener: (String) -> Unit): AutoCloseable {
        hintListeners.add(listener)
        return AutoCloseable { hintListeners.remove(listener) }
    }

    /**
     * 按键事件入口：只更新状态并合并推送。
     *
     * 运行在原生侧的交付线程上，不在系统输入路径上。
     */
    private fun onKeyEvent(
        key: String,
        isDown: Boolean,
    ) {
        keyStates[key] = isDown

        // 切换键（Caps/Num/Scroll Lock）在按下时翻转锁定状态；初值仅在安装时读取，
        // 不翻转则状态永远停留在安装时刻
        if (isDown && key in TOGGLE_KEYS) {
            toggleStates[key] = !(toggleStates[key] ?: false)
        }

        // 映射判定：源键全部按下时提示一次，任一起抬起后复位
        val mappings = mappingsProvider()
        mappings.forEach { mapping ->
            if (!mapping.enabled || mapping.sourceKeys.isEmpty()) return@forEach
            val pressed = mappingStates.getOrPut(mapping.id) { ConcurrentHashMap.newKeySet<String>() }
            if (isDown) pressed.add(key) else pressed.remove(key)

            val hit = pressed.containsAll(mapping.sourceKeys)
            if (hit && triggeredMappings.add(mapping.id)) {
                val text = mapping.displayText.ifBlank { KeyboardSource.keyName(mapping.targetKey) }
                notifyHint(text)
            } else if (!hit) {
                triggeredMappings.remove(mapping.id)
            }
        }

        if (pushPending.compareAndSet(false, true)) {
            scope.launch {
                pushPending.set(false)
                notifyState()
            }
        }
    }

    private fun notifyState() {
        val snapshot = state()
        if (snapshot == lastPushed) return
        lastPushed = snapshot
        stateListeners.forEach { listener ->
            runCatching { listener(snapshot) }
                .onFailure { Logger.w(TAG, "键盘状态回调失败", it) }
        }
    }

    private fun notifyHint(text: String) {
        scope.launch {
            hintListeners.forEach { listener ->
                runCatching { listener(text) }
                    .onFailure { Logger.w(TAG, "映射提示回调失败", it) }
            }
        }
    }
}
