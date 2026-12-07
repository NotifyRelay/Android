package com.xzyht.notifyrelay.feature.share

import android.content.Context
import android.os.Environment
import com.xzyht.notifyrelay.base.util.PermissionHelper
import java.io.File

/**
 * 文件通道落地目录解析。
 *
 * 首选系统下载目录下的 NotifyRelay 子目录；无存储权限时回退到应用外部私有目录，
 * 由调用方把 [Resolved.fallback] 展示给用户。
 */
object DownloadDirResolver {
    private const val DIR_NAME = "NotifyRelay"

    /** 解析结果。 */
    data class Resolved(
        val path: String,
        val fallback: Boolean,
    )

    /** 按当前权限解析下载目录。 */
    fun resolve(context: Context): Resolved {
        val granted = PermissionHelper.checkManageExternalStoragePermission()
        if (granted) {
            val publicDir =
                File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), DIR_NAME)
            if (publicDir.exists() || publicDir.mkdirs()) {
                return Resolved(publicDir.absolutePath, false)
            }
        }
        val privateDir =
            File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), DIR_NAME)
        if (!privateDir.exists()) privateDir.mkdirs()
        return Resolved(privateDir.absolutePath, true)
    }

    /** 文件通道的临时目录（归档产物与待发送副本）。 */
    fun cacheDir(context: Context): File = File(context.cacheDir, "shares").also { if (!it.exists()) it.mkdirs() }
}
