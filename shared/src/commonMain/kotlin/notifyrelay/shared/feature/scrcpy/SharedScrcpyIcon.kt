package notifyrelay.shared.feature.scrcpy

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import notifyrelay.shared.generated.resources.Res
import notifyrelay.shared.generated.resources.ic_screen_mirroring
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.getDrawableResourceBytes
import org.jetbrains.compose.resources.getSystemResourceEnvironment
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.vectorResource

/**
 * 屏幕镜像图标的唯一来源。
 *
 * 与 [notifyrelay.shared.feature.appslist.SharedAppIcon] 同一份分发方式：矢量随 :shared 的
 * composeResources 打包（`composeResources/drawable/ic_screen_mirroring.xml`），两端共用一份；
 * Android 与桌面端都不另存平台资源副本。
 *
 * - Composable 场景用 [painter]
 * - 需要平台资源标识的场景（快捷方式、通知小图标）用 [bytes] 取矢量字节后自行转换
 */
object SharedScrcpyIcon {
    /**
     * 图标自身的填充色。
     *
     * 需要按状态着色时用本值作为可用态颜色：托盘等原生菜单在 tint 为空时
     * 会改用菜单主题色，图标原色因而丢失。
     */
    val fillColor: Color = Color(0xFF75FBFD)

    /** 矢量资源本身。 */
    val drawable: DrawableResource
        get() = Res.drawable.ic_screen_mirroring

    @Volatile
    private var cachedBytes: ByteArray? = null

    /** 在 Composable 中取图标画笔。 */
    @Composable
    fun painter(): Painter = painterResource(Res.drawable.ic_screen_mirroring)

    /**
     * 在 Composable 中取矢量图标。
     *
     * 需要按状态着色时用本方法：菜单项等场景支持着色，Painter 不能。
     */
    @Composable
    fun vector(): ImageVector = vectorResource(Res.drawable.ic_screen_mirroring)

    /** 同步取已缓存的矢量字节；首次调用返回 null。 */
    fun bytesOrNull(): ByteArray? = cachedBytes

    /** 读取矢量字节；失败时返回 null。 */
    suspend fun bytes(): ByteArray? {
        cachedBytes?.let { return it }
        val value = runCatching { getDrawableResourceBytes(getSystemResourceEnvironment(), Res.drawable.ic_screen_mirroring) }.getOrNull()
        cachedBytes = value
        return value
    }
}
