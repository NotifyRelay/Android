package com.xzyht.notifyrelay.desktop.platform.file

import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.DragData
import androidx.compose.ui.draganddrop.dragData
import com.xzyht.notifyrelay.base.log.Logger

/**
 * 窗口级文件拖放接收器。
 *
 * 只处理文件列表：拖入窗口即交给 [onFiles]；其他形态的拖放不接受。
 * 用 `fillMaxSize` 覆盖整个内容区，因此内部任何控件之上都能接收。
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DesktopFileDropArea(
    onFiles: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val target =
        remember(onFiles) {
            object : DragAndDropTarget {
                override fun onDrop(event: DragAndDropEvent): Boolean {
                    val paths = filePathsOf(event) ?: return false
                    Logger.i("DesktopDrop", "拖入 " + paths.size + " 个文件")
                    onFiles(paths)
                    return true
                }
            }
        }
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .dragAndDropTarget(
                    shouldStartDragAndDrop = { event -> filePathsOf(event) != null },
                    target = target,
                ),
    ) {
        content()
    }
}

/** 取出拖放事件里的文件路径；不是文件列表时返回 null。 */
@OptIn(ExperimentalComposeUiApi::class)
private fun filePathsOf(event: DragAndDropEvent): List<String>? {
    val data = event.dragData()
    val files = data as? DragData.FilesList ?: return null
    val paths = runCatching { files.readFiles() }.getOrNull() ?: return null
    return paths.takeIf { it.isNotEmpty() }
}
