package com.xzyht.notifyrelay.base.util.json

import kotlinx.serialization.json.Json

/**
 * 跨模块共用的 JSON 解析配置。
 *
 * 各模块解析对端报文与本地持久化内容时都要求「忽略不认识的字段」：报文与配置项随版本增删，
 * 严格模式会让旧版本读新写入的键直接失败。实例不可变、可并发复用，故在这里共用一份，
 * 各模块不必各建一个同名配置。
 */
val appJson: Json = Json { ignoreUnknownKeys = true }

/**
 * 带默认值输出的 JSON 配置，用于「配置对象整体持久化」。
 *
 * 与 [appJson] 的差别是把默认值也写出来、且不写显式 null：配置需要在无默认值的旧版本上
 * 仍能读出全部字段，缺失键会让默认值静默生效，看起来像设置没保存。
 */
val appConfigJson: Json =
    Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }
