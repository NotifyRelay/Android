package com.xzyht.notifyrelay.shared.ui.pages.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 当前投屏会话的运行态。
 *
 * 会话由设备页启动、被全屏控制页与高级参数页共用；写入方是启动与停止的调用点，
 * 读取方是配置页面对「会话进行中不可改参数」的禁用判定。
 */
object ScrcpySessionHolder {
    /** 会话是否正在运行。 */
    var running by mutableStateOf(false)
}
