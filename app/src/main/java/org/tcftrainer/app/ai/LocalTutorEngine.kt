package org.tcftrainer.app.ai

import dev.ffmpegkit.llama.Llama
import dev.ffmpegkit.llama.LlamaConfig
import dev.ffmpegkit.llama.LlamaModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Thin lifecycle-safe adapter around the on-device llama.cpp runtime.
 * No network APIs are used. A GGUF file must first be imported through ModelStore.
 */
class LocalTutorEngine : AutoCloseable {
    private val mutex = Mutex()
    private val closing = AtomicBoolean(false)
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var loadedModel: LlamaModel? = null
    @Volatile private var loadedModelPath: String? = null

    val isLoaded: Boolean get() = loadedModel != null && !closing.get()
    val activeModelPath: String? get() = loadedModelPath

    suspend fun load(modelFile: File) = mutex.withLock {
        check(!closing.get()) { "Le moteur IA est en cours d'arrêt. Rouvre l'écran du coach." }
        require(modelFile.isFile) { "Le modèle de conversation est introuvable." }
        require(modelFile.extension.equals("gguf", ignoreCase = true)) {
            "Le fichier sélectionné n'est pas un modèle GGUF."
        }
        if (loadedModelPath == modelFile.absolutePath && loadedModel != null) return@withLock

        releaseLocked()
        loadedModel = withContext(Dispatchers.IO) {
            Llama.loadModel(
                modelPath = modelFile.absolutePath,
                config = LlamaConfig(
                    contextSize = DEFAULT_CONTEXT_SIZE,
                    threads = Runtime.getRuntime().availableProcessors().coerceIn(1, MAX_THREADS),
                ),
            )
        }
        loadedModelPath = modelFile.absolutePath
    }

    suspend fun reply(systemPrompt: String, prompt: String, maxTokens: Int = DEFAULT_MAX_TOKENS): String =
        mutex.withLock {
            check(!closing.get()) { "Le moteur IA est en cours d'arrêt. Rouvre l'écran du coach." }
            val model = loadedModel ?: error("Charge d'abord un modèle de conversation dans Profil → Modèles locaux.")
            val raw = withContext(Dispatchers.IO) {
                Llama.complete(
                    model,
                    prompt = prompt,
                    systemPrompt = systemPrompt,
                    maxTokens = maxTokens.coerceIn(64, 768),
                ).text
            }
            CoachPromptBuilder.learnerVisibleText(raw).ifBlank {
                "Je n'ai pas réussi à formuler une réponse. Peux-tu reformuler ta dernière phrase ?"
            }
        }

    suspend fun unload() = mutex.withLock { releaseLocked() }

    override fun close() {
        // Never block the main thread while native inference is finishing. The mutex makes sure
        // releaseModel cannot race with an in-flight completion or model load.
        if (!closing.compareAndSet(false, true)) return
        cleanupScope.launch {
            try {
                mutex.withLock { releaseLocked() }
            } finally {
                cleanupScope.cancel()
            }
        }
    }

    private suspend fun releaseLocked() {
        val model = loadedModel
        loadedModel = null
        loadedModelPath = null
        if (model != null) withContext(Dispatchers.IO) { Llama.releaseModel(model) }
    }

    private companion object {
        const val DEFAULT_CONTEXT_SIZE = 4_096
        const val MAX_THREADS = 4
        const val DEFAULT_MAX_TOKENS = 320
    }
}
