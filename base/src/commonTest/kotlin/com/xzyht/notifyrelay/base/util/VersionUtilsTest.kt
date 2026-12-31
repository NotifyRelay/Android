package com.xzyht.notifyrelay.base.util

import com.xzyht.notifyrelay.base.util.text.VersionUtils
import kotlin.test.Test
import kotlin.test.assertEquals

/** 版本号比较的既有语义。 */
class VersionUtilsTest {
    @Test
    fun comparesSemverWithOsPrefix() {
        assertEquals(true, VersionUtils.isVersionGreaterThan("OS3.0.300", "OS3.0.200"))
        assertEquals(false, VersionUtils.isVersionGreaterThan("OS3.0.200", "OS3.0.300"))
        assertEquals(false, VersionUtils.isVersionGreaterThan("OS3.0.300", "OS3.0.300"))
    }

    @Test
    fun returnsFalseForNullInputs() {
        assertEquals(false, VersionUtils.isVersionGreaterThan(null, "OS3.0.200"))
        assertEquals(false, VersionUtils.isVersionGreaterThan("OS3.0.200", null))
    }

    @Test
    fun fallsBackToSegmentComparisonForNonSemver() {
        assertEquals(true, VersionUtils.isVersionGreaterThan("3.0.300.1", "3.0.300"))
        assertEquals(false, VersionUtils.isVersionGreaterThan("3.0.x", "3.0.200"))
        assertEquals(true, VersionUtils.isVersionGreaterThan("3.1", "3.0.9"))
    }
}
