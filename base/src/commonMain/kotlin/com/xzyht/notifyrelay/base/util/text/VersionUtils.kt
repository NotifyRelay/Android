package com.xzyht.notifyrelay.base.util.text

import io.github.z4kn4fein.semver.toVersionOrNull

/** 版本号比较工具（平台无关）。 */
object VersionUtils {
    /**
     * 比较两个版本号，判断当前版本是否大于目标版本。
     *
     * 先剥离 `OS` 前缀并按 SemVer 规则比较；任一方不是合法 SemVer（例如多段版本号）时，
     * 退回逐段数值比较，跳过非数字段、缺少的段按 0 处理。
     *
     * @param version 当前版本号，例如 "OS3.0.300"
     * @param target 目标版本号，例如 "OS3.0.200"
     * @return 如果当前版本大于目标版本返回 true，否则返回 false
     */
    fun isVersionGreaterThan(
        version: String?,
        target: String?,
    ): Boolean {
        if (version == null || target == null) return false
        val versionNum = version.replace("OS", "")
        val targetNum = target.replace("OS", "")
        val left = versionNum.toVersionOrNull()
        val right = targetNum.toVersionOrNull()
        if (left != null && right != null) return left > right
        return compareSegments(versionNum, targetNum)
    }

    private fun compareSegments(
        version: String,
        target: String,
    ): Boolean {
        val versionParts = version.split(".").mapNotNull { it.toIntOrNull() }
        val targetParts = target.split(".").mapNotNull { it.toIntOrNull() }
        for (i in 0 until maxOf(versionParts.size, targetParts.size)) {
            val versionPart = versionParts.getOrElse(i) { 0 }
            val targetPart = targetParts.getOrElse(i) { 0 }
            if (versionPart > targetPart) return true
            if (versionPart < targetPart) return false
        }
        return false
    }
}
