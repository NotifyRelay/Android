package com.xzyht.notifyrelay.feature.notification.superisland.replica

import android.content.Context
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.core.net.toUri
import com.xzyht.notifyrelay.base.util.IntentUtils
import com.xzyht.notifyrelay.domain.feature.notification.superisland.replica.runReplicaCatching
import com.xzyht.notifyrelay.feature.notification.superisland.floating.FloatingComposeContainer
import com.xzyht.notifyrelay.feature.notification.superisland.floating.FloatingWindowLifecycleOwner
import com.xzyht.notifyrelay.feature.notification.superisland.floating.FloatingWindowManager
import com.xzyht.notifyrelay.feature.notification.superisland.store.ReplicaWindowContext
import java.lang.ref.WeakReference

/**
 * 浮窗 overlay 窗口宿主。
 *
 * 持有窗口 View、[WindowManager] 与布局参数的弱引用，负责悬浮窗权限检查/请求、
 * Compose 容器的创建与移除、生命周期所有者登记，以及向 [ReplicaWindowContext] 提供浮窗 View 的 Context。
 * 权限缺失时请求权限并放弃本次展示；窗口添加失败时不登记新引用。
 */
internal class FloatingOverlayHost(
    private val floatingWindowManager: FloatingWindowManager,
    private val onEntryClick: (String) -> Unit,
) {
    private var overlayLifecycleOwner: FloatingWindowLifecycleOwner? = null

    private var overlayView: WeakReference<View>? = null
    private var overlayLayoutParams: WindowManager.LayoutParams? = null
    private var windowManager: WeakReference<WindowManager>? = null

    /** 当前浮窗容器的 Context；容器未显示或已被回收时为 null。 */
    val overlayContext: Context? get() = overlayView?.get()?.context

    fun requestOverlayPermission(context: Context) {
        runReplicaCatching(TAG, "请求悬浮窗权限") {
            val intent = IntentUtils.createImplicitIntent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
            intent.data = "package:${context.packageName}".toUri()
            IntentUtils.startActivity(context, intent, true)
        }
    }

    /**
     * 在展示管线读取图片前备好生命周期所有者。
     *
     * 构造为同步纯内存操作；若改为挂起或触碰来源存储，需同时调整展示管线中的调用位置。
     */
    fun ensureLifecycleOwner() {
        if (overlayLifecycleOwner == null) {
            overlayLifecycleOwner = FloatingWindowLifecycleOwner()
        }
    }

    /** 移除浮窗容器；存在有效 View 与布局时移除窗口并通知生命周期隐藏，最后清空登记引用。 */
    fun removeOverlayContainer() {
        runReplicaCatching(TAG, "移除浮窗容器") {
            val view = overlayView?.get()
            val wm = windowManager?.get()
            val lp = overlayLayoutParams

            if (view != null && wm != null && lp != null) {
                wm.removeView(view)

                overlayView = null
                overlayLayoutParams = null
                windowManager = null

                overlayLifecycleOwner?.let {
                    try {
                        it.onHide()
                    } catch (_: Exception) {
                    }
                }
            }
        }
        overlayView = null
        overlayLayoutParams = null
        windowManager = null
        ReplicaWindowContext.setOverlayView(null)
    }

    /** 浮窗容器尚未登记或已失效时创建并添加新的 Compose 容器；添加成功后才登记引用。 */
    fun addOrUpdateEntry(context: Context) {
        runReplicaCatching(TAG, "addOrUpdateEntry") {
            if (overlayView?.get() == null || windowManager?.get() == null || overlayLayoutParams == null) {
                runReplicaCatching(TAG, "创建浮窗容器") {
                    val appCtx = context.applicationContext
                    val wm =
                        appCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                            ?: return@runReplicaCatching

                    val lifecycleOwner =
                        overlayLifecycleOwner ?: FloatingWindowLifecycleOwner().also {
                            overlayLifecycleOwner = it
                        }
                    try {
                        lifecycleOwner.onShow()
                    } catch (_: Exception) {
                    }

                    val density = context.resources.displayMetrics.density
                    val layoutParams =
                        WindowManager
                            .LayoutParams(
                                (FIXED_WIDTH_DP * density).toInt(),
                                WindowManager.LayoutParams.WRAP_CONTENT,
                                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                                PixelFormat.TRANSLUCENT,
                            ).apply {
                                gravity = Gravity.START or Gravity.TOP
                                x = ((context.resources.displayMetrics.widthPixels - (FIXED_WIDTH_DP * density).toInt()) / 2).coerceAtLeast(0)
                                y = 100
                            }

                    val composeContainer =
                        FloatingComposeContainer(context).apply {
                            val padding = (12 * density).toInt()
                            setPadding(padding, padding, padding, padding)
                            this.floatingWindowManager = this@FloatingOverlayHost.floatingWindowManager
                            this.lifecycleOwner = lifecycleOwner
                            this.windowManager = wm
                            this.windowLayoutParams = layoutParams
                            this.onEntryClick = { entryKey -> onEntryClick(entryKey) }
                            this.onContainerDragging = { }
                        }

                    var added = false
                    runReplicaCatching(TAG, "addView") {
                        wm.addView(composeContainer, layoutParams)
                        added = true
                    }
                    if (added) {
                        overlayView = WeakReference(composeContainer)
                        overlayLayoutParams = layoutParams
                        windowManager = WeakReference(wm)
                        ReplicaWindowContext.setOverlayView(composeContainer)
                    }
                }
            }
        }
    }

    companion object {
        const val TAG = "超级岛浮窗管理"
        private const val FIXED_WIDTH_DP = 320
    }
}
