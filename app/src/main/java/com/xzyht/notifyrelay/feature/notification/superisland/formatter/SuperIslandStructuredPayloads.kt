package com.xzyht.notifyrelay.feature.notification.superisland.formatter

import android.content.Context
import android.os.Bundle
import androidx.core.app.NotificationCompat
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.superislandui.island.build.SuperIslandExtras
import com.xzyht.notifyrelay.superislandui.island.build.SuperIslandImageSpec
import com.xzyht.notifyrelay.superislandui.island.build.SuperIslandParamBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.json.JSONObject

/**
 * 超级岛通知载荷的构建与写入。
 *
 * 复刻载荷原样透传来源数据并补全缺失的应用图标字段；媒体复刻载荷由 [SuperIslandParamBuilder]
 * 生成合规 `param_v2`，媒体图片经 [SuperIslandStructuredPictures] 写入。载荷写入失败只记日志，通知按调用方原流程继续构建。
 */
internal object SuperIslandStructuredPayloads {
    private const val TAG = "SuperIslandStructuredDataHelper"

    /** 超级岛封面图资源 key（大岛左侧、小岛与息屏图标共用）。 */
    private const val PIC_COVER = SuperIslandImageSpec.PIC_COVER

    /**
     * 把复刻载荷写入通知 extras，并补齐焦点通知标记、图片映射与占位动作。
     *
     * 异常只记日志，不中断通知构建。
     */
    fun writeReplicaPayload(
        builder: NotificationCompat.Builder,
        context: Context,
        paramV2Raw: String?,
        picMap: Map<String, String>?,
        title: String?,
    ) {
        try {
            val extras = builder.extras
            paramV2Raw?.let { rawData ->
                try {
                    // 复刻类型：原样透传来源设备的原始超级岛数据，只补缺失的应用图标字段，不做其他拼装。
                    // 复刻数据来自另一台设备已发出的 miui.focus.param（或裸 param_v2），
                    // 重新构建（补默认值 / 重写 param_island / 追加 ticker 等）会引入与来源不一致的差异，
                    // 而系统按字段渲染大岛，任何差异都可能让大岛膨胀失败并回退小岛兜底数据。
                    // 图标字段例外：系统对它们缺失的处理是取当前应用的图标，本端复刻通知属于本应用，
                    // 不补就会显示本应用图标而不是来源应用的图标（见 SuperIslandAppIconFallback）。
                    val payload = SuperIslandAppIconFallback.apply(buildReplicaPayload(rawData), picMap)

                    val issues = SuperIslandParamBuilder.validate(payload)
                    if (issues.isNotEmpty()) {
                        Logger.w(TAG, "超级岛 param_v2 合规校验提示: $issues")
                    }

                    extras.putString(SuperIslandExtras.KEY_PARAM, payload)
                    Logger.i(TAG, "添加miui.focus.param成功（原样透传复刻数据）")
                } catch (e: Exception) {
                    extras.putString(SuperIslandExtras.KEY_PARAM, rawData)
                    Logger.w(TAG, "构建完整焦点通知参数结构失败，回退到原始数据 ${e.message}")
                }
            }

            SuperIslandExtras.writePicMap(extras, picMap)
            logImageIssues(picMap)
            addActionBundlesToExtras(extras)

            extras.putBoolean(SuperIslandExtras.KEY_ISLAND_UPDATE_NO_FLOAT, false)
            extras.putBoolean(SuperIslandExtras.KEY_ISLAND_FIRST_FLOAT, false)
            extras.putBoolean(SuperIslandExtras.KEY_ENABLE_FLOAT, false)

            val titleValue = title ?: ""
            if (titleValue.contains("计时") || titleValue.contains("秒表")) {
                extras.putBoolean("android.chronometerCountDown", false)
                extras.putBoolean("android.showChronometer", true)
            }

            putFocusExtras(context, extras)

            Logger.i(TAG, "添加超级岛结构化数据成功")
        } catch (e: Exception) {
            Logger.w(TAG, "添加超级岛结构化数据失败: ${e.message}")
            e.printStackTrace()
        }
    }

    /**
     * 复刻载荷构造：原样透传来源数据，仅做必要的「包一层」。
     *
     * - 已是完整 `miui.focus.param`（含 `param_v2`）→ 原样返回，保留外层字段；
     * - 裸 `param_v2` → 仅包一层 `{"param_v2": 原数据}`，不补默认值、不重写任何组件。
     *
     * `miui.focus.param` 顶层只有 `param_v2`，因此不额外注入模板工厂标识。
     * 解析失败时抛出，由调用方回退为原始字符串。
     */
    private fun buildReplicaPayload(raw: String): String {
        val json = JSONObject(raw)
        val inner = json.optJSONObject("param_v2")
        return if (inner != null) raw else JSONObject().apply { put("param_v2", json) }.toString()
    }

