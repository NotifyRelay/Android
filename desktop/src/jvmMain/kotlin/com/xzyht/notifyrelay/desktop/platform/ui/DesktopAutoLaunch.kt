package com.xzyht.notifyrelay.desktop.platform.ui

import com.xzyht.notifyrelay.base.log.Logger
import dev.nucleusframework.autolaunch.AutoLaunch
import dev.nucleusframework.autolaunch.AutoLaunchConfig
import dev.nucleusframework.autolaunch.AutoLaunchResult

/**
 * 开机自启。
 *
 * 由 autolaunch 模块按实际打包格式解析后端（MSIX 启动任务 / Win32 注册表 / systemd 用户服务等）；
 * MSIX 下启用的是清单里声明的 [STARTUP_TASK_ID]，必须在首次读取状态前显式注入，
 * 否则库回退到应用 id，与清单的任务标识不一致，请求会作用在错误的任务上，开关勾不上。
 */
internal object DesktopAutoLaunch {
    private const val TAG = "DesktopAutoLaunch"

    /**
     * MSIX 清单 `uap5:StartupTask` 的 TaskId。
     *
     * 与 `desktop/msix/AppxManifest.template.xml` 的值一致；项目未接入 Nucleus Gradle 插件，
     * 库无法从注入元数据取得该值，故在此显式设定。
     */
    internal const val STARTUP_TASK_ID = "NotifyRelayStartup"

    /** 设置结果，供界面区分用户锁定与一般失败。 */
    enum class Outcome {
        /** 已按请求改变状态。 */
        CHANGED,

        /** 原本就处于请求的状态。 */
        UNCHANGED,

        /** 用户在系统设置里显式关闭，程序无法再开启。 */
        BLOCKED_BY_USER,

        /** 组策略阻止或强制了改动。 */
        BLOCKED_BY_POLICY,

        /** 平台不支持、调用异常或未生效。 */
        FAILED,
    }

    // 任务标识必须在任何状态读取前注入：后台预加载只负责原生库，元数据赋值是纯内存操作。
    init {
        runCatching { AutoLaunchConfig.taskId = STARTUP_TASK_ID }
            .onFailure { Logger.w(TAG, "设置开机自启任务标识失败", it) }
    }

    /**
     * 预加载原生后端。
     *
     * 后台线程调用，避免首次加载原生库阻塞界面。任务标识已由 `init` 同步注入。
     */
    fun preload() {
        runCatching { AutoLaunch.preload() }
            .onFailure { Logger.w(TAG, "预加载开机自启后端失败", it) }
    }

    /** 当前是否已启用开机自启。 */
    fun isEnabled(): Boolean = runCatching { AutoLaunch.isEnabled() }.getOrDefault(false)

    /** 打开系统「启动应用」设置页。 */
    fun openSystemSettings(): Boolean = runCatching { AutoLaunch.openSystemSettings() }.getOrDefault(false)

    /** 设置开机自启；返回设置后的实际结果。 */
    fun setEnabled(enabled: Boolean): Outcome {
        val result =
            runCatching {
                if (enabled) AutoLaunch.enable() else AutoLaunch.disable()
            }.getOrElse { AutoLaunchResult.ERROR }
        val outcome = outcomeOf(result)
        if (outcome == Outcome.FAILED) {
            Logger.w(TAG, "设置开机自启未生效: " + result)
        }
        return outcome
    }

    /** 把库的结果映射为界面可区分的结果。 */
    internal fun outcomeOf(result: AutoLaunchResult): Outcome =
        when (result) {
            AutoLaunchResult.OK -> Outcome.CHANGED
            AutoLaunchResult.UNCHANGED -> Outcome.UNCHANGED
            AutoLaunchResult.BLOCKED_BY_USER -> Outcome.BLOCKED_BY_USER
            AutoLaunchResult.BLOCKED_BY_POLICY -> Outcome.BLOCKED_BY_POLICY
            AutoLaunchResult.UNSUPPORTED, AutoLaunchResult.ERROR -> Outcome.FAILED
        }
}
