package com.xzyht.notifyrelay.feature.share

import com.xzyht.notifyrelay.port.file.AndroidFileSharePort

/**
 * 文件通道端口的进程级持有者。
 *
 * 剪贴板链路（无 Compose 上下文）需要同一实例；端口由应用入口创建后登记于此。
 */
object FileSharePortHolder {
    @Volatile
    var port: AndroidFileSharePort? = null
        private set

    /** 登记端口实例。 */
    fun install(port: AndroidFileSharePort) {
        this.port = port
    }
}
