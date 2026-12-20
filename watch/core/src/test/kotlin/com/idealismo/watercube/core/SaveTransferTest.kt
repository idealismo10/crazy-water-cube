package com.idealismo.watercube.core

import org.json.JSONObject
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SaveTransferTest {

    private fun base64Url(text: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(text.toByteArray(Charsets.UTF_8))

    private val bundle = SaveBundle(
        game = """{"v":3,"size":4,"ranks":[6,null],"variants":["yingtao",null],"buffs":[{"id":"ji-ying-ying","label":"记赢赢·长赢","mult":2,"movesLeft":-1}]}""",
        best = "4096",
        codex = """{"yingtao":2,"meihui":1,"ji":3}""",
    )

    @Test
    fun saveCodeRoundTripsChineseAndEmoji() {
        val code = encodeSaveBundle(bundle)
        assertTrue(code.startsWith("JWC1."))
        assertTrue(Regex("^[A-Za-z0-9._-]+$").matches(code))
        assertEquals(bundle, decodeSaveBundle(code))
        assertEquals(bundle, decodeSaveBundle("\n $code \n"))
        val decoded = decodeSaveBundle(code)
        assertNotNull(decoded)
        assertTrue(decoded.game!!.contains("记赢赢·长赢"))
        val emojiBundle = SaveBundle(
            game = """{"v":3,"note":"疯狂水立方 🌧️"}""",
            best = "0",
            codex = """{"🌧️":1,"sui":2}""",
        )
        val emojiCode = encodeSaveBundle(emojiBundle)
        assertEquals(emojiBundle, decodeSaveBundle(emojiCode))
        assertTrue(decodeSaveBundle(emojiCode)!!.game!!.contains("🌧️"))
    }

    @Test
    fun emptyFieldsRoundTrip() {
        val onlyBest = SaveBundle(game = null, best = "12", codex = null)
        assertEquals(onlyBest, decodeSaveBundle(encodeSaveBundle(onlyBest)))
        val empty = SaveBundle(game = null, best = null, codex = null)
        assertEquals(empty, decodeSaveBundle(encodeSaveBundle(empty)))
        val onlyCodex = SaveBundle(game = null, best = null, codex = "{}")
        assertEquals(onlyCodex, decodeSaveBundle(encodeSaveBundle(onlyCodex)))
    }

    @Test
    fun rejectsBadSaveCodes() {
        val good = encodeSaveBundle(bundle)
        assertNull(decodeSaveBundle(""))
        assertNull(decodeSaveBundle("hello"))
        assertNull(decodeSaveBundle("JWC2.abc"))
        assertNull(decodeSaveBundle("JWC1.not-base64!!"))
        assertNull(decodeSaveBundle(good.slice(0..good.length - 4)))
        assertNull(
            decodeSaveBundle("JWC1." + base64Url("""{"v":1}"""))
        )
        assertNull(
            decodeSaveBundle(
                "JWC1." + base64Url("""{"v":2,"game":null,"best":null,"codex":null}""")
            )
        )
        assertNull(
            decodeSaveBundle(
                "JWC1." + base64Url("""{"v":1,"game":null,"best":"abc","codex":null}""")
            )
        )
        assertNull(
            decodeSaveBundle(
                "JWC1." + base64Url("""{"v":1,"game":null,"best":"1","codex":"[]"}""")
            )
        )
        assertNull(
            decodeSaveBundle(
                "JWC1." + base64Url("""{"v":1,"game":"[]","best":null,"codex":null}""")
            )
        )
        assertNull(
            decodeSaveBundle(
                "JWC1." + base64Url("""{"v":1,"game":null,"best":null}""")
            )
        )
        assertNull(
            decodeSaveBundle(
                "JWC1." + base64Url("""{"v":1,"game":null,"best":null,"codex":"not json"}""")
            )
        )
        assertNull(decodeSaveBundle("JWC1." + base64Url("[]")))
    }

    @Test
    fun summariesMatchWeb() {
        assertEquals("最高分 4096 · 图鉴 3 条", summarizeSaveBundle(bundle))
        assertEquals(
            "最高分 0 · 图鉴 0 条",
            summarizeSaveBundle(SaveBundle(game = null, best = null, codex = null)),
        )
        assertEquals(
            "最高分 0 · 图鉴 0 条",
            summarizeSaveBundle(
                SaveBundle(game = null, best = "not-a-number", codex = """{"bad":0}""")
            ),
        )
        assertEquals(
            "最高分 0 · 图鉴 0 条",
            summarizeSaveBundle(SaveBundle(game = null, best = "0", codex = "nope")),
        )
        assertEquals(
            "最高分 7 · 图鉴 2 条",
            summarizeSaveBundle(
                SaveBundle(game = null, best = "7.9", codex = """{"a":2,"b":0,"c":1}""")
            ),
        )
    }

    @Test
    fun encodePayloadStructureMatchesWeb() {
        val code = encodeSaveBundle(bundle)
        val payload = String(
            Base64.getUrlDecoder().decode(code.removePrefix("JWC1.")),
            Charsets.UTF_8,
        )
        val obj = JSONObject(payload)
        assertEquals(1, obj.getInt("v"))
        assertEquals(bundle.game, obj.getString("game"))
        assertEquals(bundle.best, obj.getString("best"))
        assertEquals(bundle.codex, obj.getString("codex"))
        assertEquals("JWC1.", Content.SAVE_CODE_PREFIX)
    }
}
