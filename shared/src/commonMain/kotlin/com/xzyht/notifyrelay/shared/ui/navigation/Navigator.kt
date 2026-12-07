package com.xzyht.notifyrelay.shared.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import top.yukonga.miuix.kmp.nav.core.NavBackStack
import top.yukonga.miuix.kmp.nav.core.NavController
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.navBackStackOf

/** 返回栈的持久化编码，与 miuix-nav 的 NavBackStack Saver 口径一致（kotlinx.serialization JSON）。 */
private val navigatorJson = Json { ignoreUnknownKeys = true }

/** `Route` 是工程内唯一的 `NavKey` 实现。 */
private val routeListSerializer = ListSerializer(Route.serializer())

/** 根路由：恢复出空返回栈时回落到它，[Navigator] 的初始栈也取它。 */
val RootRoute: Route = Route.Main

/**
 * 导航器：返回栈与返回动作的唯一入口。
 *
 * 入栈一律经 [push]：同值 key 重复入栈会被 miuix-nav 在 reconcile 时拒绝（两个条目抢同一份
 * contentKey 的 rememberSaveable 槽位），双击导航按钮即会命中，因此按「已在栈内则忽略」收敛。
 * 出栈交给 [NavController]，它自身保证保留根项，空返回栈不会出现——空栈会让 NavDisplay 抛
 * IllegalArgumentException。
 */
class Navigator(
    initialKey: NavKey = RootRoute,
) {
    val backStack: NavBackStack = navBackStackOf(initialKey)

    private val controller = NavController(backStack)

    /**
     * 压入路由。
     *
     * @param key 目标路由；已在栈内时本次调用不生效。
     */
    fun push(key: NavKey) {
        if (key in backStack) return
        controller.push(key)
    }

    /**
     * 用目标路由替换栈顶。
     *
     * @param key 新栈顶；栈为空时压入，与栈顶同值时忽略。
     */
    fun replace(key: NavKey) {
        if (backStack.lastOrNull() == key) return
        controller.replace(key)
    }

    /** 弹出栈顶；栈内只剩根路由时不动作。 */
    fun pop() {
        controller.pop()
    }

    /**
     * 弹出直到栈顶满足条件，始终保留根路由。
     *
     * @param predicate 终止条件，对栈顶求值。
     */
    fun popUntil(predicate: (NavKey) -> Boolean) {
        controller.popUntil(predicate)
    }

    /** 当前栈顶路由。 */
    fun current(): NavKey? = backStack.lastOrNull()

    /** 返回栈深度；1 表示停在根路由。 */
    fun backStackSize(): Int = backStack.size

    companion object {
        /**
         * 返回栈的保存与恢复。
         *
         * 栈内的 [Route] 按原顺序编为 JSON；恢复出空列表时回落到 [RootRoute]，避免带出空返回栈。
         */
        val Saver: Saver<Navigator, String> =
            Saver(
                save = { navigator -> navigatorJson.encodeToString(routeListSerializer, navigator.backStack.filterIsInstance<Route>()) },
                restore = { encoded ->
                    val savedList = navigatorJson.decodeFromString(routeListSerializer, encoded)
                    if (savedList.isEmpty()) {
                        Navigator(RootRoute)
                    } else {
                        Navigator(savedList.first()).also { navigator ->
                            navigator.backStack.clear()
                            navigator.backStack.addAll(savedList)
                        }
                    }
                },
            )
    }
}

/**
 * 记住导航器实例，并随宿主保存与恢复返回栈。
 *
 * @param startRoute 首次组合时的根路由；恢复时以保存的返回栈为准。
 */
@Composable
fun rememberNavigator(startRoute: NavKey = RootRoute): Navigator =
    rememberSaveable(startRoute, saver = Navigator.Saver) {
        Navigator(startRoute)
    }

/** 本地导航器提供者。 */
val LocalNavigator =
    staticCompositionLocalOf<Navigator> {
        error("LocalNavigator not provided")
    }
