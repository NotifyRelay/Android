package com.xzyht.notifyrelay.shared.platform.port.file

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 本机文件的选取入口。
 *
 * 「发送文件」在两端都从本机文件系统取源：桌面端用系统文件对话框，
 * 安卓端用系统文档选择器。选中结果统一成为一批待发送文件，
 * 目标设备选择与传输由 [FileSharePort] 承担，本端口只管取路径。
 */
interface FilePickerPort {
    /**
     * 弹出选择器；用户取消时不产生任何动作。
     *
     * 实现须自行把选中项登记到 [FileSharePort]（经 `requestShare`），
     * 因为选择器的回调时机与调用栈不同（安卓为 ActivityResult 回调）。
     */
    fun pickFilesToShare()
}

/** 由宿主提供实现；未提供时「发送文件」入口不出现。 */
val LocalFilePickerPort = staticCompositionLocalOf<FilePickerPort?> { null }
