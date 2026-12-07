package com.xzyht.notifyrelay.superislandui.island.parse

import com.xzyht.notifyrelay.superislandui.island.model.component.TimerInfo
import com.xzyht.notifyrelay.superislandui.ui.island.common.formatTimerInfo

/**
 * B区（右侧 imageTextInfoRight + 其它文本/图片/进度组件）模型。
 * imageTextInfoRight 的 type 映射：2、3、4、6。
 * 其他：textInfo / fixedWidthDigitInfo / sameWidthDigitInfo / progressTextInfo / picInfo。
 */
sealed interface BComponent {
    val kind: String
}

// imageTextInfoRight 家族

/**
 * 图文组件2（imageTextInfoRight.type = 2）
 * - textInfo.title 必传（若缺失则解析应失败）
 * - picInfo.type 必须为 1，pic 为图片键（miui.focus.pic_xxx 或内置 key）
 */
data class BImageText2(
    val frontTitle: String? = null,
    val title: String,
    val content: String? = null,
    val narrowFont: Boolean = false,
    val showHighlightColor: Boolean = false,
    val picKey: String,
) : BComponent {
    override val kind: String = "imageText2"
}

data class BImageText3(
    // 图文组件3：仅要求 title 与图标，支持强调与窄体
    val title: String,
    val narrowFont: Boolean = false,
    val showHighlightColor: Boolean = false,
    val picKey: String,
) : BComponent {
    override val kind: String = "imageText3"
}

data class BImageText4(
    val title: String? = null,
    val content: String? = null,
    val pic: String? = null,
) : BComponent {
    override val kind: String = "imageText4"
}

/**
 * 图文组件6（imageTextInfoRight.type = 6）
 * 按模板：必传内容 = 数字（大字）+ 图片，数字最多支持 3 个数字
 * - title 必传（MD 规范字段为 textInfo.title，值即数字；旧字段 digit / text 已不再兼容，生产者请迁移到 textInfo.title）
 * - picInfo.type 必须为 4，picKey 必传（miui.focus.pic_xxx）
 */
data class BImageText6(
    val title: String,
    val narrowFont: Boolean = false,
    val showHighlightColor: Boolean = false,
    val picKey: String,
) : BComponent {
    override val kind: String = "imageText6"
}

// 文本、数字与进度

data class BTextInfo(
    val frontTitle: String? = null,
    val title: String,
    val content: String? = null,
    val narrowFont: Boolean = false,
    val showHighlightColor: Boolean = false,
) : BComponent {
    override val kind: String = "textInfo"
}

/**
 * 定宽数字文本组件（fixedWidthDigitInfo）
 * - digit 必传
 * - content 可选
 * - showHighlightColor 可选
 */
data class BFixedWidthDigitInfo(
    val digit: String,
    val content: String? = null,
    val showHighlightColor: Boolean = false,
) : BComponent {
    override val kind: String = "fixedWidthDigitInfo"
}

/**
 * 等宽数字文本组件（sameWidthDigitInfo）
 * - digit 与 timer 二选一，至少一项存在
 * - content 可选
 * - showHighlightColor 可选
 */
data class BSameWidthDigitInfo(
    val digit: String? = null,
    val timer: TimerInfo? = null,
    val content: String? = null,
    val showHighlightColor: Boolean = false,
) : BComponent {
    override val kind: String = "sameWidthDigitInfo"
}

/**
 * 进度文本组件（progressTextInfo）
 * - title(text) 必传
 * - content 可选（用于展示“xx%”等进度描述）
 * - showHighlightColor / narrowFont 可选
 */
data class BProgressTextInfo(
    // textInfo
    val frontTitle: String? = null,
    val title: String? = null,
    val content: String? = null,
    val narrowFont: Boolean = false,
    val showHighlightColor: Boolean = false,
    // progressInfo (progress 必传)
    val progress: Int,
    val colorReach: String? = null,
    val colorUnReach: String? = null,
    val isCCW: Boolean = false,
    // picInfo（若存在则 type=1 且 picKey 必传）
    val picKey: String? = null,
) : BComponent {
    override val kind: String = "progressTextInfo"
}

// 大图

/**
 * 图片组件（picInfo）
 * - type 必传且目前仅支持 1（静态图片）
 * - picKey 必传（静态图标时为 pics Bundle 中 key）
 */
data class BPicInfo(
    val picKey: String,
    val type: Int = 1,
) : BComponent {
    override val kind: String = "picInfo"
}

// 空
object BEmpty : BComponent {
    override val kind: String = "empty"
}

// --- 扩展属性（可空接收者），消除外部重复的 when 表达式 ---
val BComponent?.bPicKey: String?
    get() =
        when (this) {
            is BImageText2 -> picKey
            is BImageText3 -> picKey
            is BImageText6 -> picKey
            is BProgressTextInfo -> picKey
            is BPicInfo -> picKey
            else -> null
        }

val BComponent?.textToRender: String?
    get() =
        when (this) {
            is BImageText2 -> title
            is BImageText3 -> title
            is BImageText6 -> title
            is BTextInfo -> title
            is BFixedWidthDigitInfo -> digit
            is BSameWidthDigitInfo -> digit
            is BProgressTextInfo -> title ?: content
            else -> null
        }

val BComponent?.bProgress: Int?
    get() =
        when (this) {
            is BProgressTextInfo -> progress
            else -> null
        }

val BComponent?.bProgressColorReach: String?
    get() =
        when (this) {
            is BProgressTextInfo -> colorReach
            else -> null
        }

val BComponent?.bProgressColorUnReach: String?
    get() =
        when (this) {
            is BProgressTextInfo -> colorUnReach
            else -> null
        }

val BComponent?.bProgressIsCCW: Boolean
    get() =
        when (this) {
            is BProgressTextInfo -> isCCW
            else -> false
        }

val BComponent?.isTimerType: Boolean
    get() = this is BSameWidthDigitInfo && timer != null

/**
 * B 区组件的标题展示文本。
 *
 * 计时组件（[BSameWidthDigitInfo.timer]）按 [formatTimerInfo] 生成当前时间文本；
 * [localSampleMs] 是这条内容在本地被接收的时刻，用于把对端时钟换算到本地。
 *
 * @param localSampleMs 本地接收时刻；默认沿用计时器自身的采样时刻（视作同一时钟）
 */
fun BComponent?.bTitle(localSampleMs: Long? = null): String? =
    when (this) {
        is BImageText2 -> title
        is BImageText3 -> title
        is BImageText6 -> title
        is BTextInfo -> title
        is BFixedWidthDigitInfo -> digit
        is BSameWidthDigitInfo ->
            if (timer != null) formatTimerInfo(timer, localSampleMs ?: timer.timerSystemCurrent) else digit
        is BProgressTextInfo -> title
        else -> null
    }

/**
 * B 区组件的正文展示文本；计时组件按 [formatTimerInfo] 生成。
 *
 * @param localSampleMs 本地接收时刻；默认沿用计时器自身的采样时刻（视作同一时钟）
 */
fun BComponent?.bContent(localSampleMs: Long? = null): String? =
    when (this) {
        is BImageText2 -> content
        is BTextInfo -> content
        is BFixedWidthDigitInfo -> content
        is BSameWidthDigitInfo ->
            if (timer != null) formatTimerInfo(timer, localSampleMs ?: timer.timerSystemCurrent) else content
        is BProgressTextInfo -> content
        else -> null
    }
