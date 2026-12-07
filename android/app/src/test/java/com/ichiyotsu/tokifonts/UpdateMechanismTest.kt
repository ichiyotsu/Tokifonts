package com.ichiyotsu.tokifonts

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 更新机制（TokiMusic 式）纯函数测试：版本比较、测试版判定、release 解析、下载进度。 */
class UpdateMechanismTest {
    @Test fun compareVersionsBasics() {
        assertTrue(compareVersions("0.1.0", "0.1.1") > 0)
        assertTrue(compareVersions("0.1.9", "v0.2.0") > 0)
        assertEquals(0, compareVersions("0.1.1", "0.1.1"))
        assertTrue(compareVersions("0.1.1", "0.1.0") < 0)
        // 后缀在比较时忽略（与 TokiMusic 同名函数一致）。
        assertEquals(0, compareVersions("0.1.2", "0.1.2-b1"))
    }

    @Test fun testVersionDetection() {
        assertTrue(isTestVersion("0.2.0-beta1"))
        assertTrue(isTestVersion("0.2.0-alpha2"))
        assertFalse(isTestVersion("0.1.22"))
        assertFalse(isTestVersion("0.2.0-b1"))
    }

    @Test fun parsePicksExactAssetName() {
        val json = JSONObject(
            """
            {"tag_name":"v0.1.12","body":"notes",
             "assets":[
               {"name":"other.apk","browser_download_url":"https://x/other.apk","size":10},
               {"name":"TokiFonts-0.1.12.apk","browser_download_url":"https://x/TokiFonts-0.1.12.apk","size":12345,"digest":"sha256:ABCDEF"}
             ]}
            """.trimIndent(),
        )
        val release = parseLatestRelease(json)!!
        assertEquals("0.1.12", release.version)
        assertEquals("notes", release.notes)
        assertEquals("https://x/TokiFonts-0.1.12.apk", release.apkUrl)
        assertEquals(12345L, release.apkSizeBytes)
        assertEquals("abcdef", release.sha256)
    }

    @Test fun parseFallsBackToAnyApkAndHandlesMissing() {
        val json = JSONObject("""{"tag_name":"v0.1.12","body":"","assets":[{"name":"a.apk","browser_download_url":"https://x/a.apk"}]}""")
        assertEquals("https://x/a.apk", parseLatestRelease(json)!!.apkUrl)
        val noAssets = JSONObject("""{"tag_name":"v0.1.12","body":""}""")
        assertNull(parseLatestRelease(noAssets)!!.apkUrl)
        assertNull(parseLatestRelease(JSONObject("""{"body":""}""")))
        // JSONArray 引用只是确保 org.json 在测试运行时可用，无实际断言用途。
        assertEquals(0, JSONArray().length())
    }

    @Test fun progressFractionAndText() {
        assertNull(downloadProgressFraction(10, 0))
        assertNull(downloadProgressFraction(10, -1))
        assertEquals(0.5f, downloadProgressFraction(50, 100)!!, 0.001f)
        assertEquals(1f, downloadProgressFraction(150, 100)!!, 0.001f)
        assertEquals("50% · 50 B / 100 B", downloadProgressText(50, 100))
        assertEquals("已下载 50 B", downloadProgressText(50, -1))
    }
}
