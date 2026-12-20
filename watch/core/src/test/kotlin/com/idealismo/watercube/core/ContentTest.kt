package com.idealismo.watercube.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ContentTest {

    private val config = Content.DEFAULT_CONFIG

    @Test
    fun defaultConfigMatchesWeb() {
        assertEquals("疯狂水立方", Content.GAME_NAME)
        assertEquals("4.1.1", Content.GAME_VERSION)
        assertEquals("军 → 赢² → 水³ → Lec → OLD FIVE", Content.GAME_TAGLINE)
        assertEquals("2.2.2", Content.LEGACY_VERSION)
        assertEquals("JWC1.", Content.SAVE_CODE_PREFIX)
        assertEquals("机制优化", Content.VERSION_NOTES["4.1.0"])
        assertEquals("电脑端图鉴改版", Content.VERSION_NOTES["4.1.1"])
        assertEquals(0.45, Content.COLLECTED_FACTOR)
        assertEquals(0.15, Content.MIN_WEIGHT)
        assertEquals(3.0, Content.PARTNER_BOOST)
        assertEquals(8.0, Content.WEIGHT_CAP)
        assertEquals(4, config.size)
        assertEquals(4, config.winRank)
        assertEquals(20, config.undoLimit)
        assertEquals("jun2048", config.storageKey)
        assertEquals(5, config.codexRank)
        assertEquals(6, config.mythRank)
        assertEquals(6, config.maxRank)
        assertEquals("jun|win|water|lec|liu", config.tiersSignature)
        assertEquals(listOf("jun", "win", "water", "lec", "liu"), Content.TIERS.map { it.id })
        assertEquals(listOf("军", "赢²", "水³", "Lec", "OLD FIVE"), Content.TIERS.map { it.name })
        assertEquals(listOf(2, 4, 8, 16, 32), Content.TIERS.map { it.points })
        assertEquals(listOf("赢", "Lec", "OLD FIVE"), listOf(1, 3, 4).map { Content.TIERS[it].label })
        assertTrue(Content.TIERS[3].latin)
        assertTrue(Content.TIERS[4].latin)
        assertFalse(Content.TIERS[0].latin)
        assertEquals(listOf(SpawnRule(0, 9.0), SpawnRule(1, 1.0)), config.spawn)
        assertEquals(64, config.codex!!.points)
        assertEquals(512, config.codex!!.mythPoints)
        assertTrue(Content.ABOUT_TEXT.contains("疯狂水立方"))
        assertTrue(Content.ABOUT_TEXT.contains("\n\n"))
    }

    @Test
    fun codexScaleWeightsAndRarities() {
        val codex = config.codex!!
        assertEquals(33, codex.entries.size)
        assertEquals(7, codex.specials.size)
        assertEquals(9, codex.myths.size)
        assertEquals(49, allEntries(config).size)
        assertEquals(33, Content.CODEX_ENTRIES.size)
        assertEquals(9, Content.MYTH_ENTRIES.size)
        assertEquals(7, Content.SPECIALS.size)
        assertEquals(7, Content.PRODUCTS.size)
        assertEquals(7, Content.RECIPES.size)
        assertEquals(1, Content.MYTH_RECIPES.size)
        assertEquals(7, Content.SPECIALS.size)
        assertEquals(
            Content.SPECIALS.map { it.id },
            Content.PRODUCTS.values.map { it.entry.id },
        )

        val weightTotal = codex.entries.sumOf { it.weight }
        assertEquals(66.0, weightTotal)
        assertEquals(6.0, entryById(config, "sui")!!.weight)
        assertEquals(0.8, entryById(config, "ji")!!.weight)
        assertEquals(1.2, entryById(config, "eyu-shi-jun")!!.weight)

        for (entry in codex.entries) {
            assertTrue(entry.rarity == "rare" || entry.rarity == "legend", entry.id)
        }
        assertEquals("rare", entryById(config, "sui")!!.rarity)
        assertEquals("rare", entryById(config, "xiangjun")!!.rarity)
        assertEquals("legend", entryById(config, "meihui")!!.rarity)
        assertEquals("legend", entryById(config, "zhaojun")!!.rarity)
        assertEquals("legend", entryById(config, "xiaofeng")!!.rarity)
        for (id in listOf("meihui", "zhaojun", "xiangjun", "xiaofeng")) {
            assertTrue(codex.entries.any { it.id == id }, "$id 应在普通抽取池")
            assertFalse(codex.myths.any { it.id == id }, "$id 不应在传奇池")
        }
        for (entry in codex.myths) {
            assertEquals("myth", entry.rarity, entry.id)
            assertEquals(1.0, entry.weight, entry.id)
        }
        assertEquals(
            listOf("meihui", "zhaojun", "xiangjun", "xiaofeng"),
            Content.LEGACY_MISLABELED_MYTH_IDS,
        )
        assertEquals("special", entryById(config, "sui-jun")!!.kind)
        assertNull(entryById(config, "sui")!!.kind)
        assertEquals("隋", entryById(config, "sui-ring")!!.tileName)
        assertTrue(entryById(config, "sui-ring")!!.ring)
        assertTrue(entryById(config, "ji-ying-ying")!!.mythic)

        assertEquals(listOf("common", "rare", "legend", "myth"), Content.RARITIES.keys.toList())
        assertEquals("稀有", Content.RARITIES["rare"]!!.label)
        assertEquals("传", Content.RARITIES["legend"]!!.short)
        assertEquals("#c1903f", Content.RARITIES["myth"]!!.color)
    }

    @Test
    fun specialProductsMatchWeb() {
        val suiJun = specialProduct("sui-jun")!!
        assertEquals("水军", suiJun.entry.name)
        assertEquals(5, config.codexRank)
        assertEquals(64, suiJun.points)
        assertEquals(BuffDef("sui-jun", "水军·蓄水", 2.0, 8), suiJun.buff)
        assertFalse(suiJun.trueWin)
        assertNull(suiJun.revealAfter)

        val suiJunRing = specialProduct("sui-jun-ring")!!
        assertEquals("隋军隋圆", suiJunRing.entry.name)
        assertEquals(128, suiJunRing.points)
        assertEquals("legend", suiJunRing.entry.rarity)
        assertEquals(BuffDef("sui-jun-ring", "隋军隋圆·洪峰", 3.0, 12), suiJunRing.buff)

        val shuiGang = specialProduct("shui-gang")!!
        assertEquals("水缸", shuiGang.entry.name)
        assertEquals(128, shuiGang.points)
        assertEquals(BuffDef("shui-gang", "水缸·盛水", 2.0, 8), shuiGang.buff)

        val jiYingYing = specialProduct("ji-ying-ying")!!
        assertEquals("记赢赢", jiYingYing.entry.name)
        assertEquals(256, jiYingYing.points)
        assertEquals(BuffDef("ji-ying-ying", "记赢赢·长赢", 2.0, -1), jiYingYing.buff)
        assertTrue(jiYingYing.trueWin)
        assertTrue(jiYingYing.entry.mythic)

        val lina = specialProduct("lina")!!
        assertEquals("李娜", lina.entry.name)
        assertEquals(128, lina.points)
        assertEquals(BuffDef("lina", "李娜·夺冠", 2.0, 8), lina.buff)

        val miao = specialProduct("miao")!!
        assertEquals("妙", miao.entry.name)
        assertEquals(128, miao.points)
        assertEquals(BuffDef("miao", "妙·藏庙", 2.0, 10), miao.buff)

        val jiHuiCheng = specialProduct("ji-hui-cheng")!!
        assertEquals("记会成", jiHuiCheng.entry.name)
        assertEquals(256, jiHuiCheng.points)
        assertEquals(BuffDef("ji-hui-cheng", "记会成·必成", 2.0, 10), jiHuiCheng.buff)
        assertEquals("ji-ying-ying", jiHuiCheng.revealAfter)
        assertFalse(jiHuiCheng.trueWin)

        assertNull(specialProduct(null))
        assertNull(specialProduct("nope"))
        assertEquals("ji-ying-ying", Content.MYTH_RECIPES[0].revealAfter)
    }

    @Test
    fun loreMatchesWeb() {
        assertEquals("", loreOf("sui"))
        assertEquals("", loreOf("lina"))
        assertEquals("", loreOf("not-exist"))
        assertEquals("这雨似乎不大\n这是小雨啊", loreOf("xiaoyu"))
        assertEquals("彪！", loreOf("biao"))
        assertEquals("会成吗？", loreOf("huicheng"))
        assertEquals("一种容器", loreOf("shui-gang"))
        assertEquals("水里的军队", loreOf("sui-jun"))
        assertEquals("记了就会成", loreOf("ji-hui-cheng"))
        assertEquals("“樱桃小姐”", loreOf("yingtao"))
        assertEquals("“我认识个雪峰”", loreOf("xuehong"))
        for (entry in allEntries(config)) {
            if (entry.id == "sui" || entry.id == "lina") continue
            assertTrue(loreOf(entry.id).isNotEmpty(), "${entry.id} 缺解释")
        }
    }

    @Test
    fun derivedLookupsAndHues() {
        assertEquals(Content.CODEX_ENTRIES, config.codex!!.entries)
        assertEquals(Content.CODEX_ENTRIES + Content.SPECIALS + Content.MYTH_ENTRIES, allEntries(config))
        assertEquals(Content.MYTH_ENTRIES, mythEntries(config))
        assertNotNull(entryById(config, "sui"))
        assertNotNull(entryById(config, "lina"))
        assertNotNull(entryById(config, "yingtao"))
        assertNull(entryById(config, "nope"))

        assertEquals(202 to 216, huesOf(entryById(config, "sui"), Content.CODEX_ENTRIES, "sui"))
        assertEquals(292 to 264, huesOf(specialProduct("ji-ying-ying")!!.entry, Content.CODEX_ENTRIES, "ji-ying-ying"))
        assertEquals(186 to 220, huesOf(null, Content.CODEX_ENTRIES, "zzz"))

        val synthetic = listOf(
            CodexEntry(id = "a", name = "a", rarity = "rare"),
            CodexEntry(id = "b", name = "b", rarity = "rare", hue = 10, hue2 = 20),
        )
        assertEquals(196 to 230, huesOf(synthetic[0], synthetic, "a"))
        assertEquals(10 to 20, huesOf(synthetic[1], synthetic, "b"))

        assertTrue(isCodexRank(config, 5))
        assertFalse(isCodexRank(config, 6))
        assertTrue(isMythRank(config, 6))
        assertFalse(isMythRank(config, 5))
        assertTrue(isVariantRank(config, 5))
        assertTrue(isVariantRank(config, 6))
        assertFalse(isVariantRank(config, 4))
    }
}
