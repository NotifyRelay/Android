package com.xzyht.notifyrelay.desktop.platform

import com.xzyht.notifyrelay.desktop.platform.ui.DesktopAutoLaunch
import dev.nucleusframework.autolaunch.AutoLaunchResult
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 开机自启的静态契约：任务标识必须与 MSIX 清单一致，库结果必须映射到界面可区分的四种结果。
 */
class DesktopAutoLaunchTest {
    @Test
    fun `task id matches msix manifest`() {
        val manifest = File("src/main/resources/../../msix/AppxManifest.template.xml")
        // 测试工作目录是模块根；清单位于 desktop/msix
        val actual = if (manifest.isFile) manifest else File("msix/AppxManifest.template.xml")
        assertTrue(actual.isFile, "找不到 MSIX 清单模板")
        assertTrue(
            actual.readText().contains("TaskId=\"${DesktopAutoLaunch.STARTUP_TASK_ID}\""),
            "清单里的 TaskId 必须与 DesktopAutoLaunch.STARTUP_TASK_ID 一致",
        )
    }

    @Test
    fun `maps autolaunch results to outcomes`() {
        assertEquals(DesktopAutoLaunch.Outcome.CHANGED, DesktopAutoLaunch.outcomeOf(AutoLaunchResult.OK))
        assertEquals(DesktopAutoLaunch.Outcome.UNCHANGED, DesktopAutoLaunch.outcomeOf(AutoLaunchResult.UNCHANGED))
        assertEquals(
            DesktopAutoLaunch.Outcome.BLOCKED_BY_USER,
            DesktopAutoLaunch.outcomeOf(AutoLaunchResult.BLOCKED_BY_USER),
        )
        assertEquals(
            DesktopAutoLaunch.Outcome.BLOCKED_BY_POLICY,
            DesktopAutoLaunch.outcomeOf(AutoLaunchResult.BLOCKED_BY_POLICY),
        )
        assertEquals(DesktopAutoLaunch.Outcome.FAILED, DesktopAutoLaunch.outcomeOf(AutoLaunchResult.UNSUPPORTED))
        assertEquals(DesktopAutoLaunch.Outcome.FAILED, DesktopAutoLaunch.outcomeOf(AutoLaunchResult.ERROR))
    }
}
