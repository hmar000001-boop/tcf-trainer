package org.tcftrainer.app.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.tcftrainer.app.exam.ExamProfileCatalog

class CoachPromptBuilderTest {
    private val profile = ExamProfileCatalog.findById("tcf-canada")!!

    @Test
    fun examinerPromptForbidsHintsAndCorrections() {
        val prompt = CoachPromptBuilder.systemPrompt(CoachMode.EXAMINER, SpeakingTask.TASK_2, profile.title)
        assertTrue(prompt.contains("Ne donne jamais de modèle de réponse"))
        assertTrue(prompt.contains("joue réellement l'interlocuteur"))
        assertTrue(prompt.contains("uniquement en français"))
    }

    @Test
    fun writingReviewHasConsistentPedagogicalSections() {
        val prompt = CoachPromptBuilder.writingReviewPrompt(
            profile.title,
            WritingTask.TASK_1,
            "Bonjour, je vous écris.",
            wordCount = 5,
        )
        listOf("CE QUI FONCTIONNE", "CORRECTIONS", "VERSION AMÉLIORÉE", "PROCHAIN PAS").forEach {
            assertTrue(prompt.contains(it))
        }
        assertTrue(prompt.contains("jamais une note officielle"))
        assertTrue(prompt.contains("60 à 120 mots"))
        assertTrue(prompt.contains("5 mots"))
    }

    @Test
    fun historyIsBoundedAndDoesNotLoseNewestTurn() {
        val history = (1L..20L).map { ChatMessage(it, Speaker.CANDIDATE, "Réponse $it") }
        val prompt = CoachPromptBuilder.conversationPrompt(
            CoachRequest(CoachMode.EXAMINER, SpeakingTask.TASK_1, profile.title, history, "Dernière réponse"),
        )
        assertFalse(prompt.contains("Réponse 14"))
        assertTrue(prompt.contains("Réponse 15"))
        assertTrue(prompt.contains("Réponse 20"))
        assertTrue(prompt.contains("Dernière réponse"))
    }

    @Test
    fun learnerVisibleTextRemovesQwenThinkingBlocks() {
        val visible = CoachPromptBuilder.learnerVisibleText("<think>raisonnement privé</think>\nBonjour !")
        assertFalse(visible.contains("raisonnement privé"))
        assertTrue(visible.contains("Bonjour !"))
        assertTrue(CoachPromptBuilder.learnerVisibleText("<think>raisonnement inachevé").isBlank())
    }

    @Test
    fun candidateInputHasReasonableBounds() {
        assertTrue(validateCandidateMessage("  ") != null)
        assertTrue(validateCandidateMessage("bonjour") == null)
        assertTrue(validateCandidateMessage("a".repeat(2_501)) != null)
        assertTrue(validateCandidateMessage("a".repeat(2_500)) == null)
    }

    @Test
    fun writingTasksHaveExpectedPracticeWordRanges() {
        assertTrue(WritingTask.TASK_1.minWords == 60 && WritingTask.TASK_1.maxWords == 120)
        assertTrue(WritingTask.TASK_2.minWords == 120 && WritingTask.TASK_2.maxWords == 150)
        assertTrue(WritingTask.TASK_3.minWords == 120 && WritingTask.TASK_3.maxWords == 180)
    }
}
