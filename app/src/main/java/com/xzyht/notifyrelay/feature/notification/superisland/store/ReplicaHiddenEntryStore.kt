package com.xzyht.notifyrelay.feature.notification.superisland.store

import com.xzyht.notifyrelay.feature.notification.superisland.floating.FloatingEntry
import java.util.concurrent.ConcurrentHashMap

/** 用户隐藏后待恢复的浮窗条目快照（sourceId → 条目）；由浮窗控制器写入，来源生命周期清空。 */
internal object ReplicaHiddenEntryStore {
    /** 隐藏条目存储；隐藏时写入快照，恢复或清空时移除。 */
    val hiddenEntries = ConcurrentHashMap<String, FloatingEntry>()
}
