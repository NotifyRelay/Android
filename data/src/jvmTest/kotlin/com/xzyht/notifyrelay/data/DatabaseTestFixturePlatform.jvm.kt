package com.xzyht.notifyrelay.data

import androidx.room.Room
import com.xzyht.notifyrelay.data.database.AppDatabase

/** JVM 测试目标的内存库构造：无参 Room builder。 */
actual fun createInMemoryAppDatabase(): AppDatabase =
    Room
        .inMemoryDatabaseBuilder<AppDatabase>()
        .configureForTest()
