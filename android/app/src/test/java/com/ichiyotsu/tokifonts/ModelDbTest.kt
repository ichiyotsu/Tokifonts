package com.ichiyotsu.tokifonts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 共享机型库（ModelDb）：导出/解析往返、拒绝口径、版本门禁、读口走当前快照。 */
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
    fun readSitesUseCurrentSnapshot() {
        // 内置快照下：代码归属与固件读口与内置库一致
        val owner = ModelDb.ownerOf("SM-S9260")
        assertNotNull(owner)
        assertEquals("Galaxy S24+", owner!!.model.name)
        assertEquals(ModelRegion.CN, owner.variant.region)
        assertEquals(ModelDatabase.size, ModelDb.models().size)
        assertEquals(ModelFirmware["SM-S9260"], modelFirmware("SM-S9260"))
        assertTrue(modelFirmware("SM-S9260")["9"].orEmpty().any { it.contains("EZK1") })
    }
}
