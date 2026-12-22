package ng.drlca.mobile

import ng.drlca.mobile.data.AppLanguage
import ng.drlca.mobile.data.BertWordPieceTokenizer
import ng.drlca.mobile.data.NgoItem
import ng.drlca.mobile.data.OnDeviceVectorStore
import ng.drlca.mobile.ui.I18n
import ng.drlca.mobile.ui.parseBoldAnnotatedString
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
    fun i18nBundleHasFiveLanguagesAndAll21Ngos() {
        val file = assetFile("i18n.json")
        val raw = JSONObject(file.readText(Charsets.UTF_8))
        val ui = raw.getJSONObject("ui")
        val ngosTr = raw.getJSONObject("ngos")
        for (lang in AppLanguage.entries) {
            assertTrue("Missing UI language ${lang.code}", ui.has(lang.code))
        }
        val ngoData = JSONObject(assetFile("ngo_verified.json").readText(Charsets.UTF_8)).getJSONArray("ngos")
        for (i in 0 until ngoData.length()) {
            val name = ngoData.getJSONObject(i).getString("name")
            assertTrue("Missing NGO translation for $name", ngosTr.has(name))
        }

        // Load into I18n and verify org name & phone stay verbatim when localized
        file.inputStream().use { I18n.loadFromStream(it) }
        val sample = NgoItem(
            name = "DRAC Toll-Free (National Helpline)",
            disabilityFocus = "national helpline",
            location = "Nigeria (national)",
            phone = "08000-3000-100",
            description = "National disability helpline -- always listed first.",
            isHelpline = true
        )
        val ha = I18n.localizeNgo(sample, AppLanguage.HA)
        assertEquals(sample.name, ha.name)
        assertEquals(sample.phone, ha.phone)
        assertTrue(ha.description.isNotBlank())
    }

    @Test
    fun firstDialablePhoneSplitsMultiNumberStrings() {
        assertEquals("09063322622", I18n.firstDialablePhone("0906-332-2622, 0803-555-0199"))
        assertEquals("08157205555", I18n.firstDialablePhone("0815-720-5555 / 0809-111-2222"))
        assertEquals("+23480003000100", I18n.firstDialablePhone("+234 8000-3000-100"))
        assertEquals("", I18n.firstDialablePhone("no phone"))
    }

    @Test
    fun parseBoldAnnotatedStringRemovesStarsAndAddsBoldSpan() {
        val parsed = parseBoldAnnotatedString("Under **Section 29**, employers must not discriminate.")
        assertEquals("Under Section 29, employers must not discriminate.", parsed.text)
        assertFalse(parsed.text.contains("**"))
        assertTrue("Expected bold span", parsed.spanStyles.isNotEmpty())
        val span = parsed.spanStyles.first()
        assertEquals("Section 29", parsed.text.substring(span.start, span.end))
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
