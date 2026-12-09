package com.ichiyotsu.tokifonts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * RootSupport 纯逻辑测试：内核构建号解析 + 固件选择匹配的 fail-closed 语义。
 * 数据口径见 RootSupport.kt 文件头（清单转录，零编造）。
 */
class RootSupportTest {

    @Test fun kernelBuildNumberParsesSamsungRelease() {
        assertEquals("34343818", RootSupport.kernelBuildNumber("6.1.162-android14-11-34343818"))
        assertEquals(
            "34343818",
            RootSupport.kernelBuildNumber("6.1.162-android14-11-34343818-abS9260ZHS6EZK1"),
        )
        assertEquals("3254743", RootSupport.kernelBuildNumber("6.1.145-android14-11-3254743"))
    }

    @Test fun kernelBuildNumberNullWhenAbsent() {
        assertNull(RootSupport.kernelBuildNumber("6.1.162"))
        assertNull(RootSupport.kernelBuildNumber(""))
        assertNull(RootSupport.kernelBuildNumber("6.6.98-android15-6"))
    }

    @Test fun match98260TestedExactBuild() {
        val verdict = RootSupport.matchChoice(RootEngine.E98260, "SM-S9280", "S9280ZCS6DZJ3")
        assertEquals(SupportLevel.TESTED, verdict.level)
    }

    @Test fun match98260Ezj1ShortToken() {
        val verdict = RootSupport.matchChoice(RootEngine.E98260, "SM-S928B", "S928BXXS6EZJ1")
        assertEquals(SupportLevel.TESTED, verdict.level)
    }

    @Test fun match98260UserDeviceEzk1IsArchiveOnly() {
        // 用户本机 SM-S9260 EZK1：只有研究报告口径的档案行（S928 家族定标），
        // 本机变体无条目 → 档案级封顶，绝不给实测级。
        val verdict = RootSupport.matchChoice(RootEngine.E98260, "SM-S9260", "S9260ZHS6EZK1")
        assertEquals(SupportLevel.ARCHIVE, verdict.level)
    }

    @Test fun match98260CommunityCeToken() {
        val verdict = RootSupport.matchChoice(RootEngine.E98260, "SM-S928B", "S928BXXS6EZK1")
        assertEquals(SupportLevel.COMMUNITY, verdict.level)
    }

    @Test fun matchUnknownModelIsNone() {
        val verdict = RootSupport.matchChoice(RootEngine.E98260, "SM-X9999", "X9999ZZZ9ZZZ9")
        assertEquals(SupportLevel.NONE, verdict.level)
    }

    @Test fun matchKnownModelUnknownBuildCapsAtArchive() {
        // 机型在册但构建未列：档案级封顶 + 原因说明（fail-closed，不抬高）。
        val verdict = RootSupport.matchChoice(RootEngine.E98260, "SM-S9280", "S9280ZCS9ZZZ9")
        assertEquals(SupportLevel.ARCHIVE, verdict.level)
        assertTrue(verdict.reason.contains("fail-closed"))
    }

    @Test fun match43499GhostSamBuildList() {
        val verdict = RootSupport.matchChoice(RootEngine.E43499, "SM-S9480", "S9480ZCS2AZE1")
        assertEquals(SupportLevel.TESTED, verdict.level)
        assertEquals("GhostSam", verdict.group?.source)
    }

    @Test fun match43499RmgModelCodeIsArchive() {
        // RootMyGalaxy 系是型号代码口径（非逐固件白名单）→ 档案级。
        val verdict = RootSupport.matchChoice(RootEngine.E43499, "SM-S9310", "S9310ZHUCCZF1")
        assertEquals(SupportLevel.ARCHIVE, verdict.level)
    }

    @Test fun match43284HasNoS24Records() {
        val verdict = RootSupport.matchChoice(RootEngine.E43284, "SM-S9260", "S9260ZHS6EZK1")
        assertEquals(SupportLevel.NONE, verdict.level)
    }

    @Test fun match43284GalaxyCrashTested() {
        val verdict = RootSupport.matchChoice(RootEngine.E43284, "SM-S948B", "S948BXXU4BZI6")
        assertEquals(SupportLevel.TESTED, verdict.level)
    }

    @Test fun marketingNameLookup() {
        assertEquals("Galaxy S24+", RootSupport.marketingName("SM-S9260"))
        assertEquals("Galaxy S24 Ultra", RootSupport.marketingName("SM-S9280"))
        assertNull(RootSupport.marketingName("SM-X9999"))
    }

    @Test fun supportDataShape() {
        // 三引擎都在册；每引擎的名单机型数与清单一致（17 个名单机型）。
        assertEquals(3, RootSupport.ENGINES.size)
        RootSupport.ENGINES.forEach { support ->
            assertEquals(17, support.models.size)
        }
        // 43284 的 KMI 主轴 8 行。
        assertEquals(8, RootSupport.support(RootEngine.E43284).kmiTable.size)
        // GhostSam 归属必须是 snothin/ghostsam（用户 2026-12-08 更正）。
        assertEquals("snothin/ghostsam", RootSupport.GHOSTSAM_REPO)
    }
}
