package com.xzyht.notifyrelay.desktop.platform

/**
 * 将 MiPlay 目标设备名与 Windows 已连接的蓝牙设备名匹配。
 *
 * 蓝牙设备名常带 `-XXXX` 尾缀，因此只接受完全相等，或以 `-`、`_` 分隔的前缀关系，
 * 避免不同型号的相似名称误匹配。
 */
internal object BluetoothSpeakerMatch {
    fun matches(
        targetName: String,
        connectedNames: List<String>,
    ): Boolean {
        val target = normalize(targetName)
        if (target.isEmpty()) return false
        return connectedNames.any { related(target, normalize(it)) }
    }

    private fun normalize(name: String): String = name.trim().lowercase()

    private fun related(
        target: String,
        candidate: String,
    ): Boolean {
        if (candidate.isEmpty()) return false
        if (target == candidate) return true
        if (candidate.length > target.length && candidate.startsWith(target)) {
            return isSeparator(candidate[target.length])
        }
        if (target.length > candidate.length && target.startsWith(candidate)) {
            return isSeparator(target[candidate.length])
        }
        return false
    }

    private fun isSeparator(character: Char): Boolean = character == '-' || character == '_'
}
