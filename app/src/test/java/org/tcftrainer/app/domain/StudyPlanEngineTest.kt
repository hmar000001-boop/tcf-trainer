package org.tcftrainer.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.tcftrainer.app.content.ExerciseCatalog
import org.tcftrainer.app.exam.ExamProfileCatalog
import org.tcftrainer.app.exam.ExamSkill

class StudyPlanEngineTest {
    @Test
    fun `weakest diagnosed skill gets first priority`() {
        val profile = requireNotNull(ExamProfileCatalog.findById("tcf-canada"))
        val data = LearnerData(
            settings = LearnerSettings(isConfigured = true, targetLevel = CefrLevel.B2),
            skillProgress = ExamSkill.entries.associateWith { skill ->
                val level = if (skill == ExamSkill.LISTENING) CefrLevel.A1 else CefrLevel.B2
                SkillProgress(diagnostic = SkillEstimate(level, 70, EstimateConfidence.LOW))
            },
        )

        val plan = StudyPlanEngine.createDailyPlan(profile, data, activityLimit = 1, dayOfYear = 1)

        assertEquals(ExamSkill.LISTENING, plan.single().exercise.skill)
        assertTrue(plan.single().reason.contains("Priorité"))
    }

    @Test
    fun `optional modules can be excluded from TCF tout public plan`() {
        val profile = requireNotNull(ExamProfileCatalog.findById("tcf-tout-public"))
        val data = LearnerData(
            settings = LearnerSettings(isConfigured = true, includeOptionalModules = false, dailyStudyMinutes = 90),
        )

        val plan = StudyPlanEngine.createDailyPlan(profile, data, activityLimit = 8, dayOfYear = 1)

        assertTrue(plan.isNotEmpty())
        assertFalse(plan.any { it.exercise.skill == ExamSkill.WRITING || it.exercise.skill == ExamSkill.SPEAKING })
    }

    @Test
    fun `remaining skills rotate while weakest skill remains first`() {
        val profile = requireNotNull(ExamProfileCatalog.findById("tcf-tout-public"))
        val data = LearnerData(settings = LearnerSettings(isConfigured = true, dailyStudyMinutes = 60))
        val firstDay = StudyPlanEngine.createDailyPlan(profile, data, activityLimit = 2, dayOfYear = 1)
        val secondDay = StudyPlanEngine.createDailyPlan(profile, data, activityLimit = 2, dayOfYear = 2)

        assertEquals(firstDay.first().exercise.skill, secondDay.first().exercise.skill)
        assertTrue(firstDay.last().exercise.skill != secondDay.last().exercise.skill)
    }

    @Test
    fun `daily plan stays within the learner time budget and uses several short activities`() {
        val profile = requireNotNull(ExamProfileCatalog.findById("tcf-canada"))
        val data = LearnerData(settings = LearnerSettings(isConfigured = true, dailyStudyMinutes = 30))

        val plan = StudyPlanEngine.createDailyPlan(profile, data, dayOfYear = 1)
        val plannedMinutes = plan.sumOf { it.durationMinutes }

        assertTrue(plan.size > 1)
        assertTrue(plannedMinutes in 20..30)
    }


    @Test
    fun `daily plans never exceed configured budgets or activity cap`() {
        val profiles = listOf(
            requireNotNull(ExamProfileCatalog.findById("tcf-canada")),
            requireNotNull(ExamProfileCatalog.findById("tcf-tout-public")),
        )
        for (profile in profiles) {
            for (minutes in 15..90 step 5) {
                val learner = LearnerData(
                    settings = LearnerSettings(
                        isConfigured = true,
                        dailyStudyMinutes = minutes,
                        includeOptionalModules = true,
                    ),
                )
                val plan = StudyPlanEngine.createDailyPlan(profile, learner, dayOfYear = 24)
                assertTrue(plan.size <= 10)
                assertTrue(plan.sumOf { it.durationMinutes } <= minutes)
            }
        }
    }

    @Test
    fun `TCF Canada plan can include supplementary grammar without treating it as an exam section`() {
        val profile = requireNotNull(ExamProfileCatalog.findById("tcf-canada"))
        val data = LearnerData(settings = LearnerSettings(isConfigured = true, dailyStudyMinutes = 90))

        val plan = StudyPlanEngine.createDailyPlan(profile, data, activityLimit = 10, dayOfYear = 4)

        assertTrue(plan.any { it.exercise.skill == ExamSkill.LANGUAGE_STRUCTURES })
        assertTrue(profile.sections.none { it.skill == ExamSkill.LANGUAGE_STRUCTURES })
    }

    @Test
    fun `activities are drawn from supported original content`() {
        val profile = requireNotNull(ExamProfileCatalog.findById("tcf-canada"))
        val plan = StudyPlanEngine.createDailyPlan(profile, LearnerData(), activityLimit = 3, dayOfYear = 8)
        assertTrue(plan.isNotEmpty())
        assertTrue(plan.all { activity -> ExerciseCatalog.findById(activity.exercise.id) != null })
    }
}
