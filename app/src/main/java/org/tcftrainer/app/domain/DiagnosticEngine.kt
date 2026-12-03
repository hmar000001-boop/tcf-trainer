package org.tcftrainer.app.domain

import org.tcftrainer.app.content.Exercise
import org.tcftrainer.app.exam.ExamProfile
import org.tcftrainer.app.exam.ExamSkill

/** Deterministic diagnostic scoring. Its output is explicitly an indicative learning estimate. */
object DiagnosticEngine {
    fun evaluate(
        profile: ExamProfile,
        questions: List<Exercise>,
        answers: Map<String, String>,
        selfAssessments: Map<ExamSkill, CefrLevel>,
    ): Map<ExamSkill, SkillEstimate> {
        val estimates = linkedMapOf<ExamSkill, SkillEstimate>()
        val examSkills = profile.sections.map { it.skill }.toSet()

        questions
            .filter { it.skill in examSkills }
            .groupBy { it.skill }
            .forEach { (skill, skillQuestions) ->
                val scoredQuestions = skillQuestions.filter { it.correctOptionId != null }
                if (scoredQuestions.isNotEmpty()) {
                    val correct = scoredQuestions.count { question ->
                        answers[question.id] == question.correctOptionId
                    }
                    val percent = (correct * 100 / scoredQuestions.size).coerceIn(0, 100)
                    estimates[skill] = SkillEstimate(
                        level = levelForPercent(percent),
                        scorePercent = percent,
                        confidence = if (scoredQuestions.size >= 8) {
                            EstimateConfidence.MODERATE
                        } else {
                            EstimateConfidence.LOW
                        },
                    )
                }
            }

        // Writing and speaking are self-reported in V1; local AI assessment arrives in V2.
        listOf(ExamSkill.WRITING, ExamSkill.SPEAKING).forEach { skill ->
            val level = selfAssessments[skill]
            if (level != null && skill in examSkills) {
                estimates[skill] = SkillEstimate(
                    level = level,
                    scorePercent = null,
                    confidence = EstimateConfidence.SELF_REPORTED,
                )
            }
        }
        return estimates
    }

    private fun levelForPercent(percent: Int): CefrLevel = when {
        percent >= 90 -> CefrLevel.B2
        percent >= 65 -> CefrLevel.B1
        percent >= 40 -> CefrLevel.A2
        else -> CefrLevel.A1
    }
}
