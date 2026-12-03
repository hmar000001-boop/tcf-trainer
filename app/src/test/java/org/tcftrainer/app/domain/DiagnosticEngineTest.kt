package org.tcftrainer.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.tcftrainer.app.content.ExerciseCatalog
import org.tcftrainer.app.exam.ExamProfileCatalog
import org.tcftrainer.app.exam.ExamSkill

class DiagnosticEngineTest {
    @Test
    fun `TCF Canada diagnostic returns four skill estimates and excludes language structures`() {
        val profile = requireNotNull(ExamProfileCatalog.findById("tcf-canada"))
        val questions = ExerciseCatalog.diagnosticQuestions(profile)
        val answers = questions.associate { it.id to requireNotNull(it.correctOptionId) }
        val self = mapOf(ExamSkill.WRITING to CefrLevel.B1, ExamSkill.SPEAKING to CefrLevel.A2)

        val result = DiagnosticEngine.evaluate(profile, questions, answers, self)

        assertEquals(setOf(ExamSkill.LISTENING, ExamSkill.READING, ExamSkill.WRITING, ExamSkill.SPEAKING), result.keys)
        assertFalse(result.containsKey(ExamSkill.LANGUAGE_STRUCTURES))
        assertEquals(CefrLevel.B2, result.getValue(ExamSkill.LISTENING).level)
        assertEquals(100, result.getValue(ExamSkill.READING).scorePercent)
        assertEquals(EstimateConfidence.SELF_REPORTED, result.getValue(ExamSkill.WRITING).confidence)
    }

    @Test
    fun `TCF tout public diagnostic includes language structures`() {
        val profile = requireNotNull(ExamProfileCatalog.findById("tcf-tout-public"))
        val questions = ExerciseCatalog.diagnosticQuestions(profile)
        val result = DiagnosticEngine.evaluate(
            profile = profile,
            questions = questions,
            answers = emptyMap(),
            selfAssessments = mapOf(ExamSkill.WRITING to CefrLevel.A2, ExamSkill.SPEAKING to CefrLevel.B1),
        )

        assertTrue(result.containsKey(ExamSkill.LANGUAGE_STRUCTURES))
        assertEquals(CefrLevel.A1, result.getValue(ExamSkill.LANGUAGE_STRUCTURES).level)
    }

    @Test
    fun `optional expression skills stay absent when the learner skips self assessment`() {
        val profile = requireNotNull(ExamProfileCatalog.findById("tcf-tout-public"))
        val questions = ExerciseCatalog.diagnosticQuestions(profile)

        val result = DiagnosticEngine.evaluate(profile, questions, emptyMap(), emptyMap())

        assertFalse(result.containsKey(ExamSkill.WRITING))
        assertFalse(result.containsKey(ExamSkill.SPEAKING))
        assertTrue(result.containsKey(ExamSkill.LANGUAGE_STRUCTURES))
    }


    @Test
    fun `diagnostic ignores questions for skills outside the selected exam profile`() {
        val profile = requireNotNull(ExamProfileCatalog.findById("tcf-canada"))
        val supplementalGrammarQuestion = ExerciseCatalog.all.first { it.skill == ExamSkill.LANGUAGE_STRUCTURES }

        val result = DiagnosticEngine.evaluate(
            profile = profile,
            questions = listOf(supplementalGrammarQuestion),
            answers = mapOf(supplementalGrammarQuestion.id to supplementalGrammarQuestion.correctOptionId!!),
            selfAssessments = emptyMap(),
        )

        assertFalse(result.containsKey(ExamSkill.LANGUAGE_STRUCTURES))
        assertTrue(result.isEmpty())
    }

    @Test
    fun `short diagnostic results are marked as low confidence`() {
        val profile = requireNotNull(ExamProfileCatalog.findById("tcf-canada"))
        val question = ExerciseCatalog.diagnosticQuestions(profile).first()
        val result = DiagnosticEngine.evaluate(profile, listOf(question), emptyMap(), emptyMap())

        assertEquals(EstimateConfidence.LOW, result.getValue(question.skill).confidence)
    }
}
