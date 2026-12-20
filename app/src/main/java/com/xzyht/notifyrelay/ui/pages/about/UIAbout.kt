package com.xzyht.notifyrelay.ui.pages.about

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.BuildConfig
import com.xzyht.notifyrelay.base.log.LogFileStore
import com.xzyht.notifyrelay.base.log.zipLogShards
import com.xzyht.notifyrelay.base.util.ToastUtils
import com.xzyht.notifyrelay.base.util.image.toBitmapOrDefault
import com.xzyht.notifyrelay.core.NativeCore
import com.xzyht.notifyrelay.platform.util.ApkArchMatcher
import com.xzyht.notifyrelay.platform.util.LogDirectoryOpener
import com.xzyht.notifyrelay.shared.ui.common.runtime.UpdatePlatform
import com.xzyht.notifyrelay.shared.ui.common.runtime.androidApkAssetSpec
import com.xzyht.notifyrelay.shared.ui.common.runtime.updateSourceConfig
import com.xzyht.notifyrelay.shared.ui.pages.about.AboutScreen
import github.xzynine.checkupdata.CheckUpdateManager
import github.xzynine.checkupdata.asset.AssetSpec
import github.xzynine.checkupdata.download.SystemDownloader
import github.xzynine.checkupdata.model.ReleaseInfo
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File

/** 安卓关于页：共用界面，注入版本补充行、应用图标、APK 资产规格与下载方式。 */
@Composable
fun UIAbout(onOpenLicenses: () -> Unit) {
    val context = LocalContext.current
    val colorScheme = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles

    val updateManager = remember { CheckUpdateManager(context.applicationContext) }
    val updatePlatform =
        remember {
            object : UpdatePlatform {
                override val currentVersion: String = BuildConfig.VERSION_NAME

                override fun manager(): CheckUpdateManager = updateManager

                override fun assetSpec(): AssetSpec =
                    androidApkAssetSpec(
                        ApkArchMatcher.supportedAbis(context),
                    )

                override suspend fun download(
                    release: ReleaseInfo,
                    onProgress: (Long, Long?) -> Unit,
                ): SystemDownloader.DownloadResult =
                    updateManager.downloadRelease(
                        releaseInfo = release,
                        sourceConfig = updateSourceConfig(),
                        assetSpec = assetSpec(),
                        onProgress = onProgress,
                    )
            }
        }
    val appIcon =
        remember {
            runCatching {
                context.packageManager
                    .getApplicationIcon(context.packageName)
                    .toBitmapOrDefault(96)
                    .asImageBitmap()
            }.getOrNull()
        }

    AboutScreen(
        versionSummary = "主版本: " + BuildConfig.VERSION_NAME + "\n内部版本: " + BuildConfig.VERSION_CODE,
        appIcon = appIcon,
        updatePlatform = updatePlatform,
        onOpenDirectory = {
            val info = LogFileStore.storageInfo()
            if (info == null) {
                ToastUtils.showShortToast(context, "日志目录尚未初始化")
            } else if (!LogDirectoryOpener.openLogDirectory(context, "logs")) {
                LogDirectoryOpener.reportFailure(context, info.directory)
            }
        },
        onExport = {
            runCatching {
                val info = LogFileStore.storageInfo() ?: return@runCatching
                val target = File(context.getExternalFilesDir(null) ?: context.filesDir, "notifyrelay-logs-" + System.currentTimeMillis() + ".zip")
                if (zipLogShards(info.directory, target.absolutePath)) {
                    ToastUtils.showShortToast(context, "已导出到 " + target.absolutePath)
                } else {
                    ToastUtils.showShortToast(context, "没有可导出的日志")
                }
            }.onFailure { ToastUtils.showShortToast(context, "导出失败: " + (it.message ?: "")) }
        },
        onDownloaded = { result -> installDownloadedApk(context, result) },
        versionDetailsSlot = {
            Text(
                text = "Rust Core: " + NativeCore.getGitHash().ifEmpty { "未加载" },
                style = textStyles.body2,
                color = colorScheme.onSurfaceSecondary,
                modifier = Modifier.padding(horizontal = 16.dp).padding(top = 4.dp),
            )
            // UniFFI 生成的绑定与 NativeCore 走同一条 Rust 库的不同调用路径
            Text(
                text = "Rust 核心版本: " + NativeCore.getCrateVersion().ifEmpty { "未加载" },
                style = textStyles.body2,
                color = colorScheme.onSurfaceSecondary,
                modifier = Modifier.padding(horizontal = 16.dp).padding(top = 4.dp),
            )
        },
        onOpenLicenses = onOpenLicenses,
    )
}

/** 下载并校验完成后拉起系统安装器；未授予未知来源安装权限时引导到系统设置。 */
private fun installDownloadedApk(
    context: Context,
    result: SystemDownloader.DownloadResult.Success,
) {
    if (!context.packageManager.canRequestPackageInstalls()) {
        ToastUtils.showShortToast(context, "请允许安装未知应用后重试")
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + context.packageName))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.onFailure { ToastUtils.showShortToast(context, "无法打开安装权限设置: " + (it.message ?: "")) }
        return
    }
    val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
    val uri = downloadManager?.getUriForDownloadedFile(result.downloadId)
    if (uri == null) {
        ToastUtils.showShortToast(context, "无法打开已下载的安装包")
        return
    }
    val intent =
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    runCatching { context.startActivity(intent) }
        .onFailure { ToastUtils.showShortToast(context, "无法启动安装: " + (it.message ?: "")) }
}
