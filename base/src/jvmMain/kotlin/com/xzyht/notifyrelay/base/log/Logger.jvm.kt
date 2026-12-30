package com.xzyht.notifyrelay.base.log

/** 安装日志文件通道。应在应用启动最早阶段调用一次。 */
fun installLoggerFileSink(directory: String) {
    LogFileStore.install(directory)
}
