package com.xzyht.notifyrelay.core

import com.xzyht.notifyrelay.core.ffi.MiPlayPhase
import com.xzyht.notifyrelay.data.AppPreferences
import com.xzyht.notifyrelay.data.prefBoolean
import kotlinx.coroutines.delay

private const val RECEIVER_ENABLED_KEY = "miplay_receiver_enabled"

/** 读取接收端开关的持久化状态。 */
fun isMiPlayReceiverEnabled(): Boolean = AppPreferences.get(prefBoolean(RECEIVER_ENABLED_KEY), false)

/** 保存接收端开关的持久化状态。 */
fun setMiPlayReceiverEnabled(enabled: Boolean) {
    AppPreferences.set(prefBoolean(RECEIVER_ENABLED_KEY), enabled)
}

/** 等待核心就绪后按持久化开关恢复接收端；[start] 返回是否启动成功。 */
suspend fun restoreMiPlayReceiver(
    canStart: () -> Boolean,
    start: () -> Boolean,
) {
    if (!isMiPlayReceiverEnabled()) return
    repeat(60) {
        delay(200)
        if (!isMiPlayReceiverEnabled()) return
        if (!canStart()) return
        val snapshot = NativeCore.miplaySnapshot() ?: return@repeat
        if (snapshot.phase == MiPlayPhase.IDLE && start()) return
    }
}
