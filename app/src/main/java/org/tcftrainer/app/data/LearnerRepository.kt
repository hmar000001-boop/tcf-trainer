package org.tcftrainer.app.data

import kotlinx.coroutines.flow.Flow
import org.tcftrainer.app.domain.CefrLevel
import org.tcftrainer.app.domain.LearnerData
import org.tcftrainer.app.domain.LearnerSettings
import org.tcftrainer.app.domain.SkillEstimate
import org.tcftrainer.app.exam.ExamSkill
import org.tcftrainer.app.mock.MockExamCheckpoint
import org.tcftrainer.app.mock.MockExamResult

interface LearnerRepository {
    val data: Flow<LearnerData>

    suspend fun saveSettings(settings: LearnerSettings)
    suspend fun saveDiagnostic(estimates: Map<ExamSkill, SkillEstimate>)
    suspend fun recordQuizAnswer(exerciseId: String, skill: ExamSkill, correct: Boolean)
    suspend fun completePracticeExercise(exerciseId: String)
    suspend fun saveWritingDraft(exerciseId: String, text: String)
    suspend fun saveMockExamCheckpoint(checkpoint: MockExamCheckpoint?)
    suspend fun saveMockExamResult(result: MockExamResult)
    suspend fun clearAll()
}
