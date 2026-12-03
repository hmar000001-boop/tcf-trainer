package org.tcftrainer.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.tcftrainer.app.domain.CefrLevel
import org.tcftrainer.app.domain.EstimateConfidence
import org.tcftrainer.app.domain.LearnerData
import org.tcftrainer.app.domain.LearnerSettings
import org.tcftrainer.app.domain.LearningGoal
import org.tcftrainer.app.domain.SkillEstimate
import org.tcftrainer.app.domain.SkillProgress
import org.tcftrainer.app.exam.ExamProfileCatalog
import org.tcftrainer.app.exam.ExamSkill
import org.tcftrainer.app.mock.MockExamCheckpoint
import org.tcftrainer.app.mock.MockExamResult
import org.tcftrainer.app.mock.MockExamPersistenceCodec
import java.util.Locale

private val Context.tcfTrainerDataStore by preferencesDataStore(name = "tcf_trainer_preferences")

/**
 * Small, transactional local store for V1 preferences and progress.
 * Exercise content lives in the versioned app bundle; only candidate data is persisted here.
 */
class PreferencesLearnerRepository(context: Context) : LearnerRepository {
    private val store = context.applicationContext.tcfTrainerDataStore

    override val data: Flow<LearnerData> = store.data.map(::toLearnerData)

    override suspend fun saveSettings(settings: LearnerSettings) {
        require(ExamProfileCatalog.findById(settings.examProfileId) != null) {
            "Unsupported exam profile: ${settings.examProfileId}"
        }
        store.edit { preferences ->
            val previousProfileId = preferences[Keys.profileId]
            val previouslyIncludedOptionalModules = preferences[Keys.includeOptionalModules] ?: true
            if (previousProfileId != null && previousProfileId != settings.examProfileId) {
                // A checkpoint is tied to a concrete profile format; do not resume it under another exam.
                preferences.remove(Keys.activeMockExam)
                ExamSkill.entries.forEach { skill ->
                    preferences.remove(diagnosticLevelKey(skill))
                    preferences.remove(diagnosticScoreKey(skill))
                    preferences.remove(diagnosticConfidenceKey(skill))
                }
                preferences.remove(Keys.diagnosticCompletedAt)
            } else if (
                settings.examProfileId == "tcf-tout-public" &&
                previouslyIncludedOptionalModules != settings.includeOptionalModules
            ) {
                // The optional-module choice changes the mock plan, so invalidate any active run.
                preferences.remove(Keys.activeMockExam)
                if (previouslyIncludedOptionalModules && !settings.includeOptionalModules) {
                    listOf(ExamSkill.WRITING, ExamSkill.SPEAKING).forEach { skill ->
                        preferences.remove(diagnosticLevelKey(skill))
                        preferences.remove(diagnosticScoreKey(skill))
                        preferences.remove(diagnosticConfidenceKey(skill))
                    }
                }
            }
            preferences[Keys.configured] = settings.isConfigured
            preferences[Keys.firstName] = settings.firstName.trim().take(40)
            preferences[Keys.profileId] = settings.examProfileId
            preferences[Keys.learningGoal] = settings.learningGoal.name
            preferences[Keys.targetLevel] = settings.targetLevel.name
            preferences[Keys.dailyMinutes] = settings.dailyStudyMinutes.coerceIn(15, 90)
            preferences[Keys.includeOptionalModules] = settings.includeOptionalModules
        }
    }

    override suspend fun saveDiagnostic(estimates: Map<ExamSkill, SkillEstimate>) {
        store.edit { preferences ->
            ExamSkill.entries.forEach { skill ->
                preferences.remove(diagnosticLevelKey(skill))
                preferences.remove(diagnosticScoreKey(skill))
                preferences.remove(diagnosticConfidenceKey(skill))
            }
            estimates.forEach { (skill, estimate) ->
                preferences[diagnosticLevelKey(skill)] = estimate.level.rank
                estimate.scorePercent?.let { preferences[diagnosticScoreKey(skill)] = it }
                    ?: preferences.remove(diagnosticScoreKey(skill))
                preferences[diagnosticConfidenceKey(skill)] = estimate.confidence.name
            }
            preferences[Keys.diagnosticCompletedAt] = System.currentTimeMillis()
        }
    }

    override suspend fun recordQuizAnswer(exerciseId: String, skill: ExamSkill, correct: Boolean) {
        store.edit { preferences ->
            val attemptsKey = attemptsKey(skill)
            val correctKey = correctKey(skill)
            preferences[attemptsKey] = (preferences[attemptsKey] ?: 0) + 1
            if (correct) preferences[correctKey] = (preferences[correctKey] ?: 0) + 1
            val completed = preferences[Keys.completedExercises].orEmpty().toMutableSet()
            completed += exerciseId
            preferences[Keys.completedExercises] = completed
        }
    }

    override suspend fun completePracticeExercise(exerciseId: String) {
        store.edit { preferences ->
            val completed = preferences[Keys.completedExercises].orEmpty().toMutableSet()
            completed += exerciseId
            preferences[Keys.completedExercises] = completed
        }
    }

    override suspend fun saveWritingDraft(exerciseId: String, text: String) {
        store.edit { preferences ->
            val key = stringPreferencesKey("draft_${safeKey(exerciseId)}")
            if (text.isBlank()) preferences.remove(key) else preferences[key] = text.take(20_000)
        }
    }

