package notifyrelay.shared.feature.scrcpy

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import notifyrelay.shared.generated.resources.Res
import notifyrelay.shared.generated.resources.ic_screen_mirroring
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/**
 * 屏幕镜像图标。
 *
 * 与 [notifyrelay.shared.feature.appslist.SharedAppIcon] 同一份分发方式：矢量随 :shared 的
 * composeResources 打包，Android 与桌面端共用；快捷方式等需要平台资源标识的场景由调用方
 * 用 [drawable] 取资源名自行解析。
 */
object SharedScrcpyIcon {
    /** 矢量资源本身。 */
    val drawable: DrawableResource
        get() = Res.drawable.ic_screen_mirroring

    /** 在 Composable 中取图标画笔。 */
    @Composable
    fun painter(): Painter = painterResource(Res.drawable.ic_screen_mirroring)
}
