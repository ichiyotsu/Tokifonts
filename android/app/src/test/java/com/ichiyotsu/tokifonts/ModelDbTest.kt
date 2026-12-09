package com.ichiyotsu.tokifonts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 共享机型库（ModelDb）：导出/解析往返、拒绝口径、版本门禁、短格式与支持列表过滤。 */
class ModelDbTest {

    @Test
    fun exportParseRoundTripPreservesData() {
        val json = ModelDb.exportJson(ModelDatabase, ModelFirmware, 1, "2026-12-08")
        val parsed = ModelDb.parseJson(json)
        assertNotNull(parsed)
        parsed!!
        assertEquals(1, parsed.version)
        assertEquals(ModelDatabase.size, parsed.models.size)
        // 本机机型：SM-S9260 应归属 Galaxy S24+ 的国行变体
        val owner = parsed.byCode["SM-S9260"]
        assertNotNull(owner)
        assertEquals("Galaxy S24+", owner!!.model.name)
        assertEquals(ModelRegion.CN, owner.variant.region)
        // 固件层：S9260 的 OneUI 9 分组含 EZK1 构建
        val fw = parsed.firmware["SM-S9260"].orEmpty()
        assertTrue(fw["9"].orEmpty().any { it.contains("EZK1") })
        // 固件层代码数与内置一致
        assertEquals(ModelFirmware.size, parsed.firmware.size)
    }

    @Test
    fun parseRejectsInvalidPayloads() {
        assertNull(ModelDb.parseJson("not json"))
        assertNull(ModelDb.parseJson("{}"))
        assertNull(ModelDb.parseJson("""{"schema":"other","version":1,"models":[],"firmware":{}}"""))
        // models 为空
        assertNull(
            ModelDb.parseJson(
                """{"schema":"tokifonts-modeldb","version":1,"updatedAt":"x","models":[],"firmware":{}}""",
            ),
        )
        // 地区枚举非法
        assertNull(
            ModelDb.parseJson(
                """{"schema":"tokifonts-modeldb","version":1,"updatedAt":"x",""" +
                    """"models":[{"series":"S","name":"M","variants":[{"region":"XX","codes":["SM-A"]}],""" +
                    """"firmware":{}}""",
            ),
        )
    }

    @Test
    fun useIfNewerOnlyAcceptsStrictlyHigherVersion() {
        try {
            val v1 = ModelDb.parseJson(ModelDb.exportJson(ModelDatabase, ModelFirmware, 1, "2026-12-08"))!!
            val v2 = ModelDb.parseJson(ModelDb.exportJson(ModelDatabase, ModelFirmware, 2, "2026-12-09"))!!
            // 当前内置就是 v1：同版本不换
            assertEquals(false, ModelDb.useIfNewer(v1))
            // v2 换上
            assertEquals(true, ModelDb.useIfNewer(v2))
            assertEquals(2, ModelDb.snapshot.version)
            // 再来同版本/低版本都不换
            assertEquals(false, ModelDb.useIfNewer(v2))
            assertEquals(false, ModelDb.useIfNewer(v1))
        } finally {
            ModelDb.resetToBuiltin()
        }
    }

    @Test
    fun shortBuildLabelFormats() {
        assertEquals("OneUI 8 DZE2", shortBuildLabel("S9280ZHD6DZE2", "8"))
        assertEquals("OneUI 9 EZK1", shortBuildLabel("S9260ZHS6EZK1", "9"))
    }

    @Test
    fun supportLinesGroupFullBuildsByDbVersion() {
        // 无版本行里塞完整构建号：按机型库的版本分组归组转短格式
        val row = FirmwareRow(
            oneUiVersion = null,
            groupLabel = "（无版本行，港版/台版固件）",
            builds = listOf("S9280ZHS6DZE2", "S9280ZCS6DZG1"),
            source = "Root-My-S24",
            level = SupportLevel.TESTED,
        )
        val lines = supportFirmwareLines(row, listOf("SM-S9280"))
        assertEquals(listOf("OneUI 8 DZE2 DZG1"), lines)
    }

    @Test
    fun supportLinesKeepOneUiTokensAndCeSuffix() {
        val row = FirmwareRow(
            oneUiVersion = "9",
            groupLabel = "",
            builds = listOf("OneUI9-EZIF", "OneUI9-EZJ1-CE*"),
            source = "Root-My-S24",
            level = SupportLevel.TESTED,
        )
        val lines = supportFirmwareLines(row, listOf("SM-S9280"))
        assertEquals(listOf("OneUI 9 EZIF EZJ1-CE*"), lines)
    }

    @Test
    fun listedModelsExcludeUnsupportedPerEngine() {
        for (engine in RootEngine.entries) {
            val support = RootSupport.support(engine)
            val listed = support.listedModels
            // 列出的都必须有等级；被丢的都必须是 NONE
            assertTrue(listed.all { it.bestLevel != SupportLevel.NONE })
            assertTrue(
                support.allModels.filter { it !in listed }
                    .all { it.bestLevel == SupportLevel.NONE },
            )
            println(
                "LISTED ${engine.name}: total=${support.allModels.size} " +
                    "listed=${listed.size} dropped=${support.allModels.size - listed.size}",
            )
        }
    }
}
