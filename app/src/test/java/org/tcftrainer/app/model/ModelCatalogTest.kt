package org.tcftrainer.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelCatalogTest {
    @Test
    fun catalogueContainsOnlyTheFourApprovedModelFiles() {
        assertEquals(
            setOf("qwen3-1-7b-q4-k-m", "whisper-tiny", "whisper-base", "whisper-small"),
            CuratedModelCatalog.entries.map { it.id }.toSet(),
        )
    }

    @Test
    fun everyEntryUsesAnImmutableHuggingFaceRevisionAndHttpsUrl() {
        CuratedModelCatalog.entries.forEach { entry ->
            assertTrue(entry.revision.matches(Regex("[0-9a-f]{40}")))
            assertTrue(entry.downloadUrl.startsWith("https://huggingface.co/${entry.repository}/resolve/${entry.revision}/"))
            assertTrue(entry.downloadUrl.endsWith("?download=true"))
            assertTrue(entry.sha256.matches(Regex("[0-9a-f]{64}")))
            assertTrue(entry.approximateBytes > 0L)
        }
    }

    @Test
    fun eachCatalogueFilenameIsAcceptedByItsModelSlot() {
        CuratedModelCatalog.entries.forEach { entry ->
            assertTrue(entry.kind.acceptsSourceName(entry.fileName))
        }
    }

    @Test
    fun catalogueDoesNotOfferEnglishOnlyWhisperFiles() {
        assertFalse(CuratedModelCatalog.entries.any { it.fileName.contains(".en.") })
        assertEquals(3, CuratedModelCatalog.entriesFor(ModelKind.WHISPER).size)
    }

    @Test
    fun arbitraryCatalogueCopiesAreNotTrusted() {
        val approved = CuratedModelCatalog.entries.first()
        val unapproved = approved.copy(repository = "attacker/other-model")
        assertNotNull(CuratedModelCatalog.findById(approved.id))
        assertFalse(CuratedModelCatalog.isCurated(unapproved))
    }
}
