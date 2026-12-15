package com.xzyht.notifyrelay.feature.sync

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.feature.notification.superisland.store.SuperIslandSourceStore
import org.json.JSONObject

/**
 * 超级岛入站字段合并与验证码占位符替换。
 *
 * 远端载荷写入 [SuperIslandSourceStore] 后，标题/正文按「合并态 > 顶层包字段 > paramV2Raw.iconTextInfo > 未知」取值；
 * 正文为 4-8 位字母数字验证码时，替换载荷中 `******` / `****` 占位符，使锁屏短信复刻显示实际验证码。
 */
internal object SuperIslandInboundContentMerger {
    private const val TAG = "SuperIslandProcessor"

    /** 合并后的展示字段；`pics` 已排除 `miui.focus.pics` 容器键。 */
    class MergedContent(
        val title: String,
        val text: String,
        val paramV2Raw: String?,
        val pics: Map<String, String>,
    )

    fun merge(
        sourceKey: String,
        title: String?,
        text: String?,
        paramV2Raw: String?,
        mTitle: String,
        mText: String,
        siPics: Map<String, String>,
    ): MergedContent {
        val merged = SuperIslandSourceStore.applyIncoming(sourceKey, title, text, paramV2Raw, siPics)

        var mParam2 = merged.paramV2Raw ?: paramV2Raw

        // 如果 text 字段是验证码格式（4-8位字母数字），则替换 paramV2Raw 中的 ****** 占位符
        // 这样对端显示时能看到实际验证码而不是 *****
        if (mText.isNotBlank() && isVerifyCode(mText)) {
            mParam2 = replaceVerifyCodePlaceholder(mParam2, mText)
        }

        // 解析 title/text 的优先级：merged > 顶层包字段 > paramV2Raw.iconTextInfo
        val finalTitle =
            merged.title?.takeIf { it.isNotBlank() }
                ?: mTitle.takeIf { it.isNotBlank() }
                ?: if (!mParam2.isNullOrBlank()) {
                    try {
                        val paramJson = JSONObject(mParam2)
                        paramJson
                            .optJSONObject("iconTextInfo")
                            ?.optString("title", "")
                            ?.takeIf { it.isNotBlank() }
                    } catch (_: Exception) {
                        null
                    }
                } else {
                    null
                } ?: "未知"

        val finalText =
            merged.text?.takeIf { it.isNotBlank() }
                ?: mText.takeIf { it.isNotBlank() }
                ?: if (!mParam2.isNullOrBlank()) {
                    try {
                        val paramJson = JSONObject(mParam2)
                        paramJson
                            .optJSONObject("iconTextInfo")
                            ?.optString("content", "")
                            ?.takeIf { it.isNotBlank() }
                    } catch (_: Exception) {
                        null
                    }
                } else {
                    null
                } ?: "未知"

        val rawPics = merged.pics
        val mPics = if (rawPics.isEmpty()) rawPics else rawPics.filterKeys { it != "miui.focus.pics" }
        return MergedContent(finalTitle, finalText, mParam2, mPics)
    }

    /** 判断文本是否为验证码格式（4-8位字母数字混合）。 */
    private fun isVerifyCode(text: String): Boolean {
        val trimmed = text.trim()
        // 验证码格式：4-8位，只包含字母和数字
        val regex = Regex("^[A-Za-z0-9]{4,8}$")
        return regex.matches(trimmed)
    }

    /**
     * 替换 paramV2Raw 中的 ****** 占位符为实际验证码。
     * 系统短信App在锁屏状态下会将验证码显示为 ******，但实际验证码在 text 字段中。
     * 解析失败时返回原字符串。
     */
    private fun replaceVerifyCodePlaceholder(
        paramV2Raw: String?,
        verifyCode: String,
    ): String? {
        if (paramV2Raw.isNullOrBlank()) return paramV2Raw

        return try {
            val json = JSONObject(paramV2Raw)

            // 替换 iconTextInfo.title 中的 ******
            json.optJSONObject("iconTextInfo")?.let { iconTextInfo ->
                val title = iconTextInfo.optString("title", "")
                if (title.contains("******") || title.contains("****")) {
                    val replaced = title.replace("******", verifyCode).replace("****", verifyCode)
                    iconTextInfo.put("title", replaced)
                    Logger.i(TAG, "已替换 iconTextInfo.title 中的验证码占位符")
                }
            }

            // 替换 param_island.bigIslandArea.textInfo.title 中的 ******
            json.optJSONObject("param_island")?.let { paramIsland ->
                paramIsland.optJSONObject("bigIslandArea")?.let { bigIslandArea ->
                    bigIslandArea.optJSONObject("textInfo")?.let { textInfo ->
                        val title = textInfo.optString("title", "")
                        if (title.contains("******") || title.contains("****")) {
                            val replaced = title.replace("******", verifyCode).replace("****", verifyCode)
                            textInfo.put("title", replaced)
                            Logger.i(TAG, "已替换 bigIslandArea.textInfo.title 中的验证码占位符")
                        }
                    }
                }
            }

            json.toString()
        } catch (e: Exception) {
            Logger.w(TAG, "替换验证码占位符失败: ${e.message}")
            paramV2Raw
        }
    }
}
