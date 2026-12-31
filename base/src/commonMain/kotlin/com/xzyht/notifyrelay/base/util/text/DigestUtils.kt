package com.xzyht.notifyrelay.base.util.text

import okio.ByteString
import okio.ByteString.Companion.encodeUtf8

/**
 * 把字节数组编码为小写十六进制字符串。
 *
 * 每个字节固定两位、全小写。
 */
fun ByteArray.toHex(): String = toByteString().hex()

/**
 * 计算字符串的 SHA-256 哈希，返回小写十六进制摘要。
 *
 * 图片缓存 key 依赖其稳定输出。
 */
fun sha256(input: String): String = input.encodeUtf8().sha256().hex()

/** 把字节数组转为 Okio 不可变字节串。 */
private fun ByteArray.toByteString(): ByteString = ByteString.of(*this)
