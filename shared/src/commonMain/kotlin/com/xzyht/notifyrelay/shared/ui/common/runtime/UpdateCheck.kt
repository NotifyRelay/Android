package com.xzyht.notifyrelay.shared.ui.common.runtime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.xzyht.notifyrelay.data.AppPreferences
import com.xzyht.notifyrelay.data.prefBoolean
import com.xzyht.notifyrelay.shared.ui.dialog.UpdateDialog
import github.xzynine.checkupdata.CheckUpdateManager
import github.xzynine.checkupdata.asset.AssetSpec
import github.xzynine.checkupdata.download.DownloadSourceConfig
import github.xzynine.checkupdata.download.DownloadSourceMode
import github.xzynine.checkupdata.download.SystemDownloader
import github.xzynine.checkupdata.model.ReleaseInfo
import github.xzynine.checkupdata.model.UpdateResult
import github.xzynine.checkupdata.model.UpdateResult.Error
import github.xzynine.checkupdata.version.VersionRule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** 检测更新时是否包含预发布版本的偏好键，两端共用同一份设置。 */
const val INCLUDE_PRERELEASE_KEY = "check_update_include_prerelease"

/** 下载镜像候选前缀，按优先级排列；AUTO 模式在探测后优先使用可用镜像。 */
val UPDATE_MIRROR_PREFIXES: List<String> =
    listOf(
        "https://gh-proxy.org/",
        "https://gh.llkk.cc/",
        "https://ghfast.top/",
    )

/** 构建固定使用 AUTO 的下载源配置。 */
fun updateSourceConfig(): DownloadSourceConfig =
    DownloadSourceConfig(
        mode = DownloadSourceMode.AUTO,
        mirrorPrefixes = UPDATE_MIRROR_PREFIXES,
    )

/** 读取「包含预发布版本」开关。 */
fun includePrereleaseEnabled(): Boolean = AppPreferences.get(prefBoolean(INCLUDE_PRERELEASE_KEY), false)

/** 写入「包含预发布版本」开关。 */
fun setIncludePrereleaseEnabled(enabled: Boolean) {
    AppPreferences.set(prefBoolean(INCLUDE_PRERELEASE_KEY), enabled)
}

/** 渠道映射：包含预发布时检查全部发布，否则只看正式发布。 */
fun versionRuleFor(includePrerelease: Boolean): VersionRule = if (includePrerelease) VersionRule.LATEST else VersionRule.STABLE

/**
 * Android APK 资产规格。
 *
 * @param abis 设备支持的 ABI 优先级顺序，已安装应用的 ABI 应排在最前
 */
fun androidApkAssetSpec(abis: List<String>): AssetSpec =
    AssetSpec(
        contentTypes = listOf("application/vnd.android.package-archive"),
        nameSuffixes = listOf(".apk"),
        excludedNameTokens = listOf("debug"),
        abis = abis,
    )

/** 桌面端 MSIX 资产规格：只接受 MSIX 安装包，排除调试包与签名证书。 */
fun desktopMsixAssetSpec(): AssetSpec =
    AssetSpec(
        contentTypes =
            listOf(
                "application/octet-stream",
                "application/vnd.ms-appx",
                "application/msix",
                "application/x-msix",
            ),
        nameSuffixes = listOf(".msix"),
        excludedNameTokens = listOf("debug"),
    )

/**
 * 检测更新的平台差异。
 *
 * 规则选择、资产规格、结果分流、对话框、失败提示与下载源配置都在本模块实现一次；
 * 两端只提供当前版本、检查入口、本平台资产规格与下载执行。
 */
interface UpdatePlatform {
    /** 当前版本号，与远端版本比较。 */
    val currentVersion: String

    /** 更新检查入口，缓存目录由平台决定。 */
    fun manager(): CheckUpdateManager

    /** 本平台可安装的发行资产规格，检查与下载共用。 */
    fun assetSpec(): AssetSpec

    /**
     * 下载发行包；结果由调用方统一分流。
     *
     * @param onProgress 下载进度回调
     */
    suspend fun download(
        release: ReleaseInfo,
        onProgress: (Long, Long?) -> Unit = { _, _ -> },
    ): SystemDownloader.DownloadResult
}

/** 一次检测得到的版本对话框数据。 */
class UpdateDialogData(
    val releaseInfo: ReleaseInfo?,
    val hasUpdate: Boolean,
    val allReleases: List<ReleaseInfo>,
)

/** 由检测结果取对话框数据；[Error] 返回 null，此时只提示失败、不弹对话框。 */
fun UpdateResult.toDialogData(): UpdateDialogData? =
    when (this) {
        is UpdateResult.HasUpdate -> UpdateDialogData(releaseInfo, hasUpdate = true, allReleases = allReleases)
        is UpdateResult.NoUpdate -> UpdateDialogData(releaseInfo, hasUpdate = false, allReleases = allReleases)
        is Error -> null
    }

/** 取失败结果的结构化提示；优先使用 [github.xzynine.checkupdata.model.UpdateError] 的分类文案。 */
fun UpdateResult.Error.displayMessage(): String = error?.message ?: message

/**
 * 进程级更新会话持有者。
 *
 * 会话由首次进入关于页时创建，协程作用域独立于页面组合；离开页面只解除界面观察，
 * 正在进行的探测、下载与校验继续完成，返回页面后读取同一份状态。
 */
