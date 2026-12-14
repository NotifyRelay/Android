package com.xzyht.notifyrelay.shared.ui.pages.about

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.data.Storage
import com.xzyht.notifyrelay.shared.platform.port.system.LocalToastPort
import com.xzyht.notifyrelay.shared.ui.common.glass.rememberAppTextFieldState
import com.xzyht.notifyrelay.shared.ui.common.layout.topAppBarScrollInset
import com.xzyht.notifyrelay.shared.ui.common.runtime.UpdatePlatform
import com.xzyht.notifyrelay.shared.ui.common.runtime.includePrereleaseEnabled
import com.xzyht.notifyrelay.shared.ui.common.runtime.rememberUpdateCheck
import com.xzyht.notifyrelay.shared.ui.common.runtime.setIncludePrereleaseEnabled
import github.xzynine.checkupdata.download.SystemDownloader
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.time.Duration.Companion.milliseconds

/** 下载代理默认地址：直连 GitHub 不稳定，默认走可用镜像。 */
private const val DEFAULT_PROXY_URL = "https://gh.llkk.cc/"

/** 下载代理地址的偏好键。 */
private const val PROXY_URL_KEY = "check_update_proxy_url"

/** 代理输入落盘的防抖间隔。 */
private const val SAVE_DEBOUNCE_MS = 500L

/**
 * 关于页，两端共用。
 *
 * 版本信息、检测更新、预发布开关、下载代理与日志存储都在此处实现一次；
 * 平台差异经参数注入：应用图标、版本补充行、日志动作、开机自启区块与更新平台。
 *
 * @param versionSummary 版本行摘要，如「主版本: 1.2.3」
 * @param appIcon 应用图标；null 时显示占位
 * @param updatePlatform 检测更新的平台差异
 * @param onOpenDirectory 打开日志目录
 * @param onExport 导出日志
 * @param versionDetailsSlot 版本行下方的平台补充信息；null 时不渲染
 * @param autoLaunchSlot 平台专有区块（桌面端注入开机自启开关）；null 时不渲染
 * @param proxyHint 代理输入提示文案；null 时不渲染代理输入
 * @param onOpenLicenses 打开开源许可页；null 时不渲染该入口
 */
@OptIn(FlowPreview::class)
@Composable
fun AboutScreen(
    versionSummary: String,
    appIcon: ImageBitmap?,
    updatePlatform: UpdatePlatform,
    onOpenDirectory: () -> Unit,
    onExport: () -> Unit,
    versionDetailsSlot: (@Composable () -> Unit)? = null,
    autoLaunchSlot: (@Composable () -> Unit)? = null,
    proxyHint: String? = "需完整https地址，以/结尾，如：https://gh.llkk.cc/",
    onDownloaded: ((SystemDownloader.DownloadResult.Success) -> Unit)? = null,
    onOpenLicenses: (() -> Unit)? = null,
) {
    val colorScheme = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles
    val scrollState = rememberScrollState()

    var includePrerelease by rememberSaveable { mutableStateOf(includePrereleaseEnabled()) }
    // 代理地址含尚未落盘的输入：旋转后按最近一次键入的文本恢复，不由存储旧值覆盖
    var proxyUrl by rememberSaveable { mutableStateOf(Storage.getString(PROXY_URL_KEY, DEFAULT_PROXY_URL)) }
    val proxyUrlState = rememberAppTextFieldState(proxyUrl) { proxyUrl = it }

    // 代理输入逐字符变化，落盘按防抖合并，避免每次按键写一次存储
    LaunchedEffect(proxyUrl) {
        snapshotFlow { proxyUrl }
            .debounce(SAVE_DEBOUNCE_MS.milliseconds)
            .onEach { url -> Storage.putString(PROXY_URL_KEY, url) }
            .launchIn(this)
    }

    val toastPort = LocalToastPort.current
    val updateCheck =
        rememberUpdateCheck(
            platform = updatePlatform,
            includePrerelease = { includePrerelease },
            proxyUrl = { proxyUrl },
        )

    // 检查与下载的提示两端共用同一文案
    LaunchedEffect(updateCheck.failure) {
        updateCheck.failure?.let {
            toastPort.short("检查更新失败: " + it)
            updateCheck.clearFailure()
        }
    }
    LaunchedEffect(updateCheck.downloaded) {
        updateCheck.downloaded?.let { result ->
            updateCheck.clearDownloaded()
            toastPort.short("开始下载 " + result.fileName)
            onDownloaded?.invoke(result)
        }
    }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = topAppBarScrollInset())
                .verticalScroll(scrollState),
    ) {
        AboutHeader(appIcon)

        // 版本信息同时是开发者模式的激活入口：连续点击 5 次激活
        ArrowPreference(
            title = "版本信息",
            summary = versionSummary,
            onClick = rememberDeveloperModeActivation(),
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        versionDetailsSlot?.invoke()

        Spacer(modifier = Modifier.height(8.dp))

        ArrowPreference(
            title = "检测更新",
            summary = if (updateCheck.checking) "检查中..." else "点击检查是否有新版本",
            onClick = { updateCheck.check() },
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        Spacer(modifier = Modifier.height(8.dp))

        SwitchPreference(
            title = "包含预发布版本",
            checked = includePrerelease,
            summary = "检测更新时包含预发布版本(极其不稳定)",
            onCheckedChange = {
                includePrerelease = it
                setIncludePrereleaseEnabled(it)
            },
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        if (proxyHint != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "下载代理设置",
                style = textStyles.main,
                color = colorScheme.onSurfaceSecondary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            TextField(
                state = proxyUrlState,
                label = proxyHint,
                modifier = Modifier.padding(horizontal = 16.dp),
                lineLimits = TextFieldLineLimits.SingleLine,
            )
        }

        autoLaunchSlot?.invoke()

        LogStorageSection(
            onOpenDirectory = onOpenDirectory,
            onExport = onExport,
        )

        if (onOpenLicenses != null) {
            Spacer(modifier = Modifier.height(8.dp))
            ArrowPreference(
                title = "开源许可",
                summary = "第三方依赖清单与许可证",
                onClick = onOpenLicenses,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "© 2026 Notify Relay",
            style = textStyles.body2,
            color = colorScheme.onSurfaceSecondary,
            modifier =
                Modifier
                    .padding(24.dp)
                    .align(Alignment.CenterHorizontally),
        )
    }
}
