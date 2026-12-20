package com.xzyht.notifyrelay.shared.ui.pages.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf

/**
 * 页签行左侧的内容槽位。
 *
 * 宿主在此注入与页签同行的控件；页签行据此让出左侧宽度。
 */
val LocalTabRowLeading = compositionLocalOf<(@Composable () -> Unit)?> { null }
