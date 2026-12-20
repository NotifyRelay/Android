package com.xzyht.notifyrelay.desktop.platform

import com.xzyht.notifyrelay.desktop.platform.file.progressOf
import com.xzyht.notifyrelay.desktop.platform.file.shouldFallbackToSnackbar
import com.xzyht.notifyrelay.shared.platform.port.file.ShareKind
import com.xzyht.notifyrelay.shared.platform.port.file.TransferItem
import com.xzyht.notifyrelay.shared.platform.port.file.TransferState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 文件传输通知的进度用例。 */
class DesktopFileTransferNotificationTest {
    /** 构造一条传输项：只覆盖进度用到的字段。 */
    private fun item(
        state: TransferState,
        done: Long,
        total: Long,
    ): TransferItem =
        TransferItem(
            xid = 1u,
            peerName = "手机",
            kind = ShareKind.FILE,
            fileName = "a.txt",
            done = done,
            total = total,
            state = state,
            errorCode = null,
            path = null,
        )

    @Test
    fun 完成通知进度为满() {
        val (progress, indeterminate, _) = progressOf(item(TransferState.COMPLETED, 4096, 4096))
        assertEquals(1.0, progress)
        assertFalse(indeterminate)
    }

    @Test
    fun 进行中按比例给出进度() {
        val (progress, indeterminate, _) = progressOf(item(TransferState.RUNNING, 2048, 4096))
        assertEquals(0.5, progress)
        assertFalse(indeterminate)
    }

    @Test
    fun 等待确认为不确定进度() {
        val (progress, indeterminate, _) = progressOf(item(TransferState.PENDING, 0, 0))
        assertNull(progress)
        assertTrue(indeterminate)
    }

    @Test
    fun 失败按已传比例显示进度() {
        val (progress, _, _) = progressOf(item(TransferState.FAILED, 1024, 4096))
        assertEquals(0.25, progress)
    }

    @Test
    fun 逐包进度不回落提示() {
        assertFalse(shouldFallbackToSnackbar(TransferState.RUNNING))
    }

    @Test
    fun 状态切换回落提示() {
        assertTrue(shouldFallbackToSnackbar(TransferState.PENDING))
        assertTrue(shouldFallbackToSnackbar(TransferState.COMPLETED))
        assertTrue(shouldFallbackToSnackbar(TransferState.FAILED))
    }
}
