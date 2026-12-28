package com.example.cycloneconnect.data.sos

/** The classifier's decisions that don't need ONNX or Android. */
internal object PriorityMapping {
    const val UNCLASSIFIED = "Unclassified"

    /** More than half the tokens unknown: too little to judge. */
    fun mostlyUnknown(tokens: List<Int>, unknownId: Int): Boolean =
        tokens.isNotEmpty() && tokens.count { it == unknownId }.toFloat() / tokens.size > 0.5f

    fun label(logits: FloatArray, labels: Map<Int, String>): String {
        val index = logits.indices.maxByOrNull { logits[it] } ?: 0
        return labels[index] ?: error("priority_labels.json has no label for class index $index")
    }
}
