package com.ichiyotsu.tokifonts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ZfontReleasesTest {
    private fun asset(name: String) = ToolReleaseAsset(name, "https://example.com/$name", 1L)
    private fun release(tag: String, vararg assets: String) =
        ToolRelease(tag, tag, "https://example.com/$tag", assets.map(::asset))

    private val zfontRelease = release(
        "zFont",
        "zfont_latest.apk",
        "zfont_v3.9.2.3-sideload-release.apk",
        "zfont_v3.9.2.4-sideload-release.apk",
        "zfont_v3.9.2.5-sideload-release.apk",
    )
    private val zalaxyRelease = release("Zalaxy", "latest.apk", "zalaxy_v0.0.1-release.apk")
    private val zyperRelease = release("Zyper", "Zyper_1.0.1.apk")

    @Test
    fun arrangePutsZfontReleaseFirst() {
        val arranged = arrangeToolReleases("zfont", listOf(zalaxyRelease, zfontRelease, zyperRelease))
        assertEquals(listOf("zFont", "Zalaxy", "Zyper"), arranged.map { it.tag })
    }

    @Test
    fun arrangeIsIdentityForOtherTools() {
        val input = listOf(zalaxyRelease, zfontRelease)
        assertEquals(input, arrangeToolReleases("samfonts", input))
    }

    @Test
    fun visibleAssetsDropOnlyLatestForZfont() {
        val names = visibleToolReleaseAssets("zfont", zfontRelease).map { it.name }
        assertEquals(
            listOf(
                "zfont_v3.9.2.3-sideload-release.apk",
                "zfont_v3.9.2.4-sideload-release.apk",
                "zfont_v3.9.2.5-sideload-release.apk",
            ),
            names,
        )
    }

    @Test
    fun visibleAssetsUnchangedElsewhere() {
        assertEquals(zfontRelease.assets, visibleToolReleaseAssets("samfonts", zfontRelease))
        // zFont 工具的其他 Release（如 Zalaxy）资产原样，伴侣包照常可下载。
        assertEquals(zalaxyRelease.assets, visibleToolReleaseAssets("zfont", zalaxyRelease))
    }

    @Test
    fun companionIntrosOnlyForTheThreeCompanions() {
        assertTrue(zfontCompanionIntro("zfont", zalaxyRelease)?.contains("三星") == true)
        assertTrue(zfontCompanionIntro("zfont", zyperRelease)?.contains("小米") == true)
        assertTrue(zfontCompanionIntro("zfont", release("Scamsung", "ScamsungFonts.apk"))?.contains("Shizuku") == true)
        assertNull(zfontCompanionIntro("zfont", zfontRelease))
        assertNull(zfontCompanionIntro("zfont", release("zFile", "zFile_1.0.7.apk")))
        assertNull(zfontCompanionIntro("samfonts", zalaxyRelease))
    }
}
