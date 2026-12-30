package com.xzyht.notifyrelay.base.log

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 日志分片命名：覆盖 Kermit 滚动名、主分片与旧版 FileHandler 命名，排除非分片文件。 */
class LogShardNameTest {
    @Test
    fun acceptsCurrentAndLegacyShardNames() {
        assertTrue(isLogShardName("app.log"))
        assertTrue(isLogShardName("app-1.log"))
        assertTrue(isLogShardName("app-12.log"))
        assertTrue(isLogShardName("app.log.0"))
        assertTrue(isLogShardName("app.log.7"))
    }

    @Test
    fun rejectsUnrelatedFiles() {
        assertFalse(isLogShardName("app.log.lck"))
        assertFalse(isLogShardName("app.log.bak"))
        assertFalse(isLogShardName("app-1.log.tmp"))
        assertFalse(isLogShardName("other.log"))
        assertFalse(isLogShardName("app.log-1.log"))
    }
}
