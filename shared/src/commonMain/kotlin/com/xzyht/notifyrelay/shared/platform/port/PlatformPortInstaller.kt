package com.xzyht.notifyrelay.shared.platform.port

/**
 * 平台端口注册清单执行器。
 *
 * 两端组合根按同一顺序提交「注册项 → 平台实现」的注册动作；清单集中声明、统一执行，
 * 避免在各组合根散落逐条 install 调用。
 *
 * @param steps 注册动作，按声明顺序执行一次。
 */
class PlatformPortInstaller(
    private val steps: List<() -> Unit>,
) {
    /** 依次执行全部注册动作。 */
    fun install() {
        steps.forEach { it() }
    }
}
