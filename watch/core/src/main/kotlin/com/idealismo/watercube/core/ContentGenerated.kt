// 自动生成，勿手改。
// 来源：src/game/{config,codex,recipes,lore,meta}.ts、src/ui/save-transfer.ts
// 重新生成：node scripts/export-watch-content.mjs
package com.idealismo.watercube.core

object Content {
    const val GAME_NAME: String = "疯狂水立方"
    const val GAME_VERSION: String = "4.1.1"
    const val GAME_TAGLINE: String = "军 → 赢² → 水³ → Lec → OLD FIVE"
    const val LEGACY_VERSION: String = "2.2.2"
    const val ABOUT_TEXT: String = "疯狂水立方是一款水主题的 2048 合成小游戏：在 4×4 棋盘上上下左右滑动（手机直接滑，电脑用方向键或 WASD），两枚相同的方块相碰就合成更高一级，从「军」一路合到 OLD FIVE，每次合成都加分。\n\n合出 OLD FIVE 只是假通关——词条之间还藏着特殊组合，真正的结局等你自己试出来。词条级方块可以互相合成，触发图鉴收录；稀有度（稀有 / 传说 / 传奇）只影响出现概率与光效，不限制配对，特殊组合还会带来限时得分加成，多个加成乘算叠加。\n\n图鉴收录跨局累积，重新开局不会清空；收集进度、剩下的悬念都放在图鉴里。最多可撤销 20 步；棋局、最高分和外观偏好都保存在本机。\n\n整个游戏是一个单文件网页，断网也能玩，微信里点开即开。"
    const val SAVE_CODE_PREFIX: String = "JWC1."
    const val COLLECTED_FACTOR: Double = 0.45
    const val MIN_WEIGHT: Double = 0.15
    const val PARTNER_BOOST: Double = 3.0
    const val WEIGHT_CAP: Double = 8.0

    val VERSION_NOTES: Map<String, String> = mapOf(
        "4.1.0" to "机制优化",
        "4.1.1" to "电脑端图鉴改版",
    )

    val TIERS: List<Tier> = listOf(
        Tier(id = "jun", label = "军", sup = null, name = "军", points = 2, latin = false),
        Tier(id = "win", label = "赢", sup = "²", name = "赢²", points = 4, latin = false),
        Tier(id = "water", label = "水", sup = "³", name = "水³", points = 8, latin = false),
        Tier(id = "lec", label = "Lec", sup = null, name = "Lec", points = 16, latin = true),
        Tier(id = "liu", label = "OLD FIVE", sup = null, name = "OLD FIVE", points = 32, latin = true),
    )

    val DEFAULT_SPAWN: List<SpawnRule> = listOf(
        SpawnRule(rank = 0, weight = 9.0),
        SpawnRule(rank = 1, weight = 1.0),
    )

