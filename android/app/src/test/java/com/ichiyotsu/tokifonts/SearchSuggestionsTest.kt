package com.ichiyotsu.tokifonts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchSuggestionsTest {
    // 只填 searchSuggestions 真正读的字段（name / nameEn / section），其余给空占位。
    private fun family(id: String, name: String, nameEn: String, section: String) = FontFamily(
        id = id,
        name = name,
        nameEn = nameEn,
        group = "brd",
        section = section,
        summary = "",
        license = "",
        alias = "",
        tags = emptyList(),
        status = "",
        statusDetail = "",
        credit = "",
        sources = emptyList(),
        faces = emptyList(),
    )

    private val catalog = Catalog(
        dataVersion = "test",
        mergeNote = "",
        groups = listOf(FontGroup("brd", "品牌主题", "BRD", "")),
        sections = listOf(
            FontSection("apple", "苹果", "brd"),
            FontSection("google", "谷歌", "brd"),
        ),
        families = listOf(
            family("pingfang-sc", "苹方", "PingFang SC", "apple"),
            family("sf-pro", "SF Pro 展示", "SF Pro Display", "apple"),
            family("product-sans", "产品无衬线", "Product Sans", "google"),
        ),
    )

    @Test fun matchesChineseName() {
        val result = searchSuggestions(catalog, "苹方")
        assertEquals(listOf("pingfang-sc"), result.families.map { it.id })
        assertTrue(result.brands.isEmpty())
    }

    @Test fun matchesEnglishNameCaseInsensitive() {
        // 英文名匹配不分大小写：小写、全大写都该命中同一套字体。
        assertEquals(listOf("pingfang-sc"), searchSuggestions(catalog, "pingfang").families.map { it.id })
        assertEquals(listOf("pingfang-sc"), searchSuggestions(catalog, "PINGFANG").families.map { it.id })
    }

    @Test fun matchesBrandNameListsSectionAndItsFamilies() {
        // 品牌名命中是双路的：品牌本身进 brands，它旗下的字体经品牌名也进 families。
        val result = searchSuggestions(catalog, "苹果")
        assertEquals(listOf("apple"), result.brands.map { it.id })
        assertEquals(listOf("pingfang-sc", "sf-pro"), result.families.map { it.id })
    }

    @Test fun emptyQueryReturnsEmpty() {
        assertTrue(searchSuggestions(catalog, "").brands.isEmpty())
        assertTrue(searchSuggestions(catalog, "").families.isEmpty())
        // 只有空白也算空：函数内部先 trim 再判空。
        assertTrue(searchSuggestions(catalog, "   ").families.isEmpty())
    }

    @Test fun noMatchReturnsEmpty() {
        val result = searchSuggestions(catalog, "不存在的字体")
        assertTrue(result.brands.isEmpty())
        assertTrue(result.families.isEmpty())
    }

    @Test fun familyHitsCappedAt12() {
        val many = Catalog(
            dataVersion = "test",
            mergeNote = "",
            groups = catalog.groups,
            sections = catalog.sections,
            families = (1..15).map { family("test-$it", "测试字体$it", "Test Font $it", "google") },
        )
        assertEquals(12, searchSuggestions(many, "测试").families.size)
    }
}
