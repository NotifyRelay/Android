package com.xzyht.notifyrelay.feature.notification

import android.app.Notification
import android.os.Bundle
import android.service.notification.StatusBarNotification
import com.xzyht.notifyrelay.base.log.Logger

/**
 * 通知文本 / 验证码读取工具。
 * 原位于 NotificationRepository（NotificationData.kt），为可读性与职责拆分抽离为独立 object。
 * （读 verify_code 隐藏字段、优先于 android.text 的契约不可改。）
 */
internal object NotificationTextReader {
    /**
     * 兼容 Bundle 字段类型，支持 CharSequence/SpannableString 自动转 String
     */
    fun getStringCompat(
        bundle: Bundle,
        key: String,
    ): String? {
        try {
            val charSeq = bundle.getCharSequence(key)
            return charSeq?.toString()
        } catch (_: Exception) {
            return null
        }
    }

    /**
     * 与 [getStringCompat] 同义，但**不吞异常**（保持 `addNotification` 拆分前的行为）。
     *
     * 拆分前 `NotificationRepository.addNotification` 内联的局部 `getStringCompat` 没有 try/catch：
     * `getCharSequence` 抛异常时异常向上传播、中断本次入库。为保证行为完全不变，该路径继续使用严格版。
     */
    fun getStringCompatStrict(
        bundle: Bundle,
        key: String,
    ): String? {
        val value = bundle.getCharSequence(key)
        return value?.toString()
    }

    /**
     * 获取通知文本，优先使用 verify_code 字段（系统短信App在锁屏状态下会暴露实际验证码）
     * @return 实际显示的文本
     */
    fun getNotificationTextWithVerifyCode(sbn: StatusBarNotification): String? {
        try {
            val extras = sbn.notification.extras ?: return null

            // 优先尝试读取 verify_code 字段（系统短信App的隐藏字段）
            val verifyCode = extras.getString("verify_code")
            if (!verifyCode.isNullOrEmpty()) {
                Logger.d("NotifyRelay", "读取到 verify_code 字段(len=${verifyCode.length})")
                return verifyCode
            }

            // 如果没有 verify_code，则使用标准的 android.text 字段
            return getStringCompat(extras, Notification.EXTRA_TEXT)
        } catch (_: Exception) {
            return null
        }
    }
}
