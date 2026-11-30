package notifyrelay.shared.ui.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember

/**
 * 大页选中态：当前只记录选中的页下标，切换即时生效。
 *
 * 页内容按 [selectedPage] 直接渲染，滚动手势不再参与页切换。
 */
@Stable
class MainNavState {
    private val _selectedPage = mutableIntStateOf(0)

    /** 选中页下标的状态，供 Compose 订阅。 */
    val selectedPageState = _selectedPage

    /** 当前选中的页下标。 */
    val selectedPage: Int get() = _selectedPage.intValue

    /**
     * 切到指定页。
     *
     * @param target 目标页下标；越界或已是当前页时不动作
     */
    fun select(target: Int) {
        if (target == selectedPage) return
        _selectedPage.intValue = target
    }
}

/** 创建并记住 [MainNavState]。 */
@Composable
fun rememberMainNavState(): MainNavState = remember { MainNavState() }