object UpdateCheckSessionHolder {
    private var session: UpdateCheckHandle? = null

    internal fun obtain(platform: UpdatePlatform): UpdateCheckHandle {
        session?.let { return it }
        return UpdateCheckHandle(platform).also { session = it }
    }
}

/**
 * 检测更新的界面状态与动作。
 *
 * 检查结果与下载分流在此收口，调用方只读 [checking]、[failure]、[downloaded] 与 [dialog]。
 * 实例由 [UpdateCheckSessionHolder] 持有，不随关于页销毁；只有显式 [cancelDownload] 才终止下载。
 */
@Stable
class UpdateCheckHandle internal constructor(
    private val platform: UpdatePlatform,
) {
    /** 检查与下载自己的协程作用域，不随组合销毁。 */
    private val jobScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var downloadJob: Job? = null

    /** 最近一次检查的失败原因；由界面取走提示后置空。 */
    var failure: String? by mutableStateOf(null)
        private set

    /** 下载成功的结果；由界面取走交付后置空。 */
    var downloaded: SystemDownloader.DownloadResult.Success? by mutableStateOf(null)
        private set

    /** 是否正在检查。 */
    var checking: Boolean by mutableStateOf(false)
        private set

    /** 是否正在探测或下载。 */
    var downloading: Boolean by mutableStateOf(false)
        private set

    /** 当前下载进度描述；未下载时为 null。 */
    var downloadProgress: String? by mutableStateOf(null)
        private set

    /** 本次下载实际使用的源名称；未确定时为 null。 */
    var downloadSourceLabel: String? by mutableStateOf(null)
        private set

    /** 非空即展示版本对话框。 */
    internal var dialog: UpdateDialogData? by mutableStateOf(null)
        private set

    /** 检查更新；检查进行中时忽略重复触发。 */
    fun check(includePrerelease: Boolean = includePrereleaseEnabled()) {
        if (checking) return
        checking = true
        jobScope.launch {
            val result =
                try {
                    platform.manager().checkUpdate(
                        owner = "NotifyRelay",
                        repo = "Android",
                        currentVersion = platform.currentVersion,
                        rule = versionRuleFor(includePrerelease),
                        assetSpec = platform.assetSpec(),
                    )
                } catch (e: CancellationException) {
                    checking = false
                    throw e
                } catch (_: Exception) {
                    null
                }
            checking = false
            val data = result?.toDialogData()
            when {
                data != null -> dialog = data
                result is Error -> failure = result.displayMessage()
                else -> failure = "检查更新异常"
            }
        }
    }

    /** 下载选中版本；探测期间提示正在检测，成功结果仅在下载并校验完成后交由界面交付。 */
    internal fun download(release: ReleaseInfo) {
        if (downloading) return
        downloading = true
        downloadProgress = "正在检测下载源..."
        downloadSourceLabel = null
        downloadJob =
            jobScope.launch {
                try {
                    val result =
                        platform.download(release) { bytes, total ->
                            downloadProgress =
                                if (total != null && total > 0) {
                                    "已下载 " + (bytes * 100 / total).coerceIn(0, 100) + "%"
                                } else {
                                    "已下载 " + (bytes / 1024) + " KB"
                                }
                        }
                    when (result) {
                        is SystemDownloader.DownloadResult.Success -> {
                            downloadSourceLabel = result.source?.label
                            downloadProgress = "下载完成"
                            downloaded = result
                        }
                        is SystemDownloader.DownloadResult.NoAsset -> {
                            downloadProgress = null
                            failure = "该版本没有本平台的安装包"
                        }
                        is SystemDownloader.DownloadResult.Error -> {
                            downloadProgress = null
                            failure = "下载失败: " + result.message
                        }
                    }
                } catch (e: CancellationException) {
                    downloadProgress = null
                    downloadSourceLabel = null
                    throw e
                } catch (e: Exception) {
                    downloadProgress = null
                    failure = "下载失败: " + (e.message ?: "未知错误")
                } finally {
                    downloading = false
                    downloadJob = null
                }
            }
    }

    /** 显式取消当前下载；页面销毁不调用。 */
    fun cancelDownload() {
        downloadJob?.cancel()
    }

    internal fun dismiss() {
        dialog = null
    }

    internal fun clearFailure() {
        failure = null
    }

    internal fun clearDownloaded() {
        downloaded = null
    }
}

/**
 * 取得进程级更新会话并渲染版本对话框。
 *
 * @param platform 平台差异；首次创建会话后由会话持有，页面重建不替换
 */
@Composable
fun rememberUpdateCheck(
    platform: UpdatePlatform,
): UpdateCheckHandle {
    val handle = remember { UpdateCheckSessionHolder.obtain(platform) }

    handle.dialog?.let { data ->
        UpdateDialog(
            showDialog = remember(data) { mutableStateOf(true) },
            releaseInfo = data.releaseInfo,
            currentVersion = platform.currentVersion,
            hasUpdate = data.hasUpdate,
            allReleases = data.allReleases,
            onDownload = { release -> handle.download(release) },
            onDismiss = { handle.dismiss() },
        )
    }

    return handle
}
