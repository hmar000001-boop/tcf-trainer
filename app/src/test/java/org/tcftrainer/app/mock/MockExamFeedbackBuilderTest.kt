package org.tcftrainer.app.mock

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.tcftrainer.app.exam.ExamSkill

class MockExamFeedbackBuilderTest {
    private fun result(response: String, prompt: String) = MockExamResult(
        runId = "feedback-run",
        profileId = "tcf-canada",
        startedAtEpochMillis = 1_000L,
        completedAtEpochMillis = 2_000L,
        skillScores = mapOf(ExamSkill.LISTENING to MockSkillScore(30, 39)),
        completedWritingTasks = 1,
        completedSpeakingTasks = 1,
        wordCounts = mapOf("writing-task_1" to 85),
        listeningAudioPlayedCount = 39,
        listeningQuestionCount = 39,
        expressiveResponses = mapOf("writing-task_1" to response),
        expressivePrompts = mapOf("writing-task_1" to prompt),
    )

    @Test
    fun `teacher prompt never requests an official tcf score`() {
        val prompt = MockExamFeedbackBuilder.SYSTEM_PROMPT
        assertTrue(prompt.contains("Ne donne jamais de note officielle TCF"))
        assertTrue(prompt.contains("ni l'accent, ni l'intonation"))
        assertTrue(prompt.contains("retour pédagogique concret"))
    }

    @Test
    fun `user prompt includes task context and local word count`() {
        val prompt = MockExamFeedbackBuilder.userPrompt(
            result("Bonjour, je vous écris pour raconter mon expérience.", "Écrivez un message à un proche."),
            "TCF Canada",
        )
        assertTrue(prompt.contains("TCF Canada"))
        assertTrue(prompt.contains("PRODUCTION ÉCRITE"))
        assertTrue(prompt.contains("Nombre de mots calculé localement : 85"))
        assertTrue(prompt.contains("Écrivez un message à un proche."))
        assertTrue(prompt.contains("Pas de note numérique"))
    }

    @Test
    fun `user prompt bounds candidate content for the local context window`() {
        val prompt = MockExamFeedbackBuilder.userPrompt(
            result("réponse ".repeat(2_000), "consigne ".repeat(500)),
            "TCF Canada",
        )
        assertTrue(prompt.length <= 10_000)
        assertFalse(prompt.contains("réponse ".repeat(1_500)))
    }

    @Test
    fun `empty expressive results are handled without fabricated content`() {
        val empty = MockExamResult(
            runId = "empty-run",
            profileId = "tcf-canada",
            startedAtEpochMillis = 1_000L,
            completedAtEpochMillis = 2_000L,
            skillScores = emptyMap(),
            completedWritingTasks = 0,
            completedSpeakingTasks = 0,
            wordCounts = emptyMap(),
            listeningAudioPlayedCount = 0,
            listeningQuestionCount = 0,
        )
        val prompt = MockExamFeedbackBuilder.userPrompt(empty, "TCF Canada")
        assertTrue(prompt.contains("Aucune production écrite ou orale"))
        assertFalse(prompt.contains("Réponse du candidat :"))
    }
}