    override suspend fun saveMockExamCheckpoint(checkpoint: MockExamCheckpoint?) {
        store.edit { preferences ->
            if (checkpoint == null) preferences.remove(Keys.activeMockExam)
            else preferences[Keys.activeMockExam] = MockExamPersistenceCodec.encodeCheckpoint(checkpoint)
        }
    }

    override suspend fun saveMockExamResult(result: MockExamResult) {
        store.edit { preferences ->
            val oldResults = preferences[Keys.mockExamHistory].orEmpty()
                .mapNotNull(MockExamPersistenceCodec::decodeResult)
            val updated = (oldResults.filterNot { it.runId == result.runId } + result)
                .sortedByDescending { it.completedAtEpochMillis }
                .take(MAX_STORED_MOCK_RESULTS)
            preferences[Keys.mockExamHistory] = updated.map(MockExamPersistenceCodec::encodeResult).toSet()
            preferences.remove(Keys.activeMockExam)
        }
    }

    override suspend fun clearAll() {
        store.edit { it.clear() }
    }

    private fun toLearnerData(preferences: Preferences): LearnerData {
        val settings = LearnerSettings(
            isConfigured = preferences[Keys.configured] ?: false,
            firstName = preferences[Keys.firstName].orEmpty(),
            examProfileId = preferences[Keys.profileId] ?: "tcf-canada",
            learningGoal = runCatching {
                LearningGoal.valueOf(preferences[Keys.learningGoal] ?: LearningGoal.CITIZENSHIP.name)
            }.getOrDefault(LearningGoal.CITIZENSHIP),
            targetLevel = CefrLevel.fromName(preferences[Keys.targetLevel]),
            dailyStudyMinutes = (preferences[Keys.dailyMinutes] ?: 30).coerceIn(15, 90),
            includeOptionalModules = preferences[Keys.includeOptionalModules] ?: true,
        )

        val progress = ExamSkill.entries.associateWith { skill ->
            val level = preferences[diagnosticLevelKey(skill)]?.let(CefrLevel::fromRank)
            val confidence = preferences[diagnosticConfidenceKey(skill)]?.let { name ->
                runCatching { EstimateConfidence.valueOf(name) }.getOrNull()
            }
            val diagnostic = if (level != null && confidence != null) {
                SkillEstimate(level, preferences[diagnosticScoreKey(skill)], confidence)
            } else null
            SkillProgress(
                diagnostic = diagnostic,
                attempts = preferences[attemptsKey(skill)] ?: 0,
                correctAnswers = preferences[correctKey(skill)] ?: 0,
            )
        }

        val drafts = preferences.asMap().mapNotNull { (key, value) ->
            if (key.name.startsWith("draft_") && value is String) {
                key.name.removePrefix("draft_") to value
            } else null
        }.toMap()

        return LearnerData(
            settings = settings,
            completedExerciseIds = preferences[Keys.completedExercises].orEmpty(),
            skillProgress = progress,
            diagnosticCompletedAtEpochMillis = preferences[Keys.diagnosticCompletedAt],
            writingDrafts = drafts,
            activeMockExam = MockExamPersistenceCodec.decodeCheckpoint(preferences[Keys.activeMockExam]),
            mockExamHistory = preferences[Keys.mockExamHistory].orEmpty()
                .mapNotNull(MockExamPersistenceCodec::decodeResult)
                .sortedByDescending { it.completedAtEpochMillis },
        )
    }

    private fun safeKey(value: String): String = value.lowercase(Locale.ROOT)
        .filter { it.isLetterOrDigit() || it == '-' || it == '_' }
        .take(80)

    private fun skillKey(prefix: String, skill: ExamSkill) =
        intPreferencesKey("${prefix}_${skill.name.lowercase(Locale.ROOT)}")

    private fun diagnosticLevelKey(skill: ExamSkill) = skillKey("diagnostic_level", skill)
    private fun diagnosticScoreKey(skill: ExamSkill) = skillKey("diagnostic_score", skill)
    private fun attemptsKey(skill: ExamSkill) = skillKey("practice_attempts", skill)
    private fun correctKey(skill: ExamSkill) = skillKey("practice_correct", skill)
    private fun diagnosticConfidenceKey(skill: ExamSkill) =
        stringPreferencesKey("diagnostic_confidence_${skill.name.lowercase(Locale.ROOT)}")

    private object Keys {
        val configured = booleanPreferencesKey("configured")
        val firstName = stringPreferencesKey("first_name")
        val profileId = stringPreferencesKey("exam_profile_id")
        val learningGoal = stringPreferencesKey("learning_goal")
        val targetLevel = stringPreferencesKey("target_level")
        val dailyMinutes = intPreferencesKey("daily_study_minutes")
        val includeOptionalModules = booleanPreferencesKey("include_optional_modules")
        val completedExercises = stringSetPreferencesKey("completed_exercises")
        val diagnosticCompletedAt = longPreferencesKey("diagnostic_completed_at")
        val activeMockExam = stringPreferencesKey("active_mock_exam")
        val mockExamHistory = stringSetPreferencesKey("mock_exam_history")
    }

    private companion object { const val MAX_STORED_MOCK_RESULTS = 10 }
}
