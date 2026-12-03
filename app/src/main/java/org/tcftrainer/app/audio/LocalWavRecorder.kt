package org.tcftrainer.app.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicBoolean

/** Foreground, push-to-talk recorder. Produces 16 kHz mono PCM WAV for the offline recognizer. */
class LocalWavRecorder(context: Context, private val outputDirectory: File) : AutoCloseable {
    private val appContext = context.applicationContext
    private val recording = AtomicBoolean(false)
    @Volatile private var audioRecord: AudioRecord? = null
    @Volatile private var worker: Thread? = null
    @Volatile private var pcmFile: File? = null
    @Volatile private var completedFile: File? = null
    @Volatile private var failure: String? = null

    val isRecording: Boolean get() = recording.get()

    fun start(): Result<Unit> = runCatching {
        check(!recording.get()) { "Un enregistrement est déjà en cours." }
        // The UI requests permission before calling start(), but permission can be revoked
        // between that check and this operation. Guard the privileged API at its boundary.
        if (appContext.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            throw SecurityException(MICROPHONE_PERMISSION_MESSAGE)
        }
        outputDirectory.mkdirs()
        cleanupStaleRecordings()
        val bufferBytes = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        check(bufferBytes > 0) { "L'enregistrement audio n'est pas pris en charge sur cet appareil." }

        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(bufferBytes, SAMPLE_RATE * BYTES_PER_SAMPLE),
            )
        } catch (error: SecurityException) {
            // Also cover a permission/privacy-toggle race after the explicit check above.
            throw SecurityException(MICROPHONE_PERMISSION_MESSAGE, error)
        }
        check(recorder.state == AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            "Impossible d'initialiser le microphone. Vérifie ses autorisations."
        }

        completedFile?.delete()
        completedFile = null
        val raw = File.createTempFile("tcf-voice-", ".pcm", outputDirectory)
        pcmFile = raw
        failure = null
        audioRecord = recorder
        try {
            recorder.startRecording()
            recording.set(true)
            worker = Thread({ capture(recorder, raw) }, "tcf-audio-capture").apply { start() }
        } catch (error: Throwable) {
            recording.set(false)
            recorder.release()
            raw.delete()
            audioRecord = null
            if (error is SecurityException) {
                throw SecurityException(MICROPHONE_PERMISSION_MESSAGE, error)
            }
            throw error
        }
    }

    suspend fun stop(): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (!recording.get() && completedFile != null) return@runCatching completedFile!!
            recording.set(false)
            runCatching { audioRecord?.stop() }
            worker?.join(STOP_JOIN_TIMEOUT_MS)
            if (worker?.isAlive == true) {
                runCatching { audioRecord?.release() }
                scheduleFileCleanup(worker)
                error("L'arrêt de l'enregistrement prend trop de temps. Réessaie.")
            }
            failure?.let { message ->
                completedFile?.delete()
                completedFile = null
                error(message)
            }
            completedFile?.takeIf { it.isFile && it.length() > WAV_HEADER_BYTES }
                ?: run {
                    completedFile?.delete()
                    completedFile = null
                    error("Aucune voix n'a été enregistrée. Réessaie en parlant un peu plus longtemps.")
                }
        }
    }

    override fun close() {
        recording.set(false)
        runCatching { audioRecord?.stop() }
        val captureThread = worker
        if (captureThread?.isAlive == true) {
            // Compose may call close() on the main thread. Wait for the blocking AudioRecord read
            // to exit on a dedicated cleanup thread instead of risking a UI freeze/ANR.
            scheduleFileCleanup(captureThread)
        } else {
            cleanupFiles()
        }
    }

    private fun scheduleFileCleanup(captureThread: Thread?) {
        Thread({
            runCatching { captureThread?.join() }
            cleanupFiles()
        }, "tcf-audio-cleanup").start()
    }

    private fun cleanupFiles() {
        pcmFile?.delete()
        completedFile?.delete()
        pcmFile = null
        completedFile = null
    }

    /** Remove temporary captures left behind if Android terminated the process mid-session. */
    private fun cleanupStaleRecordings() {
        outputDirectory.listFiles()
            ?.filter { it.name.startsWith("tcf-voice-") && it.extension in setOf("pcm", "wav") }
            ?.forEach { it.delete() }
    }

    private fun capture(recorder: AudioRecord, raw: File) {
        val samples = ShortArray(READ_SAMPLES)
        val pcmBytes = ByteArray(READ_SAMPLES * BYTES_PER_SAMPLE)
        try {
            BufferedOutputStream(FileOutputStream(raw)).use { output ->
                val startedAt = System.currentTimeMillis()
                while (recording.get() && System.currentTimeMillis() - startedAt < MAX_RECORDING_MS) {
                    val count = recorder.read(samples, 0, samples.size, AudioRecord.READ_BLOCKING)
                    // AudioRecord.stop() may cause a final negative read while the stop button
                    // is being handled. That is a normal shutdown, not a recording failure.
                    if (!recording.get()) break
                    if (count > 0) {
                        for (index in 0 until count) {
                            val value = samples[index].toInt()
                            val byteIndex = index * BYTES_PER_SAMPLE
                            pcmBytes[byteIndex] = (value and 0xFF).toByte()
                            pcmBytes[byteIndex + 1] = ((value shr 8) and 0xFF).toByte()
                        }
                        output.write(pcmBytes, 0, count * BYTES_PER_SAMPLE)
                    } else if (count < 0) {
                        error("Erreur de lecture du microphone ($count).")
                    }
                }
            }
            val wav = File.createTempFile("tcf-voice-", ".wav", outputDirectory)
            writeWav(raw, wav)
            completedFile = wav
        } catch (error: Throwable) {
            failure = error.message ?: "Erreur pendant l'enregistrement."
        } finally {
            recording.set(false)
            pcmFile?.delete()
            pcmFile = null
            runCatching { recorder.release() }
            audioRecord = null
        }
    }

    private fun writeWav(raw: File, destination: File) {
        val dataLength = raw.length()
        RandomAccessFile(destination, "rw").use { output ->
            output.setLength(0)
            output.writeBytes("RIFF")
            output.writeLittleEndianInt((36L + dataLength).toInt())
            output.writeBytes("WAVE")
            output.writeBytes("fmt ")
            output.writeLittleEndianInt(16)
            output.writeLittleEndianShort(1)
            output.writeLittleEndianShort(CHANNELS)
            output.writeLittleEndianInt(SAMPLE_RATE)
            output.writeLittleEndianInt(SAMPLE_RATE * CHANNELS * BITS_PER_SAMPLE / 8)
            output.writeLittleEndianShort(CHANNELS * BITS_PER_SAMPLE / 8)
            output.writeLittleEndianShort(BITS_PER_SAMPLE)
            output.writeBytes("data")
            output.writeLittleEndianInt(dataLength.toInt())
            BufferedInputStream(FileInputStream(raw)).use { input ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    output.write(buffer, 0, count)
                }
            }
        }
    }

    private fun RandomAccessFile.writeLittleEndianInt(value: Int) {
        write(value and 0xFF)
        write((value shr 8) and 0xFF)
        write((value shr 16) and 0xFF)
        write((value shr 24) and 0xFF)
    }

    private fun RandomAccessFile.writeLittleEndianShort(value: Int) {
        write(value and 0xFF)
        write((value shr 8) and 0xFF)
    }

    companion object {
        private const val MICROPHONE_PERMISSION_MESSAGE = "L'autorisation du microphone est nécessaire. Autorise le microphone puis réessaie."
        private const val SAMPLE_RATE = 16_000
        private const val CHANNELS = 1
        private const val BITS_PER_SAMPLE = 16
        private const val BYTES_PER_SAMPLE = BITS_PER_SAMPLE / 8
        private const val READ_SAMPLES = 2_048
        private const val MAX_RECORDING_MS = 5 * 60 * 1_000L
        private const val STOP_JOIN_TIMEOUT_MS = 5_000L
        private const val WAV_HEADER_BYTES = 44L
    }
}