    val CODEX_ENTRIES: List<CodexEntry> = listOf(
        CodexEntry(id = "sui", name = "隋", rarity = "rare", kind = null, ring = false, tileName = null, recipe = "+军", weight = 6.0, hue = 202, hue2 = 216, mythic = false),
        CodexEntry(id = "eyu-qi", name = "鳄鱼鳍", rarity = "rare", kind = null, ring = false, tileName = null, recipe = null, weight = 3.0, hue = 162, hue2 = 176, mythic = false),
        CodexEntry(id = "sui-ring", name = "隋圆", rarity = "rare", kind = null, ring = true, tileName = "隋", recipe = "+军", weight = 2.0, hue = 222, hue2 = 236, mythic = false),
        CodexEntry(id = "eyu-shi-jun", name = "鳄食菌", rarity = "legend", kind = null, ring = false, tileName = null, recipe = null, weight = 1.2, hue = 130, hue2 = 146, mythic = false),
        CodexEntry(id = "ji", name = "记", rarity = "legend", kind = null, ring = false, tileName = null, recipe = null, weight = 0.8, hue = 258, hue2 = 272, mythic = false),
        CodexEntry(id = "bayi", name = "八一", rarity = "rare", kind = null, ring = false, tileName = null, recipe = null, weight = 2.0, hue = 8, hue2 = 350, mythic = false),
        CodexEntry(id = "hongmei", name = "红梅", rarity = "rare", kind = null, ring = false, tileName = null, recipe = null, weight = 2.0, hue = 344, hue2 = 330, mythic = false),
        CodexEntry(id = "jinshan", name = "金山", rarity = "rare", kind = null, ring = false, tileName = null, recipe = null, weight = 2.0, hue = 44, hue2 = 54, mythic = false),
        CodexEntry(id = "fuli", name = "浮力", rarity = "rare", kind = null, ring = false, tileName = null, recipe = null, weight = 2.0, hue = 184, hue2 = 170, mythic = false),
        CodexEntry(id = "li", name = "Li", rarity = "rare", kind = null, ring = false, tileName = null, recipe = null, weight = 2.0, hue = 306, hue2 = 322, mythic = false),
        CodexEntry(id = "na", name = "Na", rarity = "rare", kind = null, ring = false, tileName = null, recipe = null, weight = 2.0, hue = 46, hue2 = 34, mythic = false),
        CodexEntry(id = "xiaoming", name = "小明", rarity = "rare", kind = null, ring = false, tileName = null, recipe = null, weight = 2.0, hue = 238, hue2 = 220, mythic = false),
        CodexEntry(id = "yanzi", name = "燕子", rarity = "rare", kind = null, ring = false, tileName = null, recipe = null, weight = 2.0, hue = 208, hue2 = 190, mythic = false),
        CodexEntry(id = "doubao", name = "豆包AI", rarity = "rare", kind = null, ring = false, tileName = null, recipe = null, weight = 2.0, hue = 270, hue2 = 250, mythic = false),
        CodexEntry(id = "biao", name = "彪", rarity = "rare", kind = null, ring = false, tileName = null, recipe = "+水³", weight = 2.0, hue = 22, hue2 = 352, mythic = false),
        CodexEntry(id = "huicheng", name = "会成", rarity = "rare", kind = null, ring = false, tileName = null, recipe = null, weight = 2.0, hue = 142, hue2 = 122, mythic = false),
        CodexEntry(id = "xiaoyu", name = "🌧️", rarity = "rare", kind = null, ring = false, tileName = null, recipe = null, weight = 2.0, hue = 250, hue2 = 230, mythic = false),
        CodexEntry(id = "gang", name = "钢", rarity = "rare", kind = null, ring = false, tileName = null, recipe = "+隋", weight = 2.0, hue = 206, hue2 = 194, mythic = false),
        CodexEntry(id = "weihai", name = "威海", rarity = "rare", kind = null, ring = false, tileName = null, recipe = null, weight = 2.0, hue = 190, hue2 = 174, mythic = false),
        CodexEntry(id = "dingjian", name = "钉剑", rarity = "rare", kind = null, ring = false, tileName = null, recipe = null, weight = 2.0, hue = 32, hue2 = 48, mythic = false),
        CodexEntry(id = "junzhu", name = "君竹", rarity = "rare", kind = null, ring = false, tileName = null, recipe = null, weight = 2.0, hue = 116, hue2 = 96, mythic = false),
        CodexEntry(id = "chenglong", name = "成龙", rarity = "rare", kind = null, ring = false, tileName = null, recipe = null, weight = 2.0, hue = 2, hue2 = 346, mythic = false),
        CodexEntry(id = "batian", name = "霸天", rarity = "rare", kind = null, ring = false, tileName = null, recipe = null, weight = 2.0, hue = 280, hue2 = 260, mythic = false),
        CodexEntry(id = "neng", name = "能", rarity = "rare", kind = null, ring = false, tileName = null, recipe = null, weight = 2.0, hue = 170, hue2 = 150, mythic = false),
        CodexEntry(id = "zhaoyiming", name = "赵一鸣", rarity = "rare", kind = null, ring = false, tileName = null, recipe = null, weight = 2.0, hue = 38, hue2 = 54, mythic = false),
        CodexEntry(id = "sudailiao", name = "塑料袋", rarity = "rare", kind = null, ring = false, tileName = null, recipe = null, weight = 2.0, hue = 216, hue2 = 200, mythic = false),
        CodexEntry(id = "zuolun", name = "左轮", rarity = "rare", kind = null, ring = false, tileName = null, recipe = null, weight = 2.0, hue = 218, hue2 = 202, mythic = false),
        CodexEntry(id = "yu-zi", name = "鱼籽", rarity = "rare", kind = null, ring = false, tileName = null, recipe = null, weight = 2.0, hue = 16, hue2 = 30, mythic = false),
        CodexEntry(id = "he-si", name = "何思", rarity = "rare", kind = null, ring = false, tileName = null, recipe = null, weight = 2.0, hue = 248, hue2 = 232, mythic = false),
        CodexEntry(id = "meihui", name = "煤灰", rarity = "legend", kind = null, ring = false, tileName = null, recipe = null, weight = 1.0, hue = 218, hue2 = 200, mythic = false),
        CodexEntry(id = "zhaojun", name = "昭君", rarity = "legend", kind = null, ring = false, tileName = null, recipe = null, weight = 1.0, hue = 350, hue2 = 22, mythic = false),
        CodexEntry(id = "xiangjun", name = "象郡", rarity = "rare", kind = null, ring = false, tileName = null, recipe = null, weight = 2.0, hue = 36, hue2 = 24, mythic = false),
        CodexEntry(id = "xiaofeng", name = "小风", rarity = "legend", kind = null, ring = false, tileName = null, recipe = null, weight = 1.0, hue = 190, hue2 = 170, mythic = false),
    )

