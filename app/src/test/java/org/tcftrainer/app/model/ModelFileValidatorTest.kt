package org.tcftrainer.app.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ModelFileValidatorTest {
    @Test
    fun acceptsGgufMagicAndExtension() {
        val file = tempModel("GGUF", ".gguf", ModelKind.CHAT.minimumBytes.toInt())
        try { assertTrue(ModelFileValidator.isValid(file, ModelKind.CHAT)) } finally { file.delete() }
    }

    @Test
    fun acceptsMultilingualWhisperGgmlMagicInLittleEndianOrder() {
        val file = tempModel("lmgg", ".bin", ModelKind.WHISPER.minimumBytes.toInt())
        try { assertTrue(ModelFileValidator.isValid(file, ModelKind.WHISPER)) } finally { file.delete() }
    }

    @Test
    fun rejectsTextOrderGgmlMagic() {
        val file = tempModel("ggml", ".bin", ModelKind.WHISPER.minimumBytes.toInt())
        try { assertFalse(ModelFileValidator.isValid(file, ModelKind.WHISPER)) } finally { file.delete() }
    }

    @Test
    fun rejectsWrongMagicAndWrongExtension() {
        val wrongMagic = tempModel("NOPE", ".gguf", ModelKind.CHAT.minimumBytes.toInt())
        val wrongExtension = tempModel("GGUF", ".bin", ModelKind.CHAT.minimumBytes.toInt())
        try {
            assertFalse(ModelFileValidator.isValid(wrongMagic, ModelKind.CHAT))
            assertFalse(ModelFileValidator.isValid(wrongExtension, ModelKind.CHAT))
        } finally {
            wrongMagic.delete()
            wrongExtension.delete()
        }
    }


    @Test
    fun onlyMultilingualWhisperModelNamesAreAccepted() {
        assertTrue(ModelKind.WHISPER.acceptsSourceName("ggml-base.bin"))
        assertTrue(ModelKind.WHISPER.acceptsSourceName("ggml-small.bin"))
        assertTrue(ModelKind.WHISPER.acceptsSourceName("ggml-tiny.bin"))
        assertFalse(ModelKind.WHISPER.acceptsSourceName("ggml-base.en.bin"))
        assertFalse(ModelKind.WHISPER.acceptsSourceName("wrong-name.bin"))
        assertTrue(ModelKind.CHAT.acceptsSourceName("Qwen3-1.7B-Q4_K_M.gguf"))
    }


    @Test
    fun rejectsFilesBelowMinimumSize() {
        val file = tempModel("GGUF", ".gguf", ModelKind.CHAT.minimumBytes.toInt() - 1)
        try { assertFalse(ModelFileValidator.isValid(file, ModelKind.CHAT)) } finally { file.delete() }
    }

    @Test
    fun calculatesSha256ForAFile() {
        val file = File.createTempFile("tcf-sha-test", ".bin")
        try {
            file.writeText("hello", Charsets.UTF_8)
            assertTrue(
                ModelFileValidator.sha256(file) ==
                    "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824",
            )
        } finally {
            file.delete()
        }
    }

    @Test
    fun importBackupNamesKeepTheExpectedModelExtension() {
        assertTrue(ModelKind.CHAT.backupFileName.endsWith(".gguf"))
        assertTrue(ModelKind.WHISPER.backupFileName.endsWith(".bin"))
        assertTrue(ModelKind.CHAT.temporaryFileName.endsWith(".gguf"))
        assertTrue(ModelKind.WHISPER.temporaryFileName.endsWith(".bin"))
    }

    private fun tempModel(magic: String, extension: String, totalBytes: Int = 1_048_580): File {
        val file = File.createTempFile("tcf-model-test", extension)
        file.outputStream().use { output ->
            output.write(magic.toByteArray(Charsets.US_ASCII))
            output.write(ByteArray((totalBytes - 4).coerceAtLeast(0)))
        }
        return file
    }
}
