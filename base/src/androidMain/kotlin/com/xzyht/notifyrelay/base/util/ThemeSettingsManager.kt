package com.xzyht.notifyrelay.base.util

import android.content.Context
import androidx.core.content.edit

object ThemeSettingsManager {
    private const val PREFS_NAME = "theme_settings"
    private const val KEY_THEME_BASE_INDEX = "theme_base_index"
    private const val KEY_GLASS_RENDER_ENABLED = "glass_render_enabled"

    const val THEME_FOLLOW_SYSTEM = 0
    const val THEME_LIGHT = 1
    const val THEME_DARK = 2

    private val listeners = mutableMapOf<Context, MutableSet<ThemeChangeListener>>()

    fun interface ThemeChangeListener {
        fun onThemeChanged(themeBaseIndex: Int)
    }

    fun getThemeBaseIndex(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_THEME_BASE_INDEX, THEME_FOLLOW_SYSTEM)
    }

    fun setThemeBaseIndex(
        context: Context,
        index: Int,
    ) {
        context
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putInt(KEY_THEME_BASE_INDEX, index.coerceIn(0, 2)) }
        notifyListeners(context)
    }

    /** 键不存在时返回关闭：玻璃渲染是显式开启项，不随首次安装自动生效。 */
    fun isGlassRenderEnabled(context: Context): Boolean = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_GLASS_RENDER_ENABLED, false)

    fun setGlassRenderEnabled(
        context: Context,
        enabled: Boolean,
    ) {
        context
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_GLASS_RENDER_ENABLED, enabled) }
    }

    fun addThemeChangeListener(
        context: Context,
        listener: ThemeChangeListener,
    ) {
        val contextListeners = listeners.getOrPut(context.applicationContext) { mutableSetOf() }
        contextListeners.add(listener)
    }

    fun removeThemeChangeListener(
        context: Context,
        listener: ThemeChangeListener,
    ) {
        listeners[context.applicationContext]?.remove(listener)
    }

    private fun notifyListeners(context: Context) {
        val appContext = context.applicationContext
        val themeBaseIndex = getThemeBaseIndex(appContext)
        listeners[appContext]?.forEach { listener ->
            listener.onThemeChanged(themeBaseIndex)
        }
    }
}
