package com.xzyht.notifyrelay.feature.notification.superisland.replica

/**
 * 一条待展示的复刻内容：浮窗、列表、系统通知三个通道与点击切换共用的入参。
 *
 * 内容字段在四个入口各自展开会随实现漂移，收在此类型后新增一项只改一处。渲染所需的已解析
 * 数据由展示管线产出，不在本类型内。
 *
 * @property sourceId 来源标识，同一来源的刷新复用同一条展示
 * @property title 标题
 * @property text 正文
 * @property paramV2Raw 超级岛参数原文
 * @property picMap 图片键到图片原文的映射
 * @property appName 来源应用名
 * @property isLocked 是否锁定为收起态
 */
class ReplicaDisplayContent(
    val sourceId: String,
    val title: String?,
    val text: String?,
    val paramV2Raw: String? = null,
    val picMap: Map<String, String>? = null,
    val appName: String? = null,
    val isLocked: Boolean = false,
)
