package com.xzyht.notifyrelay.shared.ui.pages.scrcpy

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.VirtualButtonAction
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.VirtualButtonItem
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.VirtualButtonLayout
import com.xzyht.notifyrelay.shared.ui.common.layout.AppPageLazyColumn
import com.xzyht.notifyrelay.shared.ui.common.layout.ReorderableList
import com.xzyht.notifyrelay.shared.ui.common.theme.UiSpacing
import com.xzyht.notifyrelay.shared.ui.navigation.LocalNavigator
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.GlobalSelectedDeviceHolder
import com.xzyht.notifyrelay.shared.ui.pages.settings.ScrcpySettingsHost

/**
 * 虚拟按钮排序页。
 *
 * 拖动决定按钮顺序，勾选决定按钮是否直接展示在外；每次变化立即写回当前设备的配置。
 */
@Composable
fun ScrcpyVirtualButtonOrderPage() {
    val navigator = LocalNavigator.current
    ScrcpySettingsHost(title = "虚拟按钮排序", onBack = { navigator.pop() }) { settingsPort ->
        val selectedDevice by GlobalSelectedDeviceHolder.current()
        val deviceUuid = selectedDevice?.uuid
        val layout = remember(deviceUuid, settingsPort) { settingsPort.load(deviceUuid).virtualButtonsLayout }
        var buttonItems by remember(layout) { mutableStateOf(VirtualButtonLayout.parse(layout)) }

        fun emit(items: List<VirtualButtonItem>) {
            buttonItems = items
            val current = settingsPort.load(deviceUuid)
            settingsPort.save(deviceUuid, current.copy(virtualButtonsLayout = VirtualButtonLayout.encode(items)))
        }

        AppPageLazyColumn(contentPadding = PaddingValues(0.dp), scrollBehavior = null) {
            item {
                ReorderableList(
                    itemsProvider = {
                        buttonItems.map { item ->
                            val action = item.action
                            ReorderableList.Item(
                                id = action.id,
                                icon = virtualButtonIcon(action),
                                title = if (action.keycode == null) action.title else action.title + " (" + action.keycode + ")",
                                subtitle = if (item.showOutside) "显示在外部" else "显示在更多菜单内",
                                checked = item.showOutside,
                                checkboxEnabled = action != VirtualButtonAction.MORE,
                            )
                        }
                    },
                    orientation = ReorderableList.Orientation.Column,
                    onSettle = { fromIndex, toIndex ->
                        emit(buttonItems.toMutableList().apply { add(toIndex, removeAt(fromIndex)) })
                    },
                    showCheckbox = true,
                    onCheckboxChange = { id, checked ->
                        emit(buttonItems.map { if (it.action.id == id) it.copy(showOutside = checked) else it })
                    },
                )()
            }

            item { Spacer(Modifier.height(UiSpacing.BottomContent)) }
        }
    }
}
