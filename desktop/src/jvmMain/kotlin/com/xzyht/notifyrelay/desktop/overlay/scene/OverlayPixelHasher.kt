package com.xzyht.notifyrelay.desktop.overlay.scene

import com.sun.jna.Pointer

/**
 * 静止场景的像素内容摘要（FNV-1a 64 位）。
 *
 * 只比较整块内容，不采样：采样会漏掉时钟这类小范围变化。
 * 摘要缓冲按帧尺寸增长并复用，不随帧数累积。
 */
internal class OverlayPixelHasher {
    /** 摘要计算用的复用缓冲。 */
    private var hashBuffer = ByteArray(0)

    /** 计算一帧像素的摘要。 */
    fun hash(frame: RasterFrame): Long {
        val size = frame.byteCount
        if (hashBuffer.size < size) {
            hashBuffer = ByteArray(size)
        }
        var hash = FNV_OFFSET

        // 分块读入复用缓冲：一次整块读回比逐字节跨 JNA 调用快得多
        var offset = 0
        while (offset < size) {
            val chunk = minOf(HASH_CHUNK, size - offset)
            Pointer(frame.address + offset).read(0, hashBuffer, 0, chunk)
            for (i in 0 until chunk) {
                hash = (hash xor (hashBuffer[i].toInt().and(0xFF)).toLong()) * FNV_PRIME
            }
            offset += chunk
        }
        return hash
    }

    private companion object {
        /** 像素摘要的装载基数与乘子（FNV-1a 64 位）。 */
        private const val FNV_OFFSET = -3750763034362895579L
        private const val FNV_PRIME = 1099511628211L

        /** 摘要的分块长度。 */
        private const val HASH_CHUNK = 64 * 1024
    }
}
