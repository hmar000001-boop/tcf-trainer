package org.tcftrainer.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.tcftrainer.app.content.ExerciseCatalog
import org.tcftrainer.app.content.ExerciseKind
import org.tcftrainer.app.content.WordCounter
import org.tcftrainer.app.exam.ExamProfileCatalog
import org.tcftrainer.app.exam.ExamSkill

class ExerciseCatalogTest {
    @Test
    fun `exercise identifiers are unique and all quiz keys are valid`() {
        val exercises = ExerciseCatalog.all
        assertEquals(exercises.size, exercises.map { it.id }.toSet().size)
        exercises.filter { it.kind == ExerciseKind.QUIZ }.forEach { exercise ->
            assertTrue(exercise.options.size >= 2)
            assertTrue(exercise.options.any { it.id == exercise.correctOptionId })
        }
    }

    @Test
    fun `initial original content covers all five training skills`() {
        assertEquals(
            setOf(ExamSkill.LISTENING, ExamSkill.READING, ExamSkill.LANGUAGE_STRUCTURES, ExamSkill.WRITING, ExamSkill.SPEAKING),
            ExerciseCatalog.all.map { it.skill }.toSet(),
        )
        assertEquals(18, ExerciseCatalog.all.size)
    }


    @Test
    fun `original content has the planned skill distribution`() {
        val bySkill = ExerciseCatalog.all.groupingBy { it.skill }.eachCount()
        assertEquals(4, bySkill[ExamSkill.LISTENING])
        assertEquals(4, bySkill[ExamSkill.READING])
        assertEquals(4, bySkill[ExamSkill.LANGUAGE_STRUCTURES])
        assertEquals(3, bySkill[ExamSkill.WRITING])
        assertEquals(3, bySkill[ExamSkill.SPEAKING])
    }

    @Test
    fun `writing practice contains word limits`() {
        val writing = ExerciseCatalog.all.filter { it.kind == ExerciseKind.WRITING }
        assertEquals(3, writing.size)
        assertTrue(writing.all { it.minimumWords != null && it.maximumWords != null })
        assertEquals(60, writing.first { it.id == "write-introduction" }.minimumWords)
        assertEquals(180, writing.first { it.id == "write-opinion" }.maximumWords)
    }



    @Test
    fun `diagnostic question order follows the selected profile section order`() {
        val toutPublic = requireNotNull(ExamProfileCatalog.findById("tcf-tout-public"))
        val skills = ExerciseCatalog.diagnosticQuestions(toutPublic).map { it.skill }

        assertEquals(
            listOf(
                ExamSkill.LISTENING, ExamSkill.LISTENING, ExamSkill.LISTENING, ExamSkill.LISTENING,
                ExamSkill.LANGUAGE_STRUCTURES, ExamSkill.LANGUAGE_STRUCTURES,
                ExamSkill.LANGUAGE_STRUCTURES, ExamSkill.LANGUAGE_STRUCTURES,
                ExamSkill.READING, ExamSkill.READING, ExamSkill.READING, ExamSkill.READING,
            ),
            skills,
        )
    }

    @Test
    fun `writing word counter handles empty text and line breaks`() {
        assertEquals(0, WordCounter.count("  \n \t"))
        assertEquals(4, WordCounter.count("Bonjour,\n je suis là !"))
        assertEquals(3, WordCounter.count("L'été est beau"))
    }

    @Test
    fun `diagnostic content count matches the two agreed profiles`() {
        assertEquals(8, ExerciseCatalog.diagnosticQuestions(requireNotNull(ExamProfileCatalog.findById("tcf-canada"))).size)
        assertEquals(12, ExerciseCatalog.diagnosticQuestions(requireNotNull(ExamProfileCatalog.findById("tcf-tout-public"))).size)
    }
}
