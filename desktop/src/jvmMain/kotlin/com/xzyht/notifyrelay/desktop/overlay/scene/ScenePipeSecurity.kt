package com.xzyht.notifyrelay.desktop.overlay.scene

import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.WinBase
import com.sun.jna.ptr.PointerByReference
import com.sun.jna.win32.StdCallLibrary
import com.xzyht.notifyrelay.base.log.Logger

/**
 * 命名管道实例的安全属性构造。
 *
 * 安全描述符与属主结构由本类字段持有，必须与管道实例同生命周期，
 * 否则管道持有的指针会指向已释放内存。
 */
internal class ScenePipeSecurity {
    // 安全描述符与属主结构必须与管道同生命周期，否则指向已释放内存
    private var securityDescriptor: Pointer? = null
    private var securityAttributes: WinBase.SECURITY_ATTRIBUTES? = null

    /**
     * 构造放行应用容器的安全描述符。
     *
     * UWP 小组件以应用容器身份运行，其令牌不带当前用户组，
     * 必须显式放行「所有应用包」SID，否则连接被拒且只报错误码 5。
     *
     * 这里用 SDDL 一次成型而非手工拼 ACE：ACL 头、ACE 计数与 AclSize
     * 必须完全自洽，任何一处算错都会让整条 DACL 无效。
     */
    fun build(): WinBase.SECURITY_ATTRIBUTES {
        val descriptor =
            runCatching {
                val ref = PointerByReference()
                if (!sddlApi.ConvertStringSecurityDescriptorToSecurityDescriptorA(
                        PIPE_SDDL,
                        SDDL_REVISION_1,
                        ref,
                    )
                ) {
                    Logger.w(TAG, "SDDL 转换失败 错误码=" + kernel32.GetLastError())
                    return@runCatching null
                }
                ref.value
            }.getOrNull()

        if (descriptor == null) {
            // 退回默认安全描述符：同用户下的进程仍可连接
            return WinBase.SECURITY_ATTRIBUTES().apply {
                lpSecurityDescriptor = null
                bInheritHandle = false
                write()
            }
        }

        // 保持强引用：内存一旦回收，管道持有的指针即失效
        securityDescriptor = descriptor

        val attributes =
            WinBase.SECURITY_ATTRIBUTES().apply {
                lpSecurityDescriptor = descriptor
                bInheritHandle = false
            }
        // 触发内存分配并写入 nLength 等字段；结构体由本类字段持有
        attributes.write()
        securityAttributes = attributes
        return attributes
    }

    private companion object {
        private const val TAG = "OverlayScenePipe"

        /**
         * 管道 DACL：所有应用包、Everyone、LocalSystem、所有者均可读写。
         *
         * 掩码取 FILE_GENERIC_READ（0x120089）与 FILE_GENERIC_WRITE（0x120116）的并集：
         * 客户端以 GENERIC_READ|GENERIC_WRITE 打开时，系统会展开成这组具体权利并逐位比对，
         * 少 FILE_APPEND_DATA（0x4）一位即整体判为拒绝访问。
         * AC 为 ALL APPLICATION PACKAGES（S-1-15-2-1），UWP 小组件连入全信任进程管道的必要条件。
         */
        private const val PIPE_SDDL = "D:(A;;0x12019F;;;AC)(A;;0x12019F;;;WD)(A;;0x12019F;;;SY)(A;;0x12019F;;;OW)"

        private const val SDDL_REVISION_1 = 1

        private val kernel32: Kernel32 = Kernel32.INSTANCE

        /**
         * SDDL 转换接口。
         *
         * 该函数实际导出为 ...DescriptorA（ANSI），W 版本存在但调用返回失败；
         * 不带后缀的名字在本机无法解析。因此显式声明 A 版本并以 ANSI 映射加载。
         * 转换失败会让管道退回默认 DACL，外部进程写入被拒（错误码 5）。
         */
        private val sddlApi: SddlApi = Native.load("advapi32", SddlApi::class.java)
    }
}

/** advapi32 的 SDDL 转换入口；返回的安全描述符需用 LocalFree 释放。 */
internal interface SddlApi : StdCallLibrary {
    fun ConvertStringSecurityDescriptorToSecurityDescriptorA(
        stringSecurityDescriptor: String,
        stringSDRevision: Int,
        securityDescriptor: PointerByReference,
    ): Boolean
}
