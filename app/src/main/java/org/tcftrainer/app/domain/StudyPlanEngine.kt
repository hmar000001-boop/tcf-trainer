package org.tcftrainer.app.domain

import org.tcftrainer.app.content.Exercise
import org.tcftrainer.app.content.ExerciseCatalog
import org.tcftrainer.app.exam.ExamProfile
import org.tcftrainer.app.exam.ExamSkill
import org.tcftrainer.app.exam.SectionMode
import java.time.LocalDate

/** A small, explainable V1 planner; later versions can replace the scoring policy. */
data class StudyActivity(
    val exercise: Exercise,
    val durationMinutes: Int,
    val reason: String,
)

object StudyPlanEngine {
    private const val MAX_DAILY_ACTIVITIES = 10

    /**
     * Builds a daily plan within the learner's time budget. Skills are selected round-robin in
     * priority order so a weak skill leads the plan without permanently starving other skills.
     */
    fun createDailyPlan(
        profile: ExamProfile,
        learnerData: LearnerData,
        exercises: List<Exercise> = ExerciseCatalog.all,
        activityLimit: Int = MAX_DAILY_ACTIVITIES,
        dayOfYear: Int = LocalDate.now().dayOfYear,
    ): List<StudyActivity> {
        require(activityLimit > 0) { "activityLimit must be positive" }

        val requiredSkills = profile.sections
            .filter { it.mode == SectionMode.REQUIRED }
            .map { it.skill }
            .toSet()
        val optionalSkills = if (learnerData.settings.includeOptionalModules) {
            profile.sections.filter { it.mode == SectionMode.OPTIONAL }.map { it.skill }.toSet()
        } else emptySet()
        // Supplementary practice (for example, grammar reinforcement for TCF Canada) may
        // appear in the learning plan without being presented as an official exam section.
        val eligibleSkills = (requiredSkills + optionalSkills + profile.supplementaryPracticeSkills).toList()
        if (eligibleSkills.isEmpty()) return emptyList()

        val rankedSkills = eligibleSkills.sortedWith(
            compareByDescending<ExamSkill> { skillPriority(it, learnerData) }
                .thenBy { it.ordinal },
        )
        val rotatingSkills = rotateAfterPriority(rankedSkills, dayOfYear)
        val completedIds = learnerData.completedExerciseIds
        val queues = rotatingSkills.associateWith { skill ->
            val skillExercises = exercises.filter { it.skill == skill }
            skillExercises.filterNot { it.id in completedIds } + skillExercises.filter { it.id in completedIds }
        }
        val positions = rotatingSkills.associateWith { 0 }.toMutableMap()
        val chosen = mutableListOf<StudyActivity>()
        val chosenIds = mutableSetOf<String>()
        val budgetMinutes = learnerData.settings.dailyStudyMinutes.coerceAtLeast(1)
        var plannedMinutes = 0

        while (chosen.size < activityLimit && plannedMinutes < budgetMinutes) {
            var addedThisRound = false
            for (skill in rotatingSkills) {
                if (chosen.size >= activityLimit || plannedMinutes >= budgetMinutes) break
                val queue = queues[skill].orEmpty()
                val fromIndex = positions[skill] ?: 0
                val remainingMinutes = budgetMinutes - plannedMinutes
                val candidateIndex = (fromIndex until queue.size).firstOrNull { index ->
                    val candidate = queue[index]
                    candidate.id !in chosenIds && candidate.suggestedMinutes <= remainingMinutes
                } ?: continue

                val exercise = queue[candidateIndex]
                positions[skill] = candidateIndex + 1
                chosenIds += exercise.id
                plannedMinutes += exercise.suggestedMinutes
                chosen += StudyActivity(
                    exercise = exercise,
                    durationMinutes = exercise.suggestedMinutes,
                    reason = recommendationReason(skill, learnerData),
                )
                addedThisRound = true
            }
            if (!addedThisRound) break
        }
        return chosen
    }

    private fun skillPriority(skill: ExamSkill, learnerData: LearnerData): Int {
        val progress = learnerData.skillProgress[skill]
        val estimate = progress?.diagnostic
        val levelGap = estimate?.let { learnerData.settings.targetLevel.rank - it.level.rank } ?: 0
        val observedWeakness = progress?.accuracyPercent?.let { 100 - it } ?: 0
        return levelGap * 100 + observedWeakness
    }

    private fun rotateAfterPriority(skills: List<ExamSkill>, dayOfYear: Int): List<ExamSkill> {
        if (skills.size <= 1) return skills
        val remainder = skills.drop(1)
        val offset = (dayOfYear - 1).coerceAtLeast(0) % remainder.size
        return listOf(skills.first()) + remainder.drop(offset) + remainder.take(offset)
    }

    private fun recommendationReason(skill: ExamSkill, learnerData: LearnerData): String {
        val progress = learnerData.skillProgress[skill]
        val estimate = progress?.diagnostic
        return when {
            estimate == null && progress?.accuracyPercent == null ->
                "Pour établir tes premiers repères en ${skillLabel(skill)}."
            estimate != null && estimate.level.rank < learnerData.settings.targetLevel.rank ->
                "Priorité : renforcer ${skillLabel(skill)} avant ton objectif ${learnerData.settings.targetLevel.label}."
            progress.accuracyPercent?.let { it < 70 } == true ->
                "Tes réponses montrent qu'un entraînement supplémentaire en ${skillLabel(skill)} sera utile."
            else -> "Pour entretenir tes acquis en ${skillLabel(skill)}."
        }
    }

    private fun skillLabel(skill: ExamSkill): String = when (skill) {
        ExamSkill.LISTENING -> "compréhension orale"
        ExamSkill.READING -> "compréhension écrite"
        ExamSkill.LANGUAGE_STRUCTURES -> "grammaire"
        ExamSkill.WRITING -> "expression écrite"
        ExamSkill.SPEAKING -> "expression orale"
    }
}
