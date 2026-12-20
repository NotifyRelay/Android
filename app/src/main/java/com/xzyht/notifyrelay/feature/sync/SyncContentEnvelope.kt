package com.xzyht.notifyrelay.feature.sync

import android.content.Context
import com.xzyht.notifyrelay.base.util.PermissionHelper
import org.json.JSONObject

/**
 * 同步报文的公共全量内容信封。
 *
 * 写入 packageName、appName、title、text、time、isLocked 六个固定字段；
 * 其余业务字段由各构建器在 [build] 的 payload 块内补充。
 */
object SyncContentEnvelope {
    /**
     * 组装全量内容 JSON。
     *
     * @param context 用于判定设备锁屏状态。
     * @param packageName 应用包名。
     * @param appName 应用名；为空时用包名。
     * @param title 标题；为空时写空串。
     * @param text 正文；为空时写空串。
     * @param time 事件时间。
     * @param payload 额外字段写入块。
     * @returns 报文的 JSON 文本。
     */
    fun build(
        context: Context,
        packageName: String,
        appName: String?,
        title: String?,
        text: String?,
        time: Long,
        payload: JSONObject.() -> Unit,
    ): String =
        buildRaw(
            packageName = packageName,
            appName = appName,
            title = title,
            text = text,
            time = time,
            isLocked = PermissionHelper.isDeviceLocked(context),
            payload = payload,
        )

    /**
     * 组装全量内容 JSON，锁屏状态由调用方给出；为 null 时不写入 `isLocked`。
     *
     * @param packageName 应用包名。
     * @param appName 应用名；为空时用包名。
     * @param title 标题；为空时写空串。
     * @param text 正文；为空时写空串。
     * @param time 事件时间。
     * @param isLocked 设备锁屏状态；null 时不写入该字段。
     * @param payload 额外字段写入块。
     * @returns 报文的 JSON 文本。
     */
    fun buildRaw(
        packageName: String,
        appName: String?,
        title: String?,
        text: String?,
        time: Long,
        isLocked: Boolean?,
        payload: JSONObject.() -> Unit,
    ): String =
        JSONObject()
            .apply {
                put("packageName", packageName)
                put("appName", appName ?: packageName)
                put("title", title ?: "")
                put("text", text ?: "")
                put("time", time)
                isLocked?.let { put("isLocked", it) }
                payload()
            }.toString()
}

/**
 * 超级岛状态报文构造。
 *
 * 字段名与 Rust 合并引擎对齐，不可改名。`isLocked` 与 `pics` 只在需要完整状态时出现，
 * 结束标记报文不带这两项。
 *
 * @param superPkg 超级岛包名。
 * @param appName 应用名；为空时用包名。
 * @param title 标题。
 * @param text 正文。
 * @param paramV2Raw 原始 param_v2。
 * @param time 事件时间。
 * @param featureIdOverride 覆盖用的特征 id。
 * @param isLocked 设备是否锁屏；null 时不写入该字段。
 * @param pics 图片映射；null 时不写入该字段。
 * @returns 报文的 JSON 文本。
 */
internal fun buildSuperIslandStatePayload(
    superPkg: String,
    appName: String?,
    title: String?,
    text: String?,
    paramV2Raw: String?,
    time: Long,
    featureIdOverride: String?,
    isLocked: Boolean? = null,
    pics: Map<String, String>? = null,
): String =
    SyncContentEnvelope.buildRaw(
        packageName = superPkg,
        appName = appName,
        title = title,
        text = text,
        time = time,
        isLocked = isLocked,
    ) {
        put("param_v2_raw", paramV2Raw ?: "")
        put("featureIdOverride", featureIdOverride ?: "")
        pics?.let { put("pics", JSONObject(it)) }
    }
