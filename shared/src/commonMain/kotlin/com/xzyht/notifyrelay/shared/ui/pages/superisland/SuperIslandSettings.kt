package com.xzyht.notifyrelay.shared.ui.pages.superisland

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import com.xzyht.notifyrelay.base.SuperIslandStorageKeys
import com.xzyht.notifyrelay.base.config.FilterConfigDefaults
import com.xzyht.notifyrelay.data.config.SuperIslandConfigPolicy
import com.xzyht.notifyrelay.data.database.entity.SuperIslandMirrorFilterEntity
import com.xzyht.notifyrelay.data.database.repository.DatabaseRepository
import com.xzyht.notifyrelay.domain.feature.notification.superisland.SpecInjectionMode
import com.xzyht.notifyrelay.domain.platform.FormFactorPortRegistry
import com.xzyht.notifyrelay.shared.feature.appslist.viewmodel.superIslandSettingsViewModel
import com.xzyht.notifyrelay.shared.feature.notification.viewmodel.SuperIslandSettingsViewModel
import com.xzyht.notifyrelay.shared.platform.port.system.LocalPreferencePort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalToastPort
import com.xzyht.notifyrelay.shared.ui.common.glass.AppDropdownPreference
import com.xzyht.notifyrelay.shared.ui.common.layout.topAppBarScrollInset
import com.xzyht.notifyrelay.shared.ui.common.runtime.DebugFlags
import com.xzyht.notifyrelay.shared.ui.dialog.AppPickerDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 镜像应用的默认过滤包名。 */
private val DEFAULT_MIRROR_PACKAGES: List<String>
    get() = FilterConfigDefaults.defaultMirrorPackages

/** 注入方式选项。 */
val specInjectionOptions =
    listOf(
        "仅超级岛规范信息注入" to SpecInjectionMode.SUPER_ISLAND,
        "仅Live Updates规范信息注入" to SpecInjectionMode.LIVE_UPDATES,
    )

/**
 * 超级岛设置页。
 *
 * 配置读写经公共策略与仓储；平台专属的「测试超级岛分支」入口经 [onOpenTestBranch] 注入，
 * 传 null 时不显示该项。
 */
