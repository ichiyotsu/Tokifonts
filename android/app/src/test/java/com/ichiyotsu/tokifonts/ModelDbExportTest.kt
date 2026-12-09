package com.ichiyotsu.tokifonts

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 共享机型库 JSON 的生成器（modeldb/v1.json）：从内置机型库 + 固件层
 * 导出一份 JSON 写到模块 build 目录，发布到 TokiFontsResource 仓库的
 * `modeldb/v1.json` 供标准版与 Pro 联网共用。导出后自检可解析、规模一致。
 */
class ModelDbExportTest {

    @Test
    fun exportSharedModelDbJson() {
        val json = ModelDb.exportJson(
            models = ModelDatabase,
            firmware = ModelFirmware,
            version = ModelDb.BUILTIN_VERSION,
            updatedAt = "2026-12-08",
        )
        val out = File("build/modeldb/modeldb-v1.json")
        out.parentFile?.mkdirs()
        out.writeText(json)
        assertTrue(out.exists() && out.length() > 0)

        val parsed = ModelDb.parseJson(json)
        assertNotNull(parsed)
        assertEquals(ModelDatabase.size, parsed!!.models.size)
        assertEquals(ModelFirmware.size, parsed.firmware.size)
        println("MODELDB_EXPORTED bytes=${out.length()} models=${parsed.models.size} codes=${parsed.firmware.size}")
    }
}
