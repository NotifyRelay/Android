package com.xzyht.notifyrelay.core.device.appsync

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.coroutineContext

/**
 * 应用同步管理器的后台作用域与在途任务登记。
 *
 * 两个同步管理器共用同一套后台调度与按设备跟踪任务的能力；
 * [launchTracked] 在协程内部登记自身 Job，完成时从所属设备的任务表移除。
 */
internal class DeviceSyncScope {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 按设备 uuid 跟踪的在途同步任务；设备被移除时按 uuid 取消。 */
    private val deviceJobs = mutableMapOf<String, MutableList<Job>>()
    private val jobsLock = Mutex()

    /** 在后台作用域启动协程。 */
    fun launch(block: suspend CoroutineScope.() -> Unit): Job = scope.launch(block = block)

    /** 在后台作用域启动并按 [deviceUuid] 登记当前协程的 Job。 */
    fun launchTracked(
        deviceUuid: String,
        block: suspend CoroutineScope.() -> Unit,
    ): Job =
        scope.launch {
            trackCurrentJob(deviceUuid)
            block()
        }

    /** 在协程内部登记自身 Job，完成时移除。 */
    private suspend fun trackCurrentJob(deviceUuid: String) {
        val job = coroutineContext[Job] ?: return
        jobsLock.withLock {
            deviceJobs.getOrPut(deviceUuid) { mutableListOf() }.add(job)
        }
        job.invokeOnCompletion {
            scope.launch {
                jobsLock.withLock {
                    val set = deviceJobs[deviceUuid] ?: return@withLock
                    set.remove(job)
                    if (set.isEmpty()) deviceJobs.remove(deviceUuid)
                }
            }
        }
    }
}
