package com.xzyht.notifyrelay.feature.share

import android.content.Intent
import android.net.Uri
import android.os.Build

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
        uris.addAll(streamUrisOf(intent))
        return ShareIntake(text, uris, mimeTypes)
    }

    /**
     * 读取 `EXTRA_STREAM`。
     *
     * `ACTION_SEND` 放单个 Uri，`ACTION_SEND_MULTIPLE` 放 `ArrayList<Uri>`；两者按 action 分开读取，
     * 用同一类型读会让多选分享抛类型转换异常后被吞掉。
     */
    private fun streamUrisOf(intent: Intent): List<Uri> =
        if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
            parcelableUriList(intent, Intent.EXTRA_STREAM)
        } else {
            parcelableUri(intent, Intent.EXTRA_STREAM)?.let(::listOf).orEmpty()
        }

    private fun parcelableUri(
        intent: Intent,
        key: String,
    ): Uri? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(key, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(key)
        }

    private fun parcelableUriList(
        intent: Intent,
        key: String,
    ): List<Uri> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(key, Uri::class.java).orEmpty()
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayListExtra<Uri>(key).orEmpty()
        }
}
