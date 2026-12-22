package ng.drlca.mobile.data

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.LongBuffer
import kotlin.math.sqrt

/**
 * Lazy-initialized on-device semantic vector store matching Python FAISS IndexFlatIP.
 *
 * - Copies model_optimized.onnx once to internal storage (only on first offline search).
 * - Uses WordPiece tokenizer + ONNX Runtime (last_hidden_state CLS pooling + L2 norm).
 * - Exact dot-product scan over L2-normalized embeddings_v3.f32 (2355 x 384, ~3.62 MB).
 */
class OnDeviceVectorStore(private val context: Context) {
    data class VectorHit(val chunkId: Int, val cosine: Double)

    @Volatile
    private var initialized = false
    private var manifest: VectorManifest? = null
    private var tokenizer: BertWordPieceTokenizer? = null
    private var embeddings: FloatBuffer? = null
    private var ortEnv: OrtEnvironment? = null
    private var ortSession: OrtSession? = null

    val corpusSha256: String
        get() = loadManifestOnly()?.corpusSha256 ?: ""

    private fun loadManifestOnly(): VectorManifest? {
        manifest?.let { return it }
        return try {
            val raw = context.assets.open("vectorstore/manifest.json").bufferedReader().use { it.readText() }
            val j = JSONObject(raw)
            val inputsArr = j.getJSONArray("onnx_inputs")
            val inputs = ArrayList<String>(inputsArr.length())
            for (i in 0 until inputsArr.length()) inputs.add(inputsArr.getString(i))
            val m = VectorManifest(
                corpusVersion = j.optString("corpus_version", "v3"),
                corpusSha256 = j.optString("corpus_sha256", ""),
                modelName = j.optString("model_name", ""),
                count = j.getInt("count"),
                dim = j.getInt("dim"),
                onnxFile = j.optString("onnx_file", "model_optimized.onnx"),
                embeddingsFile = j.optString("embeddings_file", "embeddings_v3.f32"),
                vocabFile = j.optString("vocab_file", "vocab.txt"),
                onnxInputs = inputs,
                onnxOutput = j.optString("onnx_output", "last_hidden_state")
            )
            manifest = m
            m
        } catch (_: Exception) {
            null
        }
    }

    private fun ensureInitialized(): Boolean {
        if (initialized) return ortSession != null && embeddings != null && tokenizer != null
        return synchronized(this) {
            if (initialized) return@synchronized ortSession != null && embeddings != null && tokenizer != null
            initialized = true
            try {
                val m = loadManifestOnly() ?: return@synchronized false

                // 1. Load WordPiece vocab
                context.assets.open("vectorstore/${m.vocabFile}").use { stream ->
                    tokenizer = BertWordPieceTokenizer.fromStream(stream, maxLength = 128)
                }

                // 2. Load precomputed float32 normalized vectors into a direct FloatBuffer
                val embBytes = context.assets.open("vectorstore/${m.embeddingsFile}").use { it.readBytes() }
                val bb = ByteBuffer.allocateDirect(embBytes.size).order(ByteOrder.LITTLE_ENDIAN)
                bb.put(embBytes)
                bb.flip()
                embeddings = bb.asFloatBuffer()

                // 3. Copy ONNX model to internal storage once (versioned by corpus sha prefix)
                val modelDir = File(context.filesDir, "offline_onnx")
                modelDir.mkdirs()
                val modelFile = File(modelDir, "bge_${m.corpusSha256.take(10)}.onnx")
                if (!modelFile.exists() || modelFile.length() == 0L) {
                    modelDir.listFiles()?.forEach { f ->
                        if (f.name.startsWith("bge_") && f.name != modelFile.name) f.delete()
                    }
                    context.assets.open("vectorstore/${m.onnxFile}").use { input ->
                        FileOutputStream(modelFile).use { output -> input.copyTo(output) }
                    }
                }

                val env = OrtEnvironment.getEnvironment()
                val opts = OrtSession.SessionOptions().apply {
                    setIntraOpNumThreads(2)
                }
                ortEnv = env
                ortSession = env.createSession(modelFile.absolutePath, opts)
                Log.i("DRLCA_OFFLINE", "ONNX ready: count=${m.count}, dim=${m.dim}")
                true
            } catch (e: Exception) {
                Log.e("DRLCA_OFFLINE", "ONNX init failed", e)
                false
            }
        }
    }

    fun search(query: String, topK: Int = 24, minCosine: Double = 0.50): List<VectorHit> {
        if (query.isBlank() || !ensureInitialized()) return emptyList()
        val m = manifest ?: return emptyList()
        val tok = tokenizer ?: return emptyList()
        val emb = embeddings ?: return emptyList()
        val env = ortEnv ?: return emptyList()
        val session = ortSession ?: return emptyList()

        val encoded = tok.encode(query)
        val seqLen = encoded.inputIds.size.toLong()
        val shape = longArrayOf(1L, seqLen)

        val tensors = HashMap<String, OnnxTensor>()
        return try {
            for (name in m.onnxInputs) {
                val arr = when (name) {
                    "input_ids" -> encoded.inputIds
                    "attention_mask" -> encoded.attentionMask
                    "token_type_ids" -> encoded.tokenTypeIds
                    else -> continue
                }
                tensors[name] = OnnxTensor.createTensor(env, LongBuffer.wrap(arr), shape)
            }

            session.run(tensors).use { result ->
                val outVal = result.get(m.onnxOutput).orElse(result[0]).value
                val qVec = extractClsNormalized(outVal, m.dim) ?: return emptyList()
                topKDotProducts(emb, m.count, m.dim, qVec, topK, minCosine)
            }
        } catch (e: Exception) {
            Log.e("DRLCA_OFFLINE", "ONNX search failed", e)
            emptyList()
        } finally {
            tensors.values.forEach {
                try {
                    it.close()
                } catch (_: Exception) {
                }
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun extractClsNormalized(raw: Any?, dim: Int): FloatArray? {
        val vec = when (raw) {
            is Array<*> -> {
                val first = raw.firstOrNull() ?: return null
                when (first) {
                    is Array<*> -> first.firstOrNull() as? FloatArray ?: return null
                    is FloatArray -> first
                    else -> return null
                }
            }
            else -> return null
        }
        if (vec.size != dim) return null
        var sumSq = 0.0
        for (i in 0 until dim) {
            val v = vec[i].toDouble()
            sumSq += v * v
        }
        val norm = sqrt(sumSq).toFloat().takeIf { it > 0f } ?: 1f
        return FloatArray(dim) { vec[it] / norm }
    }

    fun close() {
        try {
            ortSession?.close()
        } catch (_: Exception) {
        }
        ortSession = null
        initialized = false
    }

    companion object {
        /** Pure-Kotlin exact cosine scan (equivalent to faiss.IndexFlatIP on L2-normalized vectors). */
        fun topKDotProducts(
            embeddings: FloatBuffer,
            count: Int,
            dim: Int,
            queryVec: FloatArray,
            topK: Int,
            minCosine: Double
        ): List<VectorHit> {
            val hits = ArrayList<VectorHit>(minOf(count, topK * 2))
            for (i in 0 until count) {
                val base = i * dim
                var dot = 0.0
                for (j in 0 until dim) {
                    dot += embeddings.get(base + j).toDouble() * queryVec[j].toDouble()
                }
                if (dot >= minCosine) {
                    hits.add(VectorHit(i, dot))
                }
            }
            hits.sortByDescending { it.cosine }
            return hits.take(topK)
        }
    }
}
