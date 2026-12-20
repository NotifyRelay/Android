package com.xzyht.notifyrelay.shared.feature.appslist.viewmodel

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import com.xzyht.notifyrelay.shared.feature.appslist.AppIconPort

/**
 * 应用图标承载（平台无关）。
 *
 * 图标数据经 [AppIconPort] 提供，本类不持有平台上下文。
 */
class AppIconViewModel(
    private val port: AppIconPort,
) : ViewModel() {
    private val cache = mutableMapOf<String, ImageBitmap?>()

    /** 图标更新信号。 */
    val iconUpdatesFlow get() = port.iconUpdates

    /** 取指定包名的图标；结果经 [onResult] 回调。 */
    fun loadIcon(
        packageName: String,
        onResult: (ImageBitmap?) -> Unit,
    ) {
        cache[packageName]?.let {
            onResult(it)
            return
        }
        launchIconLoad(packageName, { port.localIcon(packageName) }, onResult) { icon ->
            cache[packageName] = icon
        }
    }

    /** 取外部应用图标。 */
    fun externalIcon(
        packageName: String,
        onResult: (ImageBitmap?) -> Unit,
    ) = launchIconRequest({ port.externalIcon(packageName) }, onResult)

    /** 取应用图标并在缺失时自动请求。 */
    fun iconWithAutoRequest(
        packageName: String,
        onResult: (ImageBitmap?) -> Unit,
    ) = launchIconRequest({ port.iconWithAutoRequest(packageName) }, onResult)
}
