package org.tcftrainer.app.model

import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

/** Validates file identity before replacing an already installed model. */
object ModelFileValidator {
    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(256 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (count > 0) digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString(separator = "") { byte -> "%02x".format(byte) }
    }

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
