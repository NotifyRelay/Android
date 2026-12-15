package com.xzyht.notifyrelay.feature.notification.superisland.store

import kotlinx.coroutines.Job
import java.util.concurrent.ConcurrentHashMap

/** 超级岛按 sourceId 登记的自动撤回超时任务。 */
internal object ReplicaTimeoutRegistry {
    /** 按 sourceId 登记的超时任务；替换前先取消旧任务，清空时逐个取消。 */
    val timeoutJobs = ConcurrentHashMap<String, Job>()

    /** 取消并清空全部超时任务。 */
    fun clearAll() {
        timeoutJobs.values.forEach { it.cancel() }
        timeoutJobs.clear()
    }
}
