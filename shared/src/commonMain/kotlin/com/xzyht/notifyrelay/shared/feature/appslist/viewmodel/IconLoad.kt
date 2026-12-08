package com.xzyht.notifyrelay.shared.feature.appslist.viewmodel

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

/**
 * 在所属 ViewModel 的作用域里异步取图标，并把结果交给回调。
 *
 * 图标读取一律容忍失败：端口实现可能因平台能力缺失、权限或对端不可达而抛异常，
 * 调用方要的是「没有图标」而不是一个崩溃的界面，因此异常在这里收敛为 null。
 * 通知历史、超级岛历史、应用选择与应用图标四个承载共用本函数，
 * 各自只负责自己的缓存写入（[onLoaded]）。
 *
 * @param packageName 包名。
 * @param load 实际的图标读取，由调用方绑定到各自端口。
 * @param onResult 结果回调，可能收到 null。
 * @param onLoaded 结果产出后的附加动作，通常用于写缓存。
 */
internal fun ViewModel.launchIconLoad(
    packageName: String,
    load: suspend () -> ImageBitmap?,
    onResult: (ImageBitmap?) -> Unit,
    onLoaded: (ImageBitmap?) -> Unit = {},
) {
    viewModelScope.launch {
        val icon = runCatching { load() }.getOrNull()
        onLoaded(icon)
        onResult(icon)
    }
}

/**
 * 同 [launchIconLoad]，但不缓存、也不接收包名。
 *
 * 外部图标与「缺失时自动请求」的图标不参与本地缓存，只是把一次异步读取的结果转成回调。
 *
 * @param load 实际的图标读取，由调用方绑定到各自端口。
 * @param onResult 结果回调，可能收到 null。
 */
internal fun ViewModel.launchIconRequest(
    load: suspend () -> ImageBitmap?,
    onResult: (ImageBitmap?) -> Unit,
) {
    viewModelScope.launch {
        onResult(runCatching { load() }.getOrNull())
    }
}
