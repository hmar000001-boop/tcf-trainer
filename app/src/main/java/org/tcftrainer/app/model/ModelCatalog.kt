package org.tcftrainer.app.model

/**
 * A reviewed, immutable catalogue. Revisions are full Hugging Face commit IDs and URLs
 * are generated only from these in-app constants; arbitrary repositories are not accepted.
 */
data class ModelCatalogEntry(
    val id: String,
    val kind: ModelKind,
    val title: String,
    val fileName: String,
    val repository: String,
    val revision: String,
    val sha256: String,
    val approximateBytes: Long,
    val sizeLabel: String,
    val license: String,
    val description: String,
) {
    val downloadUrl: String
        get() = "https://huggingface.co/$repository/resolve/$revision/$fileName?download=true"

    val partialFileName: String
        get() = "$id.download.${kind.extension}"
}

object CuratedModelCatalog {
    const val QWEN_REPOSITORY = "ggml-org/Qwen3-1.7B-GGUF"
    const val WHISPER_REPOSITORY = "ggerganov/whisper.cpp"

    private const val QWEN_REVISION = "daeb8e2d528a760970442092f6bf1e55c3b659eb"
    private const val WHISPER_REVISION = "fb5ed9369c26eaf08392504d8446da431e0fffb9"

    val entries: List<ModelCatalogEntry> = listOf(
        ModelCatalogEntry(
            id = "qwen3-1-7b-q4-k-m",
            kind = ModelKind.CHAT,
            title = "Qwen3 1.7B · Q4_K_M",
            fileName = "Qwen3-1.7B-Q4_K_M.gguf",
            repository = QWEN_REPOSITORY,
            revision = QWEN_REVISION,
            sha256 = "d2387ca2dbfee2ffabce7120d3770dadca0b293052bc2f0e138fdc940d9bc7b5",
            approximateBytes = 1_280_000_000L,
            sizeLabel = "≈ 1,28 Go",
            license = "Apache-2.0",
            description = "Modèle de conversation local recommandé pour le coach, les corrections et les simulations.",
        ),
        ModelCatalogEntry(
            id = "whisper-tiny",
            kind = ModelKind.WHISPER,
            title = "Whisper Tiny · multilingue",
            fileName = "ggml-tiny.bin",
            repository = WHISPER_REPOSITORY,
            revision = WHISPER_REVISION,
            sha256 = "be07e048e1e599ad46341c8d2a135645097a538221678b7acdd1b1919c6e1b21",
            approximateBytes = 77_700_000L,
            sizeLabel = "≈ 77,7 Mo",
            license = "MIT",
            description = "Le plus léger. Plus rapide sur les appareils modestes, avec une précision plus limitée.",
        ),
        ModelCatalogEntry(
            id = "whisper-base",
            kind = ModelKind.WHISPER,
            title = "Whisper Base · multilingue",
            fileName = "ggml-base.bin",
            repository = WHISPER_REPOSITORY,
            revision = WHISPER_REVISION,
            sha256 = "60ed5bc3dd14eea856493d334349b405782ddcaf0028d4b5df4088345fba2efe",
            approximateBytes = 148_000_000L,
            sizeLabel = "≈ 148 Mo",
            license = "MIT",
            description = "Le meilleur compromis initial entre rapidité, mémoire et transcription française.",
        ),
        ModelCatalogEntry(
            id = "whisper-small",
            kind = ModelKind.WHISPER,
            title = "Whisper Small · multilingue",
            fileName = "ggml-small.bin",
            repository = WHISPER_REPOSITORY,
            revision = WHISPER_REVISION,
            sha256 = "1be3a9b2063867b937e64e2ec7483364a79917e157fa98c5d94b5c1fffea987b",
            approximateBytes = 488_000_000L,
            sizeLabel = "≈ 488 Mo",
            license = "MIT",
            description = "Plus volumineux et plus exigeant en mémoire. À tester sur un appareil suffisamment puissant.",
        ),
    )

    fun entriesFor(kind: ModelKind): List<ModelCatalogEntry> = entries.filter { it.kind == kind }

    fun findById(id: String): ModelCatalogEntry? = entries.firstOrNull { it.id == id }

    fun isCurated(entry: ModelCatalogEntry): Boolean = entries.any { it == entry }
}
