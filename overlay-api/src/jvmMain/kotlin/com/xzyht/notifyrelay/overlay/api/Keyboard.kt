package com.xzyht.notifyrelay.overlay.api

/**
 * 键盘状态快照：按下的物理键位集合 + 三个切换键的锁定状态。
 *
 * 键位标识为物理键位名（如 `A`、`Digit1`、`ShiftLeft`），与键盘布局无关；
 * 未识别的键以 `unknown:<码>` 形式给出。
 */
data class KeyboardStateSnapshot(
    /** 当前按下的键位标识。 */
    val pressedKeys: List<String> = emptyList(),
    /** Caps Lock 是否锁定。 */
    val capsLockToggled: Boolean = false,
    /** Num Lock 是否锁定。 */
    val numLockToggled: Boolean = false,
    /** Scroll Lock 是否锁定。 */
    val scrollLockToggled: Boolean = false,
) {
    companion object {
        /** 空快照（无按键、切换键均未锁定）。 */
        val EMPTY = KeyboardStateSnapshot()
    }
}

/**
 * 快捷键映射规则。
 *
 * 与 Windows `KeyboardMappingConfig` 同语义：命中 [sourceKeys] 时显示
 * [displayText]（缺省时用 [targetKey] 的键名）。
 */
data class KeyMapping(
    /** 规则标识，用于日志与去重。 */
    val id: String,
    /** 规则名，设置页展示。 */
    val name: String,
    /** 触发的源键集合（全部按下即命中）。 */
    val sourceKeys: List<String>,
    /** 映射到的目标键。 */
    val targetKey: String,
    /** 自定义显示文案；为空时用目标键名。 */
    val displayText: String = "",
    /** 是否启用。 */
    val enabled: Boolean = true,
)

/**
 * 键盘监控数据源。
 *
 * 实现侧经全局低级键盘钩子（`SetWindowsHookEx(WH_KEYBOARD_LL)`）采集按键；
 * 钩子回调运行在安装钩子的线程，实现须避免在回调内做重活。
 */
interface KeyboardSource {
    /** 是否可安装钩子。 */
    val available: Boolean

    /** 当前按键状态快照。 */
    fun state(): KeyboardStateSnapshot

    /** 当前映射规则。 */
    fun mappings(): List<KeyMapping>

    /** 覆写映射规则；`reload` 由实现决定是否即时生效。 */
    fun setMappings(mappings: List<KeyMapping>)

    /** 安装钩子；已安装时幂等。 */
    fun install()

    /** 卸载钩子；未安装时幂等。 */
    fun uninstall()

    /** 按当前开关状态安装或卸载。 */
    fun syncState()

    /** 按键状态变化订阅；返回取消订阅函数。 */
    fun observeState(listener: (KeyboardStateSnapshot) -> Unit): AutoCloseable

    /** 映射提示订阅（命中映射时的展示文案）；返回取消订阅函数。 */
    fun observeMappingHint(listener: (String) -> Unit): AutoCloseable

    companion object {
        /** 物理键位标识到展示名的映射；未知键返回其标识本身。 */
        fun keyName(key: String): String =
            when (key) {
                "Enter" -> "Enter"
                "Space" -> "Space"
                "Backspace" -> "Backspace"
                "Tab" -> "Tab"
                "Escape" -> "Esc"
                "CapsLock" -> "Caps"
                "ShiftLeft", "ShiftRight" -> "Shift"
                "ControlLeft", "ControlRight" -> "Ctrl"
                "AltLeft", "AltRight" -> "Alt"
                "MetaLeft", "MetaRight" -> "Win"
                "Menu" -> "Menu"
                "PrintScreen" -> "PrtSc"
                "Insert" -> "Insert"
                "Delete" -> "Delete"
                "NumLock" -> "NumLk"
                "ScrollLock" -> "ScrLk"
                "PageUp" -> "PgUp"
                "PageDown" -> "PgDn"
                "Home" -> "Home"
                "End" -> "End"
                "ArrowUp" -> "↑"
                "ArrowDown" -> "↓"
                "ArrowLeft" -> "←"
                "ArrowRight" -> "→"
                "Backtick" -> "`"
                "Semicolon" -> ";"
                "Equal" -> "="
                "Comma" -> ","
                "Minus" -> "-"
                "Period" -> "."
                "Slash" -> "/"
                "BracketLeft" -> "["
                "Backslash" -> "\\"
                "BracketRight" -> "]"
                "Quote" -> "'"
                else ->
                    when {
                        key.length == 1 && key[0].isLetter() -> key
                        key.startsWith("Digit") && key.length == 6 -> key.substring(5)
                        key.startsWith("F") &&
                            key.length in 2..3 &&
                            key.substring(1).all { it.isDigit() } -> key
                        key.startsWith("Numpad") -> "Num" + key.substring(6)
                        else -> key
                    }
            }
    }
}