    val MYTH_ENTRIES: List<CodexEntry> = listOf(
        CodexEntry(id = "yingtao", name = "🍒", rarity = "myth", kind = null, ring = false, tileName = null, recipe = null, weight = 1.0, hue = 344, hue2 = 352, mythic = false),
        CodexEntry(id = "jiasheng", name = "假生", rarity = "myth", kind = null, ring = false, tileName = null, recipe = null, weight = 1.0, hue = 42, hue2 = 30, mythic = false),
        CodexEntry(id = "666", name = "666", rarity = "myth", kind = null, ring = false, tileName = null, recipe = null, weight = 1.0, hue = 28, hue2 = 48, mythic = false),
        CodexEntry(id = "hongying", name = "红鹰", rarity = "myth", kind = null, ring = false, tileName = null, recipe = null, weight = 1.0, hue = 12, hue2 = 350, mythic = false),
        CodexEntry(id = "wangxuedi", name = "王雪地", rarity = "myth", kind = null, ring = false, tileName = null, recipe = null, weight = 1.0, hue = 205, hue2 = 188, mythic = false),
        CodexEntry(id = "zhongshu", name = "种树", rarity = "myth", kind = null, ring = false, tileName = null, recipe = null, weight = 1.0, hue = 128, hue2 = 108, mythic = false),
        CodexEntry(id = "guojing", name = "国晶", rarity = "myth", kind = null, ring = false, tileName = null, recipe = null, weight = 1.0, hue = 260, hue2 = 240, mythic = false),
        CodexEntry(id = "chuncheng", name = "春橙", rarity = "myth", kind = null, ring = false, tileName = null, recipe = null, weight = 1.0, hue = 18, hue2 = 36, mythic = false),
        CodexEntry(id = "xuehong", name = "雪红", rarity = "myth", kind = null, ring = false, tileName = null, recipe = null, weight = 1.0, hue = 352, hue2 = 334, mythic = false),
    )

