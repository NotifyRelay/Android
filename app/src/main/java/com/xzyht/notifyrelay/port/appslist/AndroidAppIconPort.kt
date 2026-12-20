package com.xzyht.notifyrelay.port.appslist

import android.content.Context
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.feature.appslist.AppIconRepository
import com.xzyht.notifyrelay.shared.feature.appslist.AppIconPort
import kotlinx.coroutines.flow.StateFlow

/**
 * 以 [AppIconRepository] 实现 [AppIconPort]。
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
