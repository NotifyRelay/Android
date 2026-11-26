package com.xzyht.notifyrelay.feature.share

import android.content.Intent
import android.net.Uri

/**
 * 外部 Intent 的内容抽取。
 *
 * 只做字段读取，不访问文件系统，便于单元测试覆盖分流判定。
 */
object ShareIntakeParser {
    /** 抽取结果。 */
    data class ShareIntake(
        val text: String?,
        val uris: List<Uri>,
        val mimeTypes: List<String>,
    ) {
        /** 无文本也无文件时视为空输入。 */
        val isEmpty: Boolean get() = text.isNullOrEmpty() && uris.isEmpty()
    }

    /** 从 Intent 抽取文本与文件引用。 */
    fun parse(intent: Intent?): ShareIntake {
        if (intent == null) return ShareIntake(null, emptyList(), emptyList())
        val action = intent.action
        if (action == Intent.ACTION_PROCESS_TEXT) {
            val text = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            return ShareIntake(text, emptyList(), listOf("text/plain"))
        }
        val mimeTypes = mutableListOf<String>()
        intent.type?.let { mimeTypes.add(it) }
        var text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
        val uris = mutableListOf<Uri>()
        val clip = intent.clipData
        if (clip != null) {
            for (index in 0 until clip.itemCount) {
                val item = clip.getItemAt(index)
                item.uri?.let { uris.add(it) }
                if (text.isNullOrEmpty()) {
                    text = item.text?.toString()
                }
            }
        }
        @Suppress("DEPRECATION")
        intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)?.let { uris.add(it) }
        return ShareIntake(text, uris, mimeTypes)
    }
}
