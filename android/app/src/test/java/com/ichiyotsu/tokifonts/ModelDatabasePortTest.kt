package com.ichiyotsu.tokifonts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 自建机型库移植（Main 完成版 → Pro）与固件选择三级下钻的纯逻辑测试：
 * 代码归属、固件层、系列映射与地区代码分组。
 */
class ModelDatabasePortTest {

    @Test fun userDeviceResolvesToChinaVariant() {
        val owner = ModelDatabaseByCode["SM-S9260"]
        assertEquals("Galaxy S24+", owner?.model?.name)
        assertEquals(ModelRegion.CN, owner?.variant?.region)
        assertEquals("Galaxy S24+", RootSupport.marketingName("SM-S9260"))
    }

    @Test fun firmwareLayerHasUserDeviceBuilds() {
        val firmware = modelFirmware("SM-S9260")
        assertTrue(firmware.keys.contains("9"))
        assertTrue(firmware.getValue("9").contains("S9260ZHS6EZK1"))
        // S24 系出厂 One UI 6.1，固件层应含 6.1 分组。
        assertTrue(firmware.keys.contains("6.1"))
    }

    @Test fun pickerSeriesMapping() {
        fun model(name: String) = ModelDatabase.first { it.name == name }
        assertEquals("S24 系", pickerSeriesOf(model("Galaxy S24+")))
        assertEquals("S25 系", pickerSeriesOf(model("Galaxy S25 FE")))
        assertEquals("S26 系", pickerSeriesOf(model("Galaxy S26 Ultra")))
        assertEquals("Z Fold", pickerSeriesOf(model("Galaxy Z Fold 7")))
        assertEquals("Z Fold", pickerSeriesOf(model("Galaxy Z Fold 8 Ultra")))
        assertEquals("Z Flip", pickerSeriesOf(model("Galaxy Z Flip 8")))
        assertEquals("其他", pickerSeriesOf(model("Galaxy Tab S9")))
    }

    @Test fun regionCodeGroupsDedupesSharedCodes() {
        // 0 系代码被国行/港版/台版共用：分组后只出现一次、地区标签合并三者。
        val model = ModelDatabase.first { it.name == "Galaxy S24+" }
        val groups = regionCodeGroups(model)
        val zero = groups.first { it.code == "SM-S9260" }
        assertEquals(listOf("国行", "港版", "台版"), zero.regionLabels)
        assertEquals(groups.size, groups.map { it.code }.distinct().size)
        // 美版 U 与 U1 同属一个变体，代码并列在同一组里各一行。
        assertTrue(groups.any { it.code == "SM-S926U" })
        assertTrue(groups.any { it.code == "SM-S926U1" })
    }

    @Test fun everySupportCodeHasIdentity() {
        // 机型支持条目里的每个代码都应在机型库里有身份（库是身份权威来源）。
        val missing = RootSupport.ENGINES.flatMap { it.allModels }
            .flatMap { it.allCodes }
            .filter { ModelDatabaseByCode[it] == null }
            .distinct()
        assertTrue("机型库缺失代码: $missing", missing.isEmpty())
    }
}
