package com.xzyht.notifyrelay.feature.notification.superisland.store

import android.content.Context
import android.view.View
import java.lang.ref.WeakReference

/**
 * 超级岛复刻使用的上下文引用。
 *
 * - 应用上下文：展示入口登记，关闭通知与通道切换时读取；
 * - 浮窗容器 View 的弱引用：由浮窗宿主登记与清空，关闭 Live Updates 通知时取浮窗 View 的 Context。
 */
internal object ReplicaWindowContext {
    private var appContextRef: Context? = null

    private var overlayViewRef: WeakReference<View>? = null

    fun setAppContext(context: Context?) {
        appContextRef = context?.applicationContext
    }

    fun getAppContext(): Context? = appContextRef

    fun setOverlayView(view: View?) {
        overlayViewRef = if (view != null) WeakReference(view) else null
    }

    /** 取浮窗容器 View 的 Context；未登记或 View 已被回收时为 null。 */
    fun getOverlayContext(): Context? = overlayViewRef?.get()?.context
}
