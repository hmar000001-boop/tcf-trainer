package org.tcftrainer.app.mock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.tcftrainer.app.exam.ExamSkill

class MockExamPersistenceCodecTest {
    @Test
    fun `checkpoint round trips unicode newlines and audio evidence`() {
        val checkpoint = MockExamCheckpoint(
            runId = "run:é-42",
            profileId = "tcf-canada",
            seed = 42L,
            includesOptionalModules = false,
            sectionIndex = 2,
            itemIndex = 1,
            startedAtEpochMillis = 100_000L,
            sectionDeadlineEpochMillis = 200_000L,
            answers = mapOf("writing-1" to "Bonjour, Québec !\nVoici ma réponse.", "item-2" to "Très bien."),
            audioPlayedItemIds = setOf("listen-1", "listen-2"),
            flaggedItemIds = setOf("writing-1", "item-2"),
        )
        val decoded = MockExamPersistenceCodec.decodeCheckpoint(MockExamPersistenceCodec.encodeCheckpoint(checkpoint))
        assertEquals(checkpoint, decoded)
    }

    @Test
    fun `result round trips all skill and writing data`() {
        val result = MockExamResult(
            runId = "result-1",
            profileId = "tcf-tout-public",
            startedAtEpochMillis = 100L,
            completedAtEpochMillis = 200L,
            skillScores = mapOf(
                ExamSkill.LISTENING to MockSkillScore(22, 29),
                ExamSkill.READING to MockSkillScore(24, 29),
                ExamSkill.LANGUAGE_STRUCTURES to MockSkillScore(14, 18),
            ),
            completedWritingTasks = 3,
            completedSpeakingTasks = 0,
            wordCounts = mapOf("écriture-1" to 83, "écriture-2" to 131),
            listeningAudioPlayedCount = 29,
            listeningQuestionCount = 29,
            includesOptionalModules = true,
            expressiveResponses = mapOf("writing-task_1" to "Bonjour, Québec !\nVoici ma réponse."),
            expressivePrompts = mapOf("writing-task_1" to "Racontez une expérience."),
            teacherFeedback = "Bon travail. Améliore les connecteurs.",
        )
        val encoded = MockExamPersistenceCodec.encodeResult(result)
        assertEquals(result, MockExamPersistenceCodec.decodeResult(encoded))
    }

    @Test
    fun `V2 checkpoint and result records remain readable`() {
        val legacyCheckpoint = listOf(
            "TCF-MOCK-CHECKPOINT-1", "bW9jay0x", "dGNmLWNhbmFkYQ", "1", "false", "0", "0", "1000", "2000", "IN_PROGRESS", "-",
        ).joinToString("\n")
        val legacyResult = listOf(
            "TCF-MOCK-RESULT-1", "cnVuLTE", "dGNmLWNhbmFkYQ", "100", "200", "0", "0", "0", "0",
        ).joinToString("\n")
        assertNotNull(MockExamPersistenceCodec.decodeCheckpoint(legacyCheckpoint))
        assertTrue(MockExamPersistenceCodec.decodeCheckpoint(legacyCheckpoint)?.flaggedItemIds.isNullOrEmpty())
        assertNotNull(MockExamPersistenceCodec.decodeResult(legacyResult))
    }



    @Test
    fun `V2 checkpoint remains readable after the V3 flag migration`() {
        val legacyCheckpoint = listOf(
            "TCF-MOCK-CHECKPOINT-2", "bW9jay0x", "dGNmLWNhbmFkYQ", "1", "false", "0", "0", "1000", "2000", "IN_PROGRESS", "-", "1",
        ).joinToString("\n")
        val decoded = MockExamPersistenceCodec.decodeCheckpoint(legacyCheckpoint)
        assertNotNull(decoded)
        assertTrue(decoded?.flaggedItemIds.isNullOrEmpty())
    }

    @Test
    fun `oversized persisted payloads are ignored instead of being decoded`() {
        assertNull(MockExamPersistenceCodec.decodeCheckpoint("x".repeat(1_000_001)))
        assertNull(MockExamPersistenceCodec.decodeResult("x".repeat(1_000_001)))
    }

    @Test
    fun `malformed or unknown persistence versions are ignored`() {
        assertNull(MockExamPersistenceCodec.decodeCheckpoint(null))
        assertNull(MockExamPersistenceCodec.decodeCheckpoint("TCF-MOCK-CHECKPOINT-99\ninvalid"))
        assertNull(MockExamPersistenceCodec.decodeCheckpoint("TCF-MOCK-CHECKPOINT-1\nnot-enough-fields"))
        assertNull(MockExamPersistenceCodec.decodeResult("TCF-MOCK-RESULT-99\ninvalid"))
    }
}
