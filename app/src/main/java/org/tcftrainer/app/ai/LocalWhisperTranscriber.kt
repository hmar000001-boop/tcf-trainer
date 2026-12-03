package org.tcftrainer.app.ai

import android.content.Context
import dev.ffmpegkit.whisper.Whisper
import dev.ffmpegkit.whisper.WhisperConfig
import dev.ffmpegkit.whisper.WhisperModel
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

/** File-based French speech recognition. The native Whisper model stays loaded between turns. */
class LocalWhisperTranscriber(context: Context) : AutoCloseable {
    private val appContext = context.applicationContext
    private val mutex = Mutex()
    private val closing = AtomicBoolean(false)
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var loadedModel: WhisperModel? = null
    @Volatile private var loadedModelPath: String? = null

    suspend fun transcribe(audioFile: File, modelFile: File): String = mutex.withLock {
        check(!closing.get()) { "Le moteur de reconnaissance est en cours d'arrêt." }
        require(audioFile.isFile && audioFile.length() > WAV_HEADER_BYTES) {
            "L'enregistrement audio est vide ou introuvable."
        }
        require(modelFile.isFile) { "Le modèle de reconnaissance vocale est introuvable." }
        val path = modelFile.absolutePath
        if (loadedModel == null || loadedModelPath != path) {
            releaseLocked()
            loadedModel = withContext(Dispatchers.IO) {
                Whisper.loadModel(appContext, path)
            }
            loadedModelPath = path
        }
        val model = checkNotNull(loadedModel)
        withContext(Dispatchers.IO) {
            Whisper.transcribe(
                model,
                audioPath = audioFile.absolutePath,
                config = WhisperConfig(language = "fr"),
            ).text.trim()
        }
    }

    suspend fun unload() = mutex.withLock { releaseLocked() }

    override fun close() {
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
        if (model != null) withContext(Dispatchers.IO) { Whisper.releaseModel(model) }
    }

    private companion object {
        const val WAV_HEADER_BYTES = 44L
    }
}
