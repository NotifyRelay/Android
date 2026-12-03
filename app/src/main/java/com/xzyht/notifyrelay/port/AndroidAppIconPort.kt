package com.xzyht.notifyrelay.port

import android.content.Context
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.xzyht.notifyrelay.feature.appslist.AppIconRepository
import kotlinx.coroutines.flow.StateFlow
import notifyrelay.domain.feature.device.model.DeviceInfo
import notifyrelay.shared.feature.appslist.AppIconPort

/**
 * 以 [com.xzyht.notifyrelay.feature.appslist.AppIconRepository] 实现 [AppIconPort]。
 *
 * 需在应用启动时以进程 Context 创建并注册到 `AppIconPortRegistry`。
 */
class AndroidAppIconPort(
    private val context: Context,
) : AppIconPort {
    override val iconUpdates: StateFlow<Pair<String, Long>?> get() = AppIconRepository.iconUpdates

    override suspend fun localIcon(packageName: String): ImageBitmap? = AppIconRepository.getAppIconAsync(context, packageName)?.asImageBitmap()

    override suspend fun externalIcon(packageName: String): ImageBitmap? = AppIconRepository.getExternalAppIcon(packageName)?.asImageBitmap()

    override suspend fun externalIcons(packageNames: List<String>): Map<String, ImageBitmap?> =
        AppIconRepository
            .getExternalAppIcons(packageNames)
            .mapValues { (_, icon) -> icon?.asImageBitmap() }

    override suspend fun iconWithAutoRequest(
        packageName: String,
        sourceDevice: DeviceInfo?,
    ): ImageBitmap? =
        AppIconRepository
            .getAppIconWithAutoRequest(context, packageName, sourceDevice = sourceDevice)
            ?.asImageBitmap()

    override suspend fun cacheExternalIcon(
        packageName: String,
        icon: ImageBitmap?,
        deviceUuid: String,
    ) {
        AppIconRepository.cacheExternalAppIcon(
            packageName,
            icon?.asAndroidBitmap(),
            deviceUuid,
        )
    }
}
