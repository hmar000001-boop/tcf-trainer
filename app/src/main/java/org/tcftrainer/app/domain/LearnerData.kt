package org.tcftrainer.app.domain

import org.tcftrainer.app.exam.ExamSkill
import org.tcftrainer.app.mock.MockExamCheckpoint
import org.tcftrainer.app.mock.MockExamResult

/** The candidate's own learning choices. No institution or programme records are stored here. */
enum class LearningGoal(val label: String) {
    CITIZENSHIP("Citoyenneté canadienne"),
    EDUCATION("Études au Québec"),
    PERSONAL("Progresser en français"),
}

data class LearnerSettings(
    val isConfigured: Boolean = false,
    val firstName: String = "",
    val examProfileId: String = "tcf-canada",
    val learningGoal: LearningGoal = LearningGoal.CITIZENSHIP,
    val targetLevel: CefrLevel = CefrLevel.B1,
    val dailyStudyMinutes: Int = 30,
    val includeOptionalModules: Boolean = true,
)

data class SkillProgress(
    val diagnostic: SkillEstimate? = null,
    val attempts: Int = 0,
    val correctAnswers: Int = 0,
) {
    val accuracyPercent: Int?
        get() = if (attempts == 0) null else (correctAnswers * 100 / attempts).coerceIn(0, 100)
}

data class LearnerData(
    val settings: LearnerSettings = LearnerSettings(),
    val completedExerciseIds: Set<String> = emptySet(),
    val skillProgress: Map<ExamSkill, SkillProgress> = ExamSkill.entries.associateWith { SkillProgress() },
    val diagnosticCompletedAtEpochMillis: Long? = null,
    val writingDrafts: Map<String, String> = emptyMap(),
    val activeMockExam: MockExamCheckpoint? = null,
    val mockExamHistory: List<MockExamResult> = emptyList(),
) {
    val completedExerciseCount: Int get() = completedExerciseIds.size
    val totalAttempts: Int get() = skillProgress.values.sumOf { it.attempts }
    val totalCorrectAnswers: Int get() = skillProgress.values.sumOf { it.correctAnswers }
    val overallAccuracyPercent: Int?
        get() = if (totalAttempts == 0) null else totalCorrectAnswers * 100 / totalAttempts
}
