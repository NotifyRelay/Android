package com.xzyht.notifyrelay.shared.ui.pages.remoteapps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.domain.feature.appslist.model.LocalAppInfo
import com.xzyht.notifyrelay.domain.feature.appslist.model.RemoteAppInfo
import com.xzyht.notifyrelay.shared.feature.appslist.viewmodel.RemoteAppsViewModel
import com.xzyht.notifyrelay.shared.ui.common.glass.AppDialog
import com.xzyht.notifyrelay.shared.ui.common.glass.AppDialogButton
import top.yukonga.miuix.kmp.theme.LocalDismissState

/**
 * 上下文菜单宿主：把 [RemoteAppsPageState.showMenuForApp] 持有的擦除类型应用对象
 * 按三类 `when` 分支下转型后交给 [AppContextMenu]。
 */
@Composable
fun RemoteAppsMenuHost(
    showMenuForApp: Any?,
    remoteViewModel: RemoteAppsViewModel,
    onDismiss: () -> Unit,
) {
    showMenuForApp?.let { app ->
        AppContextMenu(
            appName =
                when (app) {
                    is RemoteAppInfo -> app.appName
                    is LocalAppInfo -> app.appName
                    else -> ""
                },
            packageName =
                when (app) {
                    is RemoteAppInfo -> app.packageName
                    is LocalAppInfo -> app.packageName
                    else -> ""
                },
            isPinned =
                when (app) {
                    is RemoteAppInfo -> app.isPinned
                    else -> false
                },
            showPinButton = app is RemoteAppInfo,
            onDismiss = onDismiss,
            onPin =
                if (app is RemoteAppInfo) {
                    { remoteViewModel.pinApp(app.packageName) }
                } else {
                    null
                },
            onUnpin =
                if (app is RemoteAppInfo) {
                    { remoteViewModel.unpinApp(app.packageName) }
                } else {
                    null
                },
        )
    }
}

@Composable
fun AppContextMenu(
    appName: String,
    packageName: String,
    isPinned: Boolean,
    showPinButton: Boolean,
    onDismiss: () -> Unit,
    onPin: (() -> Unit)?,
    onUnpin: (() -> Unit)?,
) {
    val dismiss = LocalDismissState.current

    AppDialog(
        title = appName,
        summary = packageName,
        show = true,
        onDismissRequest = onDismiss,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            AppDialogButton(
                text = "关闭",
                onClick = { dismiss?.invoke() },
            )
            if (showPinButton && onPin != null && onUnpin != null) {
                Spacer(modifier = Modifier.width(8.dp))
                AppDialogButton(
                    text = if (isPinned) "取消置顶" else "置顶",
                    primary = true,
                    onClick = {
                        if (isPinned) onUnpin() else onPin()
                        dismiss?.invoke()
                    },
                )
            }
        }
    }
}
