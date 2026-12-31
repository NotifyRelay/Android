package com.xzyht.notifyrelay.data

import com.xzyht.notifyrelay.data.database.AppDatabase

/** 各测试目标的内存库构造入口；实现位于各平台测试源集。 */
expect fun createInMemoryAppDatabase(): AppDatabase
