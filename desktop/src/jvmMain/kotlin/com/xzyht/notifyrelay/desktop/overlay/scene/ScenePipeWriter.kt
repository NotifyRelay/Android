package com.xzyht.notifyrelay.desktop.overlay.scene

import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.WinBase
import com.sun.jna.platform.win32.WinNT
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary
import com.xzyht.notifyrelay.base.log.Logger

/**
 * 命名管道的报文与帧写出。
 *
 * 帧与心跳回应来自不同线程，写锁在实例内串行化二者。
 * 每次重叠写都设超时：对端停止读取时放弃写并取消在途请求，
 * 避免阻塞调用线程与后续关闭。
 */
internal class ScenePipeWriter {
    /** 串行化写管道：帧与心跳回应来自不同线程。 */
    private val writeLock = Any()

    /**
     * 推送一帧位图：先写一行报文头，再原样写出像素。
     *
     * 像素从 [RasterFrame.address] 直接写出，不经 Java 堆中转。
     * 必须在渲染回调内调用：该地址在那之后即失效。
     */
    fun sendFrame(
        handle: WinNT.HANDLE,
        revision: Long,
        width: Int,
        height: Int,
        contentHeight: Int,
        regions: List<SceneRegion>,
        frame: RasterFrame,
    ): Boolean {
        val header =
            SceneMessage(
                type = SceneMessage.TYPE_FRAME,
                revision = revision,
                width = width.toFloat(),
                height = height.toFloat(),
                length = frame.byteCount,
                contentHeight = contentHeight.toFloat(),
                regions = regions,
            ).encodeLine().toByteArray(Charsets.UTF_8)

        // 头部与像素必须连续写入，中间不能插入心跳回应
        synchronized(writeLock) {
            return writeHeader(handle, header) && writeAll(handle, Pointer(frame.address), frame.byteCount)
        }
    }

    /** 写一条控制报文；与帧写出互斥。 */
    fun sendControl(
        handle: WinNT.HANDLE,
        message: SceneMessage,
    ): Boolean {
        val line = message.encodeLine().toByteArray(Charsets.UTF_8)
        synchronized(writeLock) { return writeHeader(handle, line) }
    }

    /** 写报文头；体积远小于管道缓冲，一次写完。 */
    private fun writeHeader(
        handle: WinNT.HANDLE,
        header: ByteArray,
    ): Boolean {
        val io = OverlappedIo()
        try {
            val written = IntByReference()
            // 头体积远小于管道缓冲，用 JNA 的数组重载即可，无需原生地址
            val started = kernel32.WriteFile(handle, header, header.size, written, io.overlapped)
            if (!started) {
                val error = kernel32.GetLastError()
                if (error == ERROR_BROKEN_PIPE || error == ERROR_NO_DATA) return false
                if (error != ERROR_IO_PENDING) {
                    Logger.w(TAG, "写入报文头失败 错误码=" + error)
                    return false
                }
                // 排队成功但未完成：等内核写完或超时
                if (!awaitOverlapped(handle, io, written)) {
                    cancelPendingWrite(handle, io.overlapped)
                    return false
                }
            }
            return written.value == header.size
        } finally {
            io.close()
        }
    }

    /**
     * 从原生地址写满 [count] 字节。
     *
     * 大块写在字节模式管道的缓冲写满后会只写入一部分，必须循环推进偏移。
     * 每次写都有超时：对端停止读取时管道会写满，同步写会永久阻塞。
     */
    private fun writeAll(
        handle: WinNT.HANDLE,
        data: Pointer,
        count: Int,
    ): Boolean {
        var offset = 0
        while (offset < count) {
            val io = OverlappedIo()
            try {
                val written = IntByReference()
                val started = pipeWrite.WriteFile(handle, data.share(offset.toLong()), count - offset, written, io.overlapped)
                if (!started) {
                    val error = kernel32.GetLastError()
                    if (error == ERROR_BROKEN_PIPE || error == ERROR_NO_DATA) return false
                    if (error != ERROR_IO_PENDING) {
                        Logger.w(TAG, "写入管道失败 错误码=" + error)
                        return false
                    }
                    if (!awaitOverlapped(handle, io, written)) {
                        cancelPendingWrite(handle, io.overlapped)
                        Logger.w(TAG, "写入管道超时 " + WRITE_TIMEOUT_MS + "ms，对端停止读取")
                        return false
                    }
                }
                if (written.value <= 0) {
                    return false
                }
                offset += written.value
            } finally {
                io.close()
            }
        }
        return true
    }

