package org.tcftrainer.app.model

/** Supported local model slots. The app deliberately imports user-selected files; it never downloads them. */
enum class ModelKind(
    val fileName: String,
    val extension: String,
    val title: String,
    val description: String,
    val minimumBytes: Long,
    val maximumBytes: Long,
    val acceptedSourceNames: Set<String>? = null,
) {
    CHAT(
        fileName = "tcf-chat-model.gguf",
        extension = "gguf",
        title = "Coach IA",
        description = "Modèle GGUF utilisé pour les conversations, les explications et le retour sur les textes.",
        minimumBytes = 16L * 1024L * 1024L,
        maximumBytes = 8L * 1024L * 1024L * 1024L,
    ),
    WHISPER(
        fileName = "whisper-fr.bin",
        extension = "bin",
        title = "Reconnaissance vocale",
        description = "Modèle Whisper multilingue pour transcrire le français hors ligne. Les variantes anglaises .en ne sont pas acceptées.",
        minimumBytes = 40L * 1024L * 1024L,
        maximumBytes = 1L * 1024L * 1024L * 1024L,
        acceptedSourceNames = setOf("ggml-base.bin", "ggml-small.bin", "ggml-tiny.bin"),
    );

    /** Temporary and backup names retain the model extension so format validation can inspect them. */
    val temporaryFileName: String get() = "${fileName.substringBeforeLast('.')}.importing.$extension"
    val backupFileName: String get() = "${fileName.substringBeforeLast('.')}.previous.$extension"

    fun acceptsSourceName(name: String): Boolean = when (this) {
        CHAT -> name.substringAfterLast('.', "").equals(extension, ignoreCase = true)
        WHISPER -> acceptedSourceNames.orEmpty().any { it.equals(name, ignoreCase = true) }
    }
}

data class InstalledModel(
    val kind: ModelKind,
    val file: java.io.File,
    val sizeBytes: Long,
) {
    val sizeMegabytes: Long get() = sizeBytes / (1024L * 1024L)
}
