package ng.drlca.mobile.data

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.text.Normalizer

/**
 * Pure-Kotlin BERT WordPiece tokenizer matching HuggingFace/FastEmbed vocab.txt.
 * Used for offline on-device BAAI/bge-small-en-v1.5 query encoding via ONNX Runtime.
 */
class BertWordPieceTokenizer(
    private val vocab: Map<String, Int>,
    private val maxLength: Int = 128
) {
    private val clsId: Int = vocab["[CLS]"] ?: 101
    private val sepId: Int = vocab["[SEP]"] ?: 102
    private val unkId: Int = vocab["[UNK]"] ?: 100
    private val padId: Int = vocab["[PAD]"] ?: 0

    data class Encoded(
        val inputIds: LongArray,
        val attentionMask: LongArray,
        val tokenTypeIds: LongArray
    )

    fun encode(text: String): Encoded {
        val tokens = ArrayList<Int>(maxLength)
        tokens.add(clsId)

        val maxBody = maxLength - 2
        val basicTokens = basicTokenize(text)
        outer@ for (word in basicTokens) {
            for (subId in wordPieceTokenize(word)) {
                if (tokens.size >= maxBody + 1) break@outer
                tokens.add(subId)
            }
        }
        tokens.add(sepId)

        val len = tokens.size
        val inputIds = LongArray(len) { tokens[it].toLong() }
        val attentionMask = LongArray(len) { 1L }
        val tokenTypeIds = LongArray(len) { 0L }
        return Encoded(inputIds, attentionMask, tokenTypeIds)
    }

    private fun basicTokenize(raw: String): List<String> {
        val stripped = stripAccents(raw.lowercase())
        val out = ArrayList<String>()
        val buf = StringBuilder()
        for (ch in stripped) {
            when {
                ch.isWhitespace() || ch.isISOControl() -> {
                    if (buf.isNotEmpty()) {
                        out.add(buf.toString())
                        buf.setLength(0)
                    }
                }
                isPunctuation(ch) -> {
                    if (buf.isNotEmpty()) {
                        out.add(buf.toString())
                        buf.setLength(0)
                    }
                    out.add(ch.toString())
                }
                else -> buf.append(ch)
            }
        }
        if (buf.isNotEmpty()) {
            out.add(buf.toString())
        }
        return out
    }

    private fun wordPieceTokenize(token: String): List<Int> {
        if (token.length > 100) return listOf(unkId)
        val exact = vocab[token]
        if (exact != null) return listOf(exact)

        val subIds = ArrayList<Int>()
        var start = 0
        while (start < token.length) {
            var end = token.length
            var foundId: Int? = null
            while (start < end) {
                val substr = if (start == 0) token.substring(start, end) else "##" + token.substring(start, end)
                val id = vocab[substr]
                if (id != null) {
                    foundId = id
                    break
                }
                end--
            }
            if (foundId == null) return listOf(unkId)
            subIds.add(foundId)
            start = end
        }
        return subIds
    }

    private fun stripAccents(input: String): String {
        val normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
        val sb = StringBuilder(normalized.length)
        for (ch in normalized) {
            if (Character.getType(ch) != Character.NON_SPACING_MARK.toInt()) {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun isPunctuation(ch: Char): Boolean {
        val code = ch.code
        if ((code in 33..47) || (code in 58..64) || (code in 91..96) || (code in 123..126)) {
            return true
        }
        return when (Character.getType(ch).toByte()) {
            Character.CONNECTOR_PUNCTUATION,
            Character.DASH_PUNCTUATION,
            Character.START_PUNCTUATION,
            Character.END_PUNCTUATION,
            Character.INITIAL_QUOTE_PUNCTUATION,
            Character.FINAL_QUOTE_PUNCTUATION,
            Character.OTHER_PUNCTUATION,
            Character.CURRENCY_SYMBOL,
            Character.MATH_SYMBOL,
            Character.OTHER_SYMBOL -> true
            else -> false
        }
    }

    companion object {
        fun fromStream(stream: InputStream, maxLength: Int = 128): BertWordPieceTokenizer {
            val map = HashMap<String, Int>(32000)
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                var idx = 0
                while (true) {
                    val line = reader.readLine() ?: break
                    map[line] = idx
                    idx++
                }
            }
            return BertWordPieceTokenizer(map, maxLength = maxLength)
        }
    }
}
