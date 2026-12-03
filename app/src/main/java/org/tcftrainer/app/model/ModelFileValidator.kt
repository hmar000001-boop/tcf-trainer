package org.tcftrainer.app.model

import java.io.File
import java.io.FileInputStream

/** Validates file identity before replacing an already installed model. */
object ModelFileValidator {
    fun isValid(file: File, kind: ModelKind): Boolean {
        if (!file.isFile || file.length() !in kind.minimumBytes..kind.maximumBytes) return false
        if (!file.extension.equals(kind.extension, ignoreCase = true)) return false
        val magic = ByteArray(4)
        return runCatching {
            FileInputStream(file).use { input -> input.read(magic) == magic.size } &&
                when (kind) {
                    ModelKind.CHAT -> magic.contentEquals(byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte()))
                    // GGML stores the integer 0x67676d6c in little-endian order: bytes "lmgg".
                    ModelKind.WHISPER -> magic.contentEquals(byteArrayOf('l'.code.toByte(), 'm'.code.toByte(), 'g'.code.toByte(), 'g'.code.toByte()))
                }
        }.getOrDefault(false)
    }
}