    /** 校验 picMap 是否满足官方图片约束（数量/链接），不通过仅记录日志，不阻断发送。 */
    private fun logImageIssues(picMap: Map<String, String>?) {
        val issues = SuperIslandImageSpec.validatePicMap(picMap)
        if (issues.isNotEmpty()) {
            Logger.w(TAG, "超级岛图片约束提示: $issues")
        }
    }

    /** 写入占位动作 Bundle 与动作显示标记。 */
    private fun addActionBundlesToExtras(extras: Bundle) {
        extras.putBoolean("miui.showAction", true)
        val actionsBundle = Bundle()
        actionsBundle.putString("miui.focus.action_1", "dummy_action_1")
        actionsBundle.putString("miui.focus.action_2", "dummy_action_2")
        extras.putBundle("miui.focus.actions", actionsBundle)
    }

    /**
     * 为媒体复刻通知构建并写入超级岛结构化数据。
     *
     * 按「a图文组件1 + b文本组件」模板构建大岛区域，小岛为封面图；短文案时左侧为纯专辑图。
     * 媒体图片以 Parcelable Icon 写入 `miui.focus.pics`，读取与编码失败只记日志；
     * 协程取消原样抛出。
     */
    suspend fun writeMediaPayload(
        builder: NotificationCompat.Builder,
        context: Context,
        title: String?,
        text: String?,
        picMap: Map<String, String>?,
        iconText: String?,
        capsuleText: String?,
    ) {
        try {
            val extras = builder.extras

            val bigIslandArea =
                buildJsonObject {
                    put(
                        "imageTextInfoLeft",
                        buildJsonObject {
                            put("type", 1)
                            put(
                                "picInfo",
                                buildJsonObject {
                                    put("type", 1)
                                    put("pic", PIC_COVER)
                                },
                            )
                            // 短文本（iconText 为空）时左侧为纯专辑图，不放文字
                            if (!iconText.isNullOrEmpty()) {
                                put(
                                    "textInfo",
                                    buildJsonObject {
                                        put("title", iconText)
                                        put("content", "")
                                        put("narrowFont", false)
                                        put("showHighlightColor", true)
                                    },
                                )
                            }
                        },
                    )
                    put(
                        "textInfo",
                        buildJsonObject {
                            put("frontTitle", "")
                            put("title", capsuleText ?: "")
                            put("content", "")
                            put("narrowFont", false)
                            put("showHighlightColor", true)
                        },
                    )
                }
            val smallIslandArea =
                buildJsonObject {
                    put(
                        "picInfo",
                        buildJsonObject {
                            put("type", 1)
                            put("pic", PIC_COVER)
                        },
                    )
                }

            // 由约束构建器生成合规 param_v2（含 V3 序列化标识）
            val payload =
                SuperIslandParamBuilder
                    .business("music")
                    .island {
                        islandProperty(1)
                        islandOrder(false)
                        highlightColor("#FFFFFF")
                        bigIslandArea(bigIslandArea)
                        smallIslandArea(smallIslandArea)
                    }.focusType(SuperIslandParamBuilder.FOCUS_V3_TYPE)
                    .ticker(title ?: "")
                    .aodTitle(title ?: "")
                    // 息屏图标：不传时系统回退应用图标，故指向 pics 中已有的封面资源
                    .aodPic(PIC_COVER)
                    .component(
                        "baseInfo",
                        buildJsonObject {
                            put("type", 2)
                            put("title", title ?: "")
                            put("content", text ?: "")
                        },
                    ).build()

            extras.putString(SuperIslandExtras.KEY_PARAM, payload)

            addActionBundlesToExtras(extras)
            SuperIslandStructuredPictures.addMediaPicMapToExtras(context, extras, picMap)

            putFocusExtras(context, extras)

            Logger.i(TAG, "添加媒体类型超级岛结构化数据成功")
        } catch (e: CancellationException) {
            // 协程取消必须原样抛出，避免被当作普通异常吞掉
            throw e
        } catch (e: Exception) {
            Logger.w(TAG, "添加媒体类型超级岛结构化数据失败: ${e.message}")
            e.printStackTrace()
        }
    }
}

/**
 * 写入焦点通知的标准 extras。
 *
 * @param context 提供源包名。
 * @param extras 目标 extras。
 */
private fun putFocusExtras(
    context: Context,
    extras: Bundle,
) {
    extras.putBoolean(SuperIslandExtras.KEY_REDUCED_IMAGES, true)
    extras.putString(SuperIslandExtras.KEY_SOURCE_PACKAGE, context.packageName)
    extras.putString(SuperIslandExtras.KEY_APP_PACKAGE, context.packageName)
    extras.putBoolean(SuperIslandExtras.KEY_IS_FOCUS_NOTIFICATION, true)
    extras.putBoolean(SuperIslandExtras.KEY_SHOW_BADGE, false)
}
