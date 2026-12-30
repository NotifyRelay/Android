package com.xzyht.notifyrelay.base.log

import android.content.Context
import java.io.File

/** 安装日志文件通道。应在应用启动最早阶段调用一次。 */
fun installLoggerFileSink(context: Context) {
    val base = context.getExternalFilesDir(null) ?: context.filesDir
    LogFileStore.install(File(base, "logs").absolutePath)
}
