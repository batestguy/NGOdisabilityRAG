package ng.drlca.mobile

import ng.drlca.mobile.data.AppLanguage
import ng.drlca.mobile.data.BertWordPieceTokenizer
import ng.drlca.mobile.data.OnDeviceVectorStore
import ng.drlca.mobile.ui.I18n
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class OfflineRepositoryTest {

    private fun assetFile(relPath: String): File {
        val candidates = listOf(
            File("src/main/assets/$relPath"),
            File("app/src/main/assets/$relPath")
        )
        return candidates.firstOrNull { it.exists() }
            ?: throw AssertionError("Asset not found: $relPath (cwd=${File(".").absolutePath})")
    }

    @Test
    fun ngoAssetsHaveDracFirstAndNoRemovedWhatsapp() {
        val raw = assetFile("ngo_verified.json").readText(Charsets.UTF_8)
        val json = JSONObject(raw)
        val ngos = json.getJSONArray("ngos")
        assertTrue("Expected at least 21 NGO rows (DRAC + 20 orgs)", ngos.length() >= 21)
        val first = ngos.getJSONObject(0)
        assertEquals("08000-3000-100", first.getString("phone"))
        assertTrue(first.getBoolean("is_helpline"))
        assertFalse("Removed WhatsApp number leaked!", raw.contains("\"08000-3000-10\""))
    }

    @Test
    fun wordPieceTokenizerMatchesExpectedBertIds() {
        val vocabFile = assetFile("vectorstore/vocab.txt")
        val tokenizer = vocabFile.inputStream().use {
            BertWordPieceTokenizer.fromStream(it, maxLength = 128)
        }
        val enc = tokenizer.encode("Can my employer refuse to hire me because I'm blind?")
        assertEquals(101L, enc.inputIds.first()) // [CLS]
        assertEquals(102L, enc.inputIds.last())  // [SEP]
        assertEquals(enc.inputIds.size, enc.attentionMask.size)
        assertTrue(enc.inputIds.contains(2064L))  // "can"
        assertTrue(enc.inputIds.contains(11194L)) // "employer"
        assertTrue(enc.inputIds.contains(10887L)) // "hire"
    }

    @Test
    fun vectorStoreDotProductMatchesExactSelfSimilarity() {
        val manifest = JSONObject(assetFile("vectorstore/manifest.json").readText(Charsets.UTF_8))
        val count = manifest.getInt("count")
        val dim = manifest.getInt("dim")
        val embBytes = assetFile("vectorstore/${manifest.getString("embeddings_file")}").readBytes()
        assertEquals(count * dim * 4, embBytes.size)

        val fb = ByteBuffer.allocateDirect(embBytes.size).order(ByteOrder.LITTLE_ENDIAN)
        fb.put(embBytes)
        fb.flip()
        val floatBuf = fb.asFloatBuffer()

        // Pick chunk 42's own normalized vector and verify exact cosine 1.0 self-match at rank 0
        val probeIdx = 42
        val qVec = FloatArray(dim) { floatBuf.get(probeIdx * dim + it) }
        val top = OnDeviceVectorStore.topKDotProducts(floatBuf, count, dim, qVec, topK = 3, minCosine = 0.5)
        assertTrue(top.isNotEmpty())
        assertEquals(probeIdx, top[0].chunkId)
        assertTrue("Expected self-cosine ~1.0, got ${top[0].cosine}", top[0].cosine > 0.999)
    }

    @Test
    fun personalizedGreetingCleanAcrossAllLanguages() {
        for (lang in AppLanguage.entries) {
            val strings = I18n.get(lang)
            val named = strings.personalizedReady("Amina")
            val anon = strings.personalizedReady(null)
            assertTrue("Expected name in $lang greeting", named.contains("Amina"))
            assertTrue("Expected Robolexi intro in $lang", strings.pickLanguageTitle.contains("Robolexi"))
            assertTrue("Expected Robolexi label in $lang", strings.assistantName == "Robolexi")
            assertTrue("Expected About tab in $lang", strings.tabAbout.isNotBlank())
            assertTrue("Expected language step label in $lang", strings.selectLanguageStep.isNotBlank())
            assertFalse("Placeholder leaked in $lang", named.contains("{name}"))
            assertFalse("Null leaked in $lang", anon.contains("null", ignoreCase = true))
            assertFalse("Placeholder leaked in anon $lang", anon.contains("{name}"))
        }
    }

    @Test
    fun brandAndCreatorDrawablesBundled() {
        val drawableCandidates = listOf(
            File("src/main/res/drawable-nodpi"),
            File("app/src/main/res/drawable-nodpi")
        )
        val dir = drawableCandidates.firstOrNull { it.exists() }
            ?: throw AssertionError("drawable-nodpi dir missing")
        for (name in listOf("robolexi_avatar.png", "jjmb_logo.png", "impact_mosaic_logo.png", "watermark_bg.jpg", "jerry_avatar.png", "ic_launcher_brand.png")) {
            val f = File(dir, name)
            assertTrue("Missing drawable: $name", f.exists() && f.length() > 1000L)
        }
    }
}
