package com.xzyht.notifyrelay.data

import android.content.ContextWrapper
import androidx.room.Room
import com.xzyht.notifyrelay.data.database.AppDatabase

/**
 * Android 测试目标的内存库构造。
 *
 * Room 的 Android Builder 要求 Context；测试使用最小 ContextWrapper，
 * 不依赖 Android framework。
 */
actual fun createInMemoryAppDatabase(): AppDatabase =
    Room
        .inMemoryDatabaseBuilder(AppDatabaseTestContext, AppDatabase::class.java)
        .configureForTest()

private object AppDatabaseTestContext : ContextWrapper(null)