    val PRODUCTS: Map<String, SpecialProduct> = linkedMapOf(
        "sui-jun" to SpecialProduct(entry = CodexEntry(id = "sui-jun", name = "水军", rarity = "rare", kind = "special", ring = false, tileName = null, recipe = null, weight = 1.0, hue = 208, hue2 = 184, mythic = false), points = 64, buff = BuffDef(id = "sui-jun", label = "水军·蓄水", mult = 2.0, moves = 8), trueWin = false, revealAfter = null),
        "sui-jun-ring" to SpecialProduct(entry = CodexEntry(id = "sui-jun-ring", name = "隋军隋圆", rarity = "legend", kind = "special", ring = false, tileName = null, recipe = null, weight = 1.0, hue = 232, hue2 = 260, mythic = false), points = 128, buff = BuffDef(id = "sui-jun-ring", label = "隋军隋圆·洪峰", mult = 3.0, moves = 12), trueWin = false, revealAfter = null),
        "shui-gang" to SpecialProduct(entry = CodexEntry(id = "shui-gang", name = "水缸", rarity = "legend", kind = "special", ring = false, tileName = null, recipe = null, weight = 1.0, hue = 172, hue2 = 200, mythic = false), points = 128, buff = BuffDef(id = "shui-gang", label = "水缸·盛水", mult = 2.0, moves = 8), trueWin = false, revealAfter = null),
        "ji-ying-ying" to SpecialProduct(entry = CodexEntry(id = "ji-ying-ying", name = "记赢赢", rarity = "legend", kind = "special", ring = false, tileName = null, recipe = null, weight = 1.0, hue = 292, hue2 = 264, mythic = true), points = 256, buff = BuffDef(id = "ji-ying-ying", label = "记赢赢·长赢", mult = 2.0, moves = -1), trueWin = true, revealAfter = null),
        "lina" to SpecialProduct(entry = CodexEntry(id = "lina", name = "李娜", rarity = "legend", kind = "special", ring = false, tileName = null, recipe = null, weight = 1.0, hue = 46, hue2 = 68, mythic = false), points = 128, buff = BuffDef(id = "lina", label = "李娜·夺冠", mult = 2.0, moves = 8), trueWin = false, revealAfter = null),
        "miao" to SpecialProduct(entry = CodexEntry(id = "miao", name = "妙", rarity = "legend", kind = "special", ring = false, tileName = null, recipe = null, weight = 1.0, hue = 304, hue2 = 336, mythic = false), points = 128, buff = BuffDef(id = "miao", label = "妙·藏庙", mult = 2.0, moves = 10), trueWin = false, revealAfter = null),
        "ji-hui-cheng" to SpecialProduct(entry = CodexEntry(id = "ji-hui-cheng", name = "记会成", rarity = "legend", kind = "special", ring = false, tileName = null, recipe = null, weight = 1.0, hue = 288, hue2 = 308, mythic = false), points = 256, buff = BuffDef(id = "ji-hui-cheng", label = "记会成·必成", mult = 2.0, moves = 10), trueWin = false, revealAfter = "ji-ying-ying"),
    )

    val SPECIALS: List<CodexEntry> = listOf(
        CodexEntry(id = "sui-jun", name = "水军", rarity = "rare", kind = "special", ring = false, tileName = null, recipe = null, weight = 1.0, hue = 208, hue2 = 184, mythic = false),
        CodexEntry(id = "sui-jun-ring", name = "隋军隋圆", rarity = "legend", kind = "special", ring = false, tileName = null, recipe = null, weight = 1.0, hue = 232, hue2 = 260, mythic = false),
        CodexEntry(id = "shui-gang", name = "水缸", rarity = "legend", kind = "special", ring = false, tileName = null, recipe = null, weight = 1.0, hue = 172, hue2 = 200, mythic = false),
        CodexEntry(id = "ji-ying-ying", name = "记赢赢", rarity = "legend", kind = "special", ring = false, tileName = null, recipe = null, weight = 1.0, hue = 292, hue2 = 264, mythic = true),
        CodexEntry(id = "lina", name = "李娜", rarity = "legend", kind = "special", ring = false, tileName = null, recipe = null, weight = 1.0, hue = 46, hue2 = 68, mythic = false),
        CodexEntry(id = "miao", name = "妙", rarity = "legend", kind = "special", ring = false, tileName = null, recipe = null, weight = 1.0, hue = 304, hue2 = 336, mythic = false),
        CodexEntry(id = "ji-hui-cheng", name = "记会成", rarity = "legend", kind = "special", ring = false, tileName = null, recipe = null, weight = 1.0, hue = 288, hue2 = 308, mythic = false),
    )

    val RECIPES: List<Recipe> = listOf(
        Recipe(a = TileMatcher.Variant("sui"), b = TileMatcher.Rank(0), product = "sui-jun"),
        Recipe(a = TileMatcher.Variant("sui-ring"), b = TileMatcher.Rank(0), product = "sui-jun-ring"),
        Recipe(a = TileMatcher.Variant("sui"), b = TileMatcher.Variant("gang"), product = "shui-gang"),
        Recipe(a = TileMatcher.Variant("li"), b = TileMatcher.Variant("na"), product = "lina"),
        Recipe(a = TileMatcher.Variant("biao"), b = TileMatcher.Rank(2), product = "miao"),
        Recipe(a = TileMatcher.Variant("ji"), b = TileMatcher.Rank(1), product = "ji-ying-ying"),
        Recipe(a = TileMatcher.Variant("ji-ying-ying"), b = TileMatcher.Variant("huicheng"), product = "ji-hui-cheng"),
    )

