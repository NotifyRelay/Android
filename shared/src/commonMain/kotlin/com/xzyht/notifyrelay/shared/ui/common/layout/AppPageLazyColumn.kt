package com.xzyht.notifyrelay.shared.ui.common.layout

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import com.xzyht.notifyrelay.shared.ui.common.theme.UiSpacing
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.utils.overScrollVertical

/**
 * 页面级惰性列表。
 *
 * 统一页面内边距、条目间距、点击清焦点与 Miuix 越界回弹；外层容器传入的
 * [contentPadding]（Scaffold 的顶栏、底栏内边距）叠加在列表外侧。
 *
 * @param contentPadding 外层容器内边距
 * @param scrollBehavior 顶栏滚动联动；null 表示不联动
 * @param modifier 列表修饰符
 * @param state 列表滚动状态
 * @param itemSpacing 条目间距
 * @param horizontalPadding 列表左右内边距
 * @param verticalPadding 列表上下内边距
 * @param clearFocusOnTap 点击列表时是否收起输入法
 * @param content 条目内容
 */
@Composable
fun AppPageLazyColumn(
    contentPadding: PaddingValues,
    scrollBehavior: ScrollBehavior?,
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    itemSpacing: Dp = UiSpacing.PageItem,
    horizontalPadding: Dp = UiSpacing.PageHorizontal,
    verticalPadding: Dp = UiSpacing.PageVertical,
    clearFocusOnTap: Boolean = true,
    content: LazyListScope.() -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val focusClearModifier =
        if (clearFocusOnTap) {
            Modifier.pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) }
        } else {
            Modifier
        }
    val nestedScrollModifier =
        if (scrollBehavior != null) {
            Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
        } else {
            Modifier
        }

    // 顶栏高度进 contentPadding 而不是外侧 padding：外侧 padding 会把条目裁在顶栏下方，
    // 列表再也滚不进顶栏背后，玻璃顶栏只能采到页面底色。
    val topBarInset = topAppBarScrollInset()
    val layoutDirection = LocalLayoutDirection.current
    val startInset = contentPadding.calculateStartPadding(layoutDirection) + horizontalPadding
    val endInset = contentPadding.calculateEndPadding(layoutDirection) + horizontalPadding
    val topInset = contentPadding.calculateTopPadding() + verticalPadding + topBarInset
    val bottomInset = contentPadding.calculateBottomPadding() + verticalPadding
    AppCenteredWidth {
        LazyColumn(
            modifier =
                modifier
                    .fillMaxSize()
                    .then(focusClearModifier)
                    .overScrollVertical()
                    .then(nestedScrollModifier),
            state = state,
            contentPadding = PaddingValues(start = startInset, top = topInset, end = endInset, bottom = bottomInset),
            verticalArrangement = Arrangement.spacedBy(itemSpacing),
            content = content,
        )
    }
}
