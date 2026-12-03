package org.tcftrainer.app.content

import org.tcftrainer.app.domain.CefrLevel
import org.tcftrainer.app.exam.ExamSkill

enum class ExerciseKind {
    QUIZ,
    WRITING,
    SPEAKING,
}

data class ExerciseOption(val id: String, val text: String)

data class Exercise(
    val id: String,
    val skill: ExamSkill,
    val title: String,
    val level: CefrLevel,
    val kind: ExerciseKind,
    val instruction: String,
    val prompt: String,
    val options: List<ExerciseOption> = emptyList(),
    val correctOptionId: String? = null,
    val explanation: String? = null,
    val listeningScript: String? = null,
    val readingText: String? = null,
    val minimumWords: Int? = null,
    val maximumWords: Int? = null,
    val speakingDurationMinutes: Int? = null,
    val suggestedMinutes: Int = 10,
) {
    init {
        require(id.isNotBlank())
        require(title.isNotBlank())
        require(prompt.isNotBlank())
        require(suggestedMinutes > 0) { "Suggested duration must be positive" }
        require(speakingDurationMinutes == null || speakingDurationMinutes > 0) {
            "Speaking duration must be positive when supplied"
        }
        if (kind == ExerciseKind.QUIZ) {
            require(options.size >= 2) { "Quiz exercises must have at least two options" }
            require(correctOptionId != null && options.any { it.id == correctOptionId }) {
                "A quiz must have a correct option contained in its options"
            }
        }
        require((minimumWords == null) == (maximumWords == null)) {
            "Writing word limits must be supplied together"
        }
        if (minimumWords != null && maximumWords != null) {
            require(minimumWords > 0 && maximumWords >= minimumWords)
        }
    }
}
