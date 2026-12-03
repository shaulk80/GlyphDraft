package com.glyphdraft.engine.models

/** What a pinned file has to be: its lower-case hex SHA-256 and its size. */
internal class Digest(val sha256: String, val sizeBytes: Long)

internal fun pinnedFile(path: String, url: String, digest: Digest): ModelFile =
    ModelFile(path, url, digest.sha256, digest.sizeBytes)

/** The URL of [name] in a model repository of `Xenova` at the commit [revision]; the ONNX graphs are in its `onnx` folder. */
internal fun xenovaUrl(repo: String, revision: String, name: String): String {
    val folder = if (name.endsWith(".onnx")) "onnx/" else ""
    return "https://huggingface.co/Xenova/$repo/resolve/$revision/$folder$name"
}