    val MYTH_RECIPES: List<MythRecipe> = listOf(
        MythRecipe(a = TileMatcher.Variant("ji-ying-ying"), b = TileMatcher.Variant("ji-ying-ying"), revealAfter = "ji-ying-ying"),
    )

    val RARITIES: Map<String, Rarity> = linkedMapOf(
        "common" to Rarity(id = "common", label = "普通", short = "普", color = "#8aa2b4"),
        "rare" to Rarity(id = "rare", label = "稀有", short = "稀", color = "#8ca6bc"),
        "legend" to Rarity(id = "legend", label = "传说", short = "传", color = "#c3a675"),
        "myth" to Rarity(id = "myth", label = "传奇", short = "奇", color = "#c1903f"),
    )

    val LORE: Map<String, String> = linkedMapOf(
        "666" to "“老师咋还不更新呢”",
        "eyu-qi" to "鳄鱼怎么会有鳍呢",
        "sui-ring" to "圆和隋是什么意思",
        "eyu-shi-jun" to "鳄鱼怎么会食菌呢",
        "ji" to "记下来！",
        "bayi" to "军旗升起的日子",
        "hongmei" to "唯有梅花扑鼻香",
        "jinshan" to "似乎很富有",
        "fuli" to "重要的物理知识点",
        "li" to "一种元素",
        "na" to "一种元素",
        "xiaoming" to "我在数学题里总看见你",
        "yanzi" to "可曾拍过什么全城热恋",
        "doubao" to "我代码可不是用豆包写的嗷",
        "biao" to "彪！",
        "huicheng" to "会成吗？",
        "xiaoyu" to "这雨似乎不大\n这是小雨啊",
        "gang" to "一种金属",
        "weihai" to "一个地名",
        "dingjian" to "钉子怎么能做剑？",
        "junzhu" to "竹子中的皇帝是吗",
        "chenglong" to "香港著名演艺明星",
        "batian" to "所有人给我站一边！",
        "neng" to "大黑能是谁",
        "zhaoyiming" to "好想来购物袋怎么说",
        "sudailiao" to "赵一鸣他家怎么说",
        "zuolun" to "很优秀的武器",
        "yu-zi" to "似乎很适合做酱",
        "he-si" to "牛何之？",
        "meihui" to "煤炭的灰",
        "zhaojun" to "昭君出塞",
        "xiangjun" to "以为桂林、象郡",
        "xiaofeng" to "这风不大啊",
        "yingtao" to "“樱桃小姐”",
        "jiasheng" to "“花十二年”",
        "hongying" to "“你给我买糖吃”",
        "wangxuedi" to "“干掉21班！”",
        "zhongshu" to "“干掉一班！”（物理意义上）",
        "guojing" to "“也没啥退步空间了”",
        "chuncheng" to "“有些孩子啊”",
        "xuehong" to "“我认识个雪峰”",
        "sui-jun" to "水里的军队",
        "sui-jun-ring" to "666 一家齐上了",
        "shui-gang" to "一种容器",
        "ji-ying-ying" to "记才会赢！",
        "miao" to "庄宗受而藏之于庙",
        "ji-hui-cheng" to "记了就会成",
    )

    val LEGACY_MISLABELED_MYTH_IDS: List<String> = listOf(
        "meihui",
        "zhaojun",
        "xiangjun",
        "xiaofeng",
    )

    val DEFAULT_CONFIG: GameConfig = GameConfig(
        size = 4,
        tiers = TIERS,
        spawn = DEFAULT_SPAWN,
        winRank = 4,
        undoLimit = 20,
        storageKey = "jun2048",
        codex = CodexConfig(
            entries = CODEX_ENTRIES,
            points = 64,
            specials = SPECIALS,
            myths = MYTH_ENTRIES,
            mythPoints = 512,
        ),
        codexRank = 5,
        mythRank = 6,
        maxRank = 6,
        tiersSignature = "jun|win|water|lec|liu",
    )
}
