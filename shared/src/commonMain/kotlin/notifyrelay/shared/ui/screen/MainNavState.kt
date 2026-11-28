package notifyrelay.shared.ui.screen

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.utils.springAnimateToPage

/**
 * 大页导航状态：底栏选中态独立于 Pager，点击时立即更新以让底栏动画与切页同步开始。
 *
 * 程序化切页期间以 isNavigating 屏蔽 Pager 的 currentPage 反向同步，避免底栏先回退再归位。
 */
@Stable
class MainNavState(
    private val pagerState: PagerState,
    private val coroutineScope: CoroutineScope,
) {
    private val _selectedPage = mutableIntStateOf(pagerState.currentPage)
    val selectedPageState = _selectedPage
    val selectedPage: Int get() = _selectedPage.intValue

    private var isNavigating = false
    private var navJob: Job? = null

    fun animateToPage(target: Int) {
        if (target == selectedPage) return
        navJob?.cancel()
        _selectedPage.intValue = target
        isNavigating = true
        navJob =
            coroutineScope.launch {
                val myJob = currentCoroutineContext()[Job]
                try {
                    pagerState.springAnimateToPage(target)
                } finally {
                    if (navJob == myJob) {
                        isNavigating = false
                        if (pagerState.currentPage != target) {
                            _selectedPage.intValue = pagerState.currentPage
                        }
                    }
                }
            }
    }

    fun syncPage() {
        if (!isNavigating && selectedPage != pagerState.currentPage) {
            _selectedPage.intValue = pagerState.currentPage
        }
    }
}

/** 创建并记住 [MainNavState]。 */
@Composable
fun rememberMainNavState(
    pagerState: PagerState,
    coroutineScope: CoroutineScope = rememberCoroutineScope(),
): MainNavState = remember(pagerState, coroutineScope) { MainNavState(pagerState, coroutineScope) }