@Composable
fun UISuperIslandSettings(
    viewModel: SuperIslandSettingsViewModel = superIslandSettingsViewModel(),
    onOpenTestBranch: (() -> Unit)? = null,
) {
    val preferencePort = LocalPreferencePort.current
    val scope = rememberCoroutineScope()
    val toastPort = LocalToastPort.current
    val formFactor = FormFactorPortRegistry.current

    LaunchedEffect(Unit) {
        viewModel.load()
    }

    var enabled by remember { mutableStateOf(preferencePort?.getBoolean(SuperIslandStorageKeys.ENABLED, true) ?: true) }
    val showSuperIsland = viewModel.showSuperIsland
    val floatingWindowEnabled = viewModel.floatingWindowEnabled
    val notificationListEnabled = viewModel.notificationListEnabled
    val specInjectionMode = viewModel.specInjectionMode

    val hasFloatingWindowSetting = preferencePort?.getString(SuperIslandStorageKeys.FLOATING_WINDOW, "")?.isNotEmpty() ?: false
    val defaultFloatingWindowEnabled = SuperIslandConfigPolicy.defaultFloatingWindowEnabled(formFactor)

    var mirrorFilterEnabled by remember {
        mutableStateOf(preferencePort?.getBoolean(SuperIslandStorageKeys.MIRROR_FILTER_ENABLED, true) ?: true)
    }
    var customPackages by remember { mutableStateOf<List<SuperIslandMirrorFilterEntity>>(emptyList()) }
    var showAppPicker by remember { mutableStateOf(false) }

    val floatingWindowSummary =
        run {
            val baseSummary = "用于a16的livedata通知api被系统支持前使用浮窗展示超级岛"
            if (DebugFlags.DEBUG_UI_ENABLED.value) {
                val currentOsVersion = formFactor?.osVersion() ?: "未知"
                "$baseSummary (当前版本: $currentOsVersion, 有用户设置: ${if (hasFloatingWindowSetting) "是" else "否"}, 预设默认值: ${if (defaultFloatingWindowEnabled) "开启" else "关闭"})"
            } else {
                baseSummary
            }
        }

    suspend fun loadCustomPackages() {
        customPackages = withContext(Dispatchers.IO) { DatabaseRepository.getInstance().superIslandMirrorFilterDao.getAllPackages() }
    }

    LaunchedEffect(Unit) {
        loadCustomPackages()
    }

    val colorScheme = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles

    Surface(color = colorScheme.background) {
        val topInset = topAppBarScrollInset()
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(start = 16.dp, top = topInset + 12.dp, end = 16.dp, bottom = 12.dp)
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SwitchPreference(
                title = "超级岛读取",
                summary = "控制是否尝试从本机通知中读取小米超级岛数据并转发",
                checked = enabled,
                onCheckedChange = {
                    enabled = it
                    scope.launch { preferencePort?.putBoolean(SuperIslandStorageKeys.ENABLED, it) }
                },
            )

            SwitchPreference(
                title = "超级岛显示",
                summary = "控制是否显示来自远端的超级岛",
                checked = showSuperIsland,
                onCheckedChange = { viewModel.updateShowSuperIsland(it) },
            )

            SwitchPreference(
                title = "浮窗兼容",
                summary = floatingWindowSummary,
                checked = floatingWindowEnabled,
                onCheckedChange = { viewModel.updateFloatingWindowEnabled(it) },
            )

            SwitchPreference(
                title = "超级岛列表模式",
                summary = "平板默认开启，开启后系统外显仅保留一条超级岛，点击切换",
                checked = notificationListEnabled,
                onCheckedChange = { viewModel.updateNotificationListEnabled(it) },
            )

            AppDropdownPreference(
                title = "规范信息注入方式",
                summary = "控制通知中注入的规范信息类型",
                items = specInjectionOptions.map { it.first },
                selectedIndex = specInjectionOptions.indexOfFirst { it.second == specInjectionMode },
                onSelectedIndexChange = { index ->
                    if (index in specInjectionOptions.indices) {
                        val mode = specInjectionOptions[index].second
                        viewModel.updateSpecInjectionMode(mode)
                        if (mode == SpecInjectionMode.SUPER_ISLAND) {
                            toastPort.long("请通过lsp模块关闭超级岛白名单否则大概率无法展示")
                        }
                    }
                },
            )

            if (onOpenTestBranch != null) {
                ArrowPreference(
                    title = "测试超级岛分支",
                    onClick = onOpenTestBranch,
                )
            }

            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

            SwitchPreference(
                title = "镜像应用过滤",
                summary = "过滤双向对称应用的远程超级岛复刻（仅本地也存在同包名超级岛时触发）",
                checked = mirrorFilterEnabled,
                onCheckedChange = {
                    mirrorFilterEnabled = it
                    scope.launch { SuperIslandConfigPolicy.setMirrorFilterEnabled(it) }
                },
            )

            Text(
                "过滤包名列表",
                style = textStyles.main,
                color = colorScheme.onSurfaceSecondary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            val installedPackages = remember { viewModel.installedPackages() }

            DEFAULT_MIRROR_PACKAGES.forEach { packageName ->
                val isEnabled = customPackages.find { it.packageName == packageName }?.enabled ?: true
                MirrorPackageSwitch(
                    packageName = packageName,
                    viewModel = viewModel,
                    isInstalled = installedPackages.contains(packageName),
                    checked = isEnabled,
                    onCheckedChange = { value ->
                        viewModel.viewModelScope.launch {
                            withContext(Dispatchers.IO) {
                                DatabaseRepository.getInstance().superIslandMirrorFilterDao.upsert(
                                    SuperIslandMirrorFilterEntity(packageName, enabled = value),
                                )
                            }
                            loadCustomPackages()
                        }
                    },
                )
            }

            customPackages.filter { it.packageName !in DEFAULT_MIRROR_PACKAGES }.forEach { entity ->
                key(entity.packageName) {
                    val packageName = entity.packageName
                    var packageEnabled by remember(entity.packageName, entity.enabled) { mutableStateOf(entity.enabled) }

                    MirrorPackageSwitch(
                        packageName = packageName,
                        viewModel = viewModel,
                        isInstalled = installedPackages.contains(packageName),
                        checked = packageEnabled,
                        onCheckedChange = { value ->
                            packageEnabled = value
                            viewModel.viewModelScope.launch {
                                withContext(Dispatchers.IO) { DatabaseRepository.getInstance().superIslandMirrorFilterDao.setEnabled(packageName, value) }
                            }
                        },
                        endActions = {
                            IconButton(onClick = {
                                viewModel.viewModelScope.launch {
                                    withContext(Dispatchers.IO) { DatabaseRepository.getInstance().superIslandMirrorFilterDao.delete(packageName) }
                                    loadCustomPackages()
                                }
                            }) {
                                Symbol(
                                    symbol = MiuixIcons.Symbol.Delete,
                                    contentDescription = "删除",
                                    modifier = Modifier.size(16.dp),
                                    tint = LocalContentColor.current,
                                )
                            }
                        },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = { showAppPicker = true }) {
                    Text("选择应用")
                }
            }
        }
    }

    if (showAppPicker) {
        AppPickerDialog(
            visible = true,
            onDismiss = { showAppPicker = false },
            onAppSelected = { packageName ->
                showAppPicker = false
                viewModel.viewModelScope.launch {
                    withContext(Dispatchers.IO) {
                        DatabaseRepository.getInstance().superIslandMirrorFilterDao.upsert(
                            SuperIslandMirrorFilterEntity(packageName, enabled = true),
                        )
                    }
                    loadCustomPackages()
                }
            },
            title = "选择镜像过滤应用",
        )
    }
}

/**
 * 镜像过滤包名开关：图标按包名异步加载，标题色按是否已安装区分。
 *
 * @param packageName 包名。
 * @param viewModel 图标来源。
 * @param isInstalled 包是否已安装。
 * @param checked 开关状态。
 * @param onCheckedChange 开关回调。
 * @param endActions 行尾操作区，未提供时不渲染。
 */
@Composable
private fun MirrorPackageSwitch(
    packageName: String,
    viewModel: SuperIslandSettingsViewModel,
    isInstalled: Boolean,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    endActions: (@Composable RowScope.() -> Unit)? = null,
) {
    val colorScheme = MiuixTheme.colorScheme
    var iconBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(packageName) {
        if (iconBitmap == null) {
            viewModel.loadIcon(packageName) { iconBitmap = it }
        }
    }

    SwitchPreference(
        title = packageName,
        titleColor =
            BasicComponentDefaults.titleColor(
                color = if (isInstalled) colorScheme.primary else colorScheme.onSurface,
            ),
        checked = checked,
        onCheckedChange = onCheckedChange,
        startAction = {
            iconBitmap?.let {
                Image(
                    bitmap = it,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp).padding(end = 8.dp),
                )
            }
        },
        endActions = endActions ?: {},
    )
}
