package notifyrelay.shared.ui.screen

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import notifyrelay.shared.ui.common.AppPageLazyColumn
import notifyrelay.shared.ui.common.ScrollableTopAppBarPage
import notifyrelay.shared.ui.port.LocalScrcpySettingsPort
import notifyrelay.shared.ui.port.ScrcpySettingsPort

/**
 * scrcpy 配置页容器。
 *
 * 统一 TopAppBar 与配置端口取用；端口缺失时直接报错，避免页面静默读到默认值。
 *
 * @param title 页面标题
 * @param onBack 返回动作
 * @param content 页面正文，参数为配置端口
 */
@Composable
fun ScrcpySettingsHost(
    title: String,
    onBack: () -> Unit,
    content: @Composable (ScrcpySettingsPort) -> Unit,
) {
    val settingsPort = requireNotNull(LocalScrcpySettingsPort.current) { "LocalScrcpySettingsPort 未提供" }
    ScrollableTopAppBarPage(title = title, onBack = onBack) { content(settingsPort) }
}

/** 配置页正文的列表容器：无外层内边距、无顶栏联动。 */
@Composable
fun ScrcpySettingsList(content: LazyListScope.() -> Unit) {
    AppPageLazyColumn(contentPadding = PaddingValues(0.dp), scrollBehavior = null, content = content)
}