    /**
     * 等待重叠写完成。
     *
     * 用完成事件而非直接调用 GetOverlappedResult：后者在 WAIT_TIMEOUT 时
     * 仍需由调用方决定放弃，事件模型能把超时与完成统一到一次等待里。
     */
    private fun awaitOverlapped(
        handle: WinNT.HANDLE,
        io: OverlappedIo,
        written: IntByReference,
    ): Boolean {
        if (!io.hasEvent) return false
        val wait = kernel32.WaitForSingleObject(io.overlapped.hEvent, WRITE_TIMEOUT_MS.toInt())
        if (wait != WAIT_OBJECT_0) {
            if (wait != WAIT_TIMEOUT) {
                Logger.w(TAG, "等待写入完成失败 结果=" + wait)
            }
            return false
        }
        return overlappedApi.GetOverlappedResult(handle, io.overlapped, written, false)
    }

    /**
     * 取消尚未完成的重叠写再放行后续关闭。
     *
     * 未完成的 I/O 会让 CloseHandle 停在内核里等它结束，
     * 而写本身正等对端读取，两者互锁会永久卡住调用线程。
     */
    private fun cancelPendingWrite(
        handle: WinNT.HANDLE,
        overlapped: WinBase.OVERLAPPED,
    ) {
        overlappedApi.CancelIoEx(handle, overlapped)
        val written = IntByReference()
        // 取消后由内核收尾，等它把请求置为完成才能安全复用该结构
        overlappedApi.GetOverlappedResult(handle, overlapped, written, true)
    }

    /**
     * 写入一行。
     *
     * 直接把整行交给内核写端，失败才判定断开。
     * 不为每条报文新建线程、也不逐条 FlushFileBuffers：前者在每秒数十帧时会产生大量线程，
     * 后者会把每次写同步到对端读完为止，两者叠加会让写入远慢于产出，管道最终被塞满。
     * 管道本身有缓冲，FlushFileBuffers 对字节流没有额外语义。
     */
    fun sendLine(
        handle: WinNT.HANDLE,
        line: String,
    ): Boolean {
        val bytes = line.toByteArray(Charsets.UTF_8)
        val written = IntByReference()
        if (!kernel32.WriteFile(handle, bytes, bytes.size, written, null)) {
            val error = kernel32.GetLastError()
            // ERROR_BROKEN_PIPE / ERROR_NO_DATA 表示客户端已走，属正常断开
            if (error != ERROR_BROKEN_PIPE && error != ERROR_NO_DATA) {
                Logger.w(TAG, "写入管道失败 错误码=" + error)
            }
            return false
        }
        return true
    }

    /** 回报协议错误并记录日志。 */
    fun sendError(
        handle: WinNT.HANDLE,
        code: String,
        message: String,
    ) {
        sendLine(
            handle,
            SceneMessage(type = SceneMessage.TYPE_ERROR, reason = code).encodeLine(),
        )
        Logger.w(TAG, "已回报错误 code=" + code + " " + message)
    }

    private companion object {
        private const val TAG = "OverlayScenePipe"

        private const val ERROR_BROKEN_PIPE = 109
        private const val ERROR_NO_DATA = 232

        /** 重叠写已排入队列，需等待完成事件。 */
        private const val ERROR_IO_PENDING = 997

        /** 单次写入的等待上限；超时即认为对端停止读取。 */
        private const val WRITE_TIMEOUT_MS = 3_000L

        /** WaitForSingleObject 的返回结果。 */
        private const val WAIT_OBJECT_0 = 0
        private const val WAIT_TIMEOUT = 258

        /** 命名管道与文件调用；JNA 自带实现的创建与连接均已验证可用。 */
        private val kernel32: Kernel32 = Kernel32.INSTANCE

        private val pipeWrite: PipeWriteApi = Native.load("kernel32", PipeWriteApi::class.java)
    }
}

/** 从原生地址写管道；JNA 自带的 WriteFile 只接受 Java 数组。 */
internal interface PipeWriteApi : StdCallLibrary {
    fun WriteFile(
        hFile: WinNT.HANDLE,
        buffer: Pointer,
        bytesToWrite: Int,
        bytesWritten: IntByReference,
        overlapped: WinBase.OVERLAPPED?,
    ): Boolean
}
