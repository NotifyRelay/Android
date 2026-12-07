package com.xzyht.notifyrelay.shared.platform.port.scrcpy

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/** 全屏投屏的运行态。 */
sealed interface ScrcpyFullscreenState {
    /** 正在连接设备。 */
    data object Connecting : ScrcpyFullscreenState

    /** 正在启动投屏。 */
    data object Starting : ScrcpyFullscreenState

    /** 启动失败；[message] 面向用户。 */
    data class Failed(
        val message: String,
    ) : ScrcpyFullscreenState

    /** 运行中。 */
    data class Running(
        val deviceName: String,
        val width: Int,
        val height: Int,
        val codecLabel: String,
    ) : ScrcpyFullscreenState
}

/**
 * 全屏投屏的画面与触摸端口。
 *
 * 画面渲染、原始触摸采集与坐标换算、输入法桥接由平台侧实现；本接口只暴露已经换算成
 * 设备像素的回调与一个可组合的画面槽位，使界面层不接触任何原生类型。
 */
interface ScrcpyDisplayPort {
    /**
     * 渲染设备画面并接管触摸。
     *
     * @param deviceWidth 设备画面宽度（像素）
     * @param deviceHeight 设备画面高度（像素）
     * @param imeToken 非 0 时弹出软键盘；值变化即重新请求
     * @param onTouch 触摸回调，坐标已换算为设备像素
     * @param onCommitText 输入法提交的文本
     * @param onDeleteSurrounding 输入法删除光标前后的字符数
     */
    @Composable
    fun Display(
        deviceWidth: Int,
        deviceHeight: Int,
        imeToken: Int,
        onTouch: (action: Int, pointerId: Long, x: Int, y: Int, pressure: Float, buttons: Int) -> Unit,
        onCommitText: (String) -> Unit,
        onDeleteSurrounding: (beforeLength: Int, afterLength: Int) -> Unit,
        modifier: Modifier,
    )
}

/**
 * 全屏投屏的会话端口。
 *
 * 读取配置、连接设备、启停会话与注入输入；实现由平台侧提供。
 */
interface ScrcpyFullscreenSessionPort {
    /** 当前运行态。 */
    fun state(): ScrcpyFullscreenState

    /** 启动会话；失败时运行态转为 [ScrcpyFullscreenState.Failed]。 */
    fun start()

    /** 停止会话并断开连接。 */
    fun stop()

    /** 当前帧率。 */
    fun currentFps(): Float

    /** 注入触摸事件。 */
    fun injectTouch(
        action: Int,
        pointerId: Long,
        x: Int,
        y: Int,
        pressure: Float,
        buttons: Int,
    )

    /** 注入按键；[action] 取 0 按下 / 1 抬起。 */
    fun injectKeycode(
        action: Int,
        keycode: Int,
    )

    /** 提交输入法文本。 */
    suspend fun commitText(text: String)

    /** 删除输入法光标前后的字符。 */
    suspend fun deleteSurroundingText(
        beforeLength: Int,
        afterLength: Int,
    )
}

/** 由宿主提供实现。 */
val LocalScrcpyDisplayPort = staticCompositionLocalOf<ScrcpyDisplayPort?> { null }

/** 由宿主提供实现。 */
val LocalScrcpyFullscreenSessionPort = staticCompositionLocalOf<ScrcpyFullscreenSessionPort?> { null }
