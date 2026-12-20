package com.xzyht.notifyrelay.domain.feature.scrcpy.model

/**
 * 投屏虚拟按钮。
 *
 * 只含标识、文案与 Android keycode；图标映射由界面层按 [id] 提供。
 * [keycode] 为 null 表示该按钮由界面层自行处理（不发送按键）。
 */
enum class VirtualButtonAction(
    val id: String,
    val title: String,
    val keycode: Int?,
) {
    MORE("more", "更多", null),
    HOME("home", "主页", 3),
    BACK("back", "返回", 4),
    APP_SWITCH("app_switch", "多任务", 187),
    MENU("menu", "菜单", 82),
    NOTIFICATION("notification", "通知栏", 83),
    VOLUME_UP("volume_up", "音量+", 24),
    VOLUME_DOWN("volume_down", "音量-", 25),
    VOLUME_MUTE("volume_mute", "静音", 164),
    POWER("power", "锁屏", 26),
    SCREENSHOT("screenshot", "截图", 120),
    IME("ime", "输入法", null),
    PIP("pip", "画中画", null),
}

/** 虚拟按钮布局条目：按钮与是否直接展示在外。 */
data class VirtualButtonItem(
    val action: VirtualButtonAction,
    val showOutside: Boolean,
)

/**
 * 虚拟按钮布局的编解码。
 *
 * 存储格式为逗号分隔的 `id:0|1`；解析时忽略未知 id，缺失的按钮按「收进更多菜单」补到末尾，
 * 因此新增按钮不需要迁移已保存的布局。
 */
object VirtualButtonLayout {
    /** 全部按钮，顺序即新增时的补齐顺序。 */
    val all: List<VirtualButtonAction> = VirtualButtonAction.entries

    private val byId = all.associateBy { it.id }

    /** 解析存储文本；空白文本回落到默认布局。 */
    fun parse(raw: String): List<VirtualButtonItem> {
        if (raw.isBlank()) return parse(ScrcpyDefaults.VIRTUAL_BUTTONS_LAYOUT)
        val items =
            raw.split(',').mapNotNull { entry ->
                val parts = entry.trim().split(':')
                if (parts.size != 2) return@mapNotNull null
                val action = byId[parts[0]] ?: return@mapNotNull null
                VirtualButtonItem(action, parts[1] == "1")
            }
        val existing = items.map { it.action }.toSet()
        val missing = all.filter { it !in existing }
        return if (missing.isEmpty()) items else items + missing.map { VirtualButtonItem(it, showOutside = false) }
    }

    /** 编码为存储文本。 */
    fun encode(items: List<VirtualButtonItem>): String = items.joinToString(",") { item -> item.action.id + ":" + if (item.showOutside) "1" else "0" }

    /** 拆成「直接展示」与「收进更多菜单」两组，顺序沿用输入顺序。 */
    fun split(items: List<VirtualButtonItem>): Pair<List<VirtualButtonAction>, List<VirtualButtonAction>> = items.filter { it.showOutside }.map { it.action } to items.filter { !it.showOutside }.map { it.action }
}
