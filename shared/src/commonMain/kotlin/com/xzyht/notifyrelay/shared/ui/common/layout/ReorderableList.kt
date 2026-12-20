package com.xzyht.notifyrelay.shared.ui.common.layout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.xzyht.notifyrelay.shared.ui.common.runtime.AppHaptics
import com.xzyht.notifyrelay.shared.ui.common.runtime.rememberAppHaptics
import com.xzyht.notifyrelay.shared.ui.common.theme.UiSpacing
import sh.calvin.reorderable.ReorderableColumn
import sh.calvin.reorderable.ReorderableListItemScope
import sh.calvin.reorderable.ReorderableRow
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Sort1
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 可拖拽排序的卡片列表。
 *
 * 条目由调用方给出，排序结果经 [onSettle] 回报；可选复选框经 [onCheckboxChange] 回报勾选变化。
 * 拖动只从手柄开始，避免与条目内的点击、滚动冲突。
 *
 * @param itemsProvider 当前条目
 * @param orientation 排列方向
 * @param onSettle 拖拽结束后报告起止下标
 * @param modifier 列表修饰符
 * @param showCheckbox 是否显示复选框
 * @param onCheckboxChange 复选框变化回调，参数为条目 id 与新勾选状态
 */
class ReorderableList(
    private val itemsProvider: () -> List<Item>,
    private val orientation: Orientation = Orientation.Column,
    private val onSettle: (fromIndex: Int, toIndex: Int) -> Unit = { _, _ -> },
    private val modifier: Modifier = Modifier,
    private val showCheckbox: Boolean = false,
    private val onCheckboxChange: ((String, Boolean) -> Unit)? = null,
) {
    /** 排列方向。 */
    enum class Orientation {
        /** 纵向。 */
        Column,

        /** 横向。 */
        Row,
    }

    /** 列表条目。 */
    data class Item(
        val id: String,
        val icon: ImageVector? = null,
        val title: String,
        val subtitle: String,
        val checked: Boolean = true,
        val checkboxEnabled: Boolean = true,
    )

    @Composable
    operator fun invoke() {
        val haptics = rememberAppHaptics()
        val items = itemsProvider()
        when (orientation) {
            Orientation.Column ->
                ReorderableColumn(
                    list = items,
                    modifier = modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(UiSpacing.Small),
                    onSettle = onSettle,
                    onMove = haptics.segmentTick,
                ) { _, item, _ ->
                    key(item.id) {
                        ReorderableItem { RowCard(item, haptics) }
                    }
                }

            Orientation.Row ->
                ReorderableRow(
                    list = items,
                    modifier = modifier.fillMaxHeight(),
                    horizontalArrangement = Arrangement.spacedBy(UiSpacing.Small),
                    onSettle = onSettle,
                    onMove = haptics.segmentTick,
                ) { _, item, _ ->
                    key(item.id) {
                        ReorderableItem { ColumnCard(item, haptics) }
                    }
                }
        }
    }

    /** 纵向条目的卡片：标签在左、控件在右。 */
    @Composable
    private fun ReorderableListItemScope.RowCard(
        item: Item,
        haptics: AppHaptics,
    ) {
        val handle =
            Modifier.draggableHandle(
                onDragStarted = { haptics.longPress() },
                onDragStopped = { haptics.confirm() },
            )
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = UiSpacing.CardTitle, vertical = UiSpacing.FieldLabelBottom),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    item.icon?.let {
                        Icon(it, contentDescription = item.title)
                        Spacer(Modifier.padding(horizontal = UiSpacing.Small))
                    }
                    Column { ItemText(item) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CheckboxSlot(item)
                    DragHandle(handle)
                }
            }
        }
    }

    /** 横向条目的卡片：控件在上、标签在下。 */
    @Composable
    private fun ReorderableListItemScope.ColumnCard(
        item: Item,
        haptics: AppHaptics,
    ) {
        val handle =
            Modifier.draggableHandle(
                onDragStarted = { haptics.longPress() },
                onDragStopped = { haptics.confirm() },
            )
        Card(modifier = Modifier.fillMaxHeight()) {
            Column(
                modifier =
                    Modifier.padding(horizontal = UiSpacing.CardTitle, vertical = UiSpacing.FieldLabelBottom),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CheckboxSlot(item)
                    DragHandle(handle)
                }
                Spacer(Modifier.padding(UiSpacing.CardContent))
                ItemText(item)
            }
        }
    }

    /** 标题与副标题。 */
    @Composable
    private fun ItemText(item: Item) {
        Text(
            text = item.title,
            color = MiuixTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
        )
        if (item.subtitle.isNotBlank()) {
            Text(
                text = item.subtitle,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 13.sp,
            )
        }
    }

    /** 复选框；未启用时不留空位。 */
    @Composable
    private fun CheckboxSlot(item: Item) {
        if (!showCheckbox) return
        Checkbox(
            state = if (item.checked) ToggleableState.On else ToggleableState.Off,
            onClick = { onCheckboxChange?.invoke(item.id, !item.checked) },
            enabled = item.checkboxEnabled,
        )
        Spacer(Modifier.padding(horizontal = UiSpacing.Small))
    }

    /** 拖拽手柄；[handle] 由条目作用域构造。 */
    @Composable
    private fun DragHandle(handle: Modifier) {
        IconButton(onClick = {}, modifier = handle) {
            Symbol(
                symbol = MiuixIcons.Symbol.Sort1,
                contentDescription = "拖动排序",
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}
