package com.example.cycloneconnect.data.sos

import android.content.Context
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.LongBuffer
import java.text.Normalizer
import java.util.Locale
import org.json.JSONObject

/**
 * Offline DistilBERT classifier. Uses the supplied uncased BERT WordPiece vocabulary,
 * 128-token input, and the ONNX graph exported from the user's fine-tuned checkpoint.
 */
class DistilBertPriorityClassifier(context: Context) {
    private val app = context.applicationContext
    private val env = OrtEnvironment.getEnvironment()
    private val session: OrtSession by lazy {
        val modelFile = java.io.File(app.filesDir, "sos_distilbert.onnx")
        val assetLength = app.assets.open("model.onnx").use { it.available().toLong() }

        // A GitHub source ZIP can contain the small Git LFS pointer instead of the model.
        app.assets.open("model.onnx").use { input ->
            val header = ByteArray(64)
            val count = input.read(header)
            val headerText = String(header, 0, count.coerceAtLeast(0), Charsets.UTF_8)
            if (headerText.startsWith("version https://git-lfs.github.com/spec/v1")) {
                throw java.io.IOException(
                    "The bundled model.onnx is a Git LFS pointer, not the actual ONNX model. " +
                        "Download the real model file and place it in app/src/main/assets/model.onnx."
                )
            }
        }

        if (!modelFile.exists() || modelFile.length() != assetLength) {
            val temporary = java.io.File(app.filesDir, "sos_distilbert.onnx.tmp")
            app.assets.open("model.onnx").use { input ->
                temporary.outputStream().use { output -> input.copyTo(output) }
            }
            if (temporary.length() != assetLength) {
                temporary.delete()
                throw java.io.IOException("Copied ONNX model size does not match the bundled asset.")
            }
            if (!temporary.renameTo(modelFile)) {
                temporary.copyTo(modelFile, overwrite = true)
                temporary.delete()
            }
        }
        env.createSession(modelFile.absolutePath, OrtSession.SessionOptions())
    }
    private val vocab: Map<String, Int> by lazy {
        app.assets.open("vocab.txt").bufferedReader().useLines { lines ->
            lines.mapIndexed { index, token -> token to index }.toMap()
        }
    }

    private val labels: Map<Int, String> by lazy {
        val json = app.assets.open("priority_labels.json").bufferedReader().use { it.readText() }
        val root = JSONObject(json)
        val idToLabel = root.getJSONObject("id_to_label")
        buildMap {
            for (key in idToLabel.keys()) put(key.toInt(), idToLabel.getString(key))
        }
    }

    fun classify(text: String): String {
        require(text.isNotBlank()) { "Enter an emergency description." }
        val tokens = wordPiece(text).take(126)
        val unknownId = vocab["[UNK]"] ?: 100
        if (tokens.isNotEmpty() &&
            tokens.count { it == unknownId }.toFloat() / tokens.size > 0.5f
        ) return "Unclassified"
        val ids = LongArray(128) { 0L }
        val mask = LongArray(128) { 0L }
        ids[0] = 101L
        mask[0] = 1L
        tokens.forEachIndexed { i, id -> ids[i + 1] = id.toLong(); mask[i + 1] = 1L }
        ids[tokens.size + 1] = 102L
        mask[tokens.size + 1] = 1L

        val shape = longArrayOf(1, 128)
        OnnxTensor.createTensor(env, LongBuffer.wrap(ids), shape).use { inputIds ->
            OnnxTensor.createTensor(env, LongBuffer.wrap(mask), shape).use { attention ->
                val inputs = session.inputNames.toList()
                val feed = inputs.associateWith { name ->
                    if (name.contains("mask", true)) attention else inputIds
                }
                session.run(feed).use { result ->
                    val output = result[0].value
                    val logits = when (output) {
                        is Array<*> -> (output[0] as FloatArray)
                        else -> error("Unexpected ONNX output format")
                    }
                    val index = logits.indices.maxByOrNull { logits[it] } ?: 0
                    return labels[index]
                        ?: error("priority_labels.json has no label for class index $index")
                }
            }
        }
    }

    private fun wordPiece(input: String): List<Int> {
        val cleaned = Normalizer.normalize(input.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[\\u0000-\\u001F\\u007F]"), " ")
        val basic = Regex("[\\p{L}\\p{N}]+|[^\\s\\p{L}\\p{N}]")
            .findAll(cleaned).map { it.value }.toList()
        val result = mutableListOf<Int>()
        for (word in basic) {
            if (word.length > 100) { result += (vocab["[UNK]"] ?: 100); continue }
            var start = 0
            val pieces = mutableListOf<Int>()
            var failed = false
            while (start < word.length) {
                var end = word.length
                var found: Int? = null
                while (end > start) {
                    val piece = (if (start == 0) "" else "##") + word.substring(start, end)
                    found = vocab[piece]
                    if (found != null) break
                    end--
                }
                if (found == null) { failed = true; break }
                pieces += found
                start = end
            }
            if (failed) result += (vocab["[UNK]"] ?: 100) else result += pieces
        }
        return result
    }
}
