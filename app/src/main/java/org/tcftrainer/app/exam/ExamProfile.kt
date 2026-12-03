package org.tcftrainer.app.exam

/** A skill tested by an exam section. Keep this enum exam-neutral for future profiles. */
enum class ExamSkill {
    LISTENING,
    READING,
    LANGUAGE_STRUCTURES,
    WRITING,
    SPEAKING,
}

enum class SectionMode {
    REQUIRED,
    OPTIONAL,
}

enum class AssessmentFormat {
    MULTIPLE_CHOICE,
    WRITING_TASKS,
    ORAL_TASKS,
}

data class ExamSection(
    val id: String,
    val skill: ExamSkill,
    val title: String,
    val format: AssessmentFormat,
    val mode: SectionMode,
    val durationMinutes: Int,
    val questionCount: Int? = null,
    val taskCount: Int? = null,
    val preparationMinutes: Int? = null,
) {
    init {
        require(id.isNotBlank()) { "Section id must not be blank" }
        require(title.isNotBlank()) { "Section title must not be blank" }
        require(durationMinutes > 0) { "Section duration must be positive" }
        require(questionCount == null || questionCount > 0) { "Question count must be positive" }
        require(taskCount == null || taskCount > 0) { "Task count must be positive" }
        require(preparationMinutes == null || preparationMinutes >= 0) { "Preparation time cannot be negative" }
    }
}

data class ExamProfile(
    val id: String,
    val title: String,
    val subtitle: String,
    val description: String,
    val sections: List<ExamSection>,
    val sourceLabel: String,
    val sourceUrl: String,
    val verifiedOn: String,
    val supplementaryPracticeSkills: Set<ExamSkill> = emptySet(),
) {
    init {
        require(id.isNotBlank()) { "Profile id must not be blank" }
        require(title.isNotBlank()) { "Profile title must not be blank" }
        require(sections.isNotEmpty()) { "An exam profile must have at least one section" }
        require(sections.map { it.id }.distinct().size == sections.size) { "Section ids must be unique within a profile" }
        val assessedSkills = sections.map { it.skill }.toSet()
        require(supplementaryPracticeSkills.intersect(assessedSkills).isEmpty()) {
            "Supplementary practice skills must not duplicate an exam section"
        }
        require(sourceUrl.startsWith("https://")) { "Official source must use HTTPS" }
    }

    val requiredDurationMinutes: Int
        get() = sections.filter { it.mode == SectionMode.REQUIRED }.sumOf { it.durationMinutes }

    val optionalDurationMinutes: Int
        get() = sections.filter { it.mode == SectionMode.OPTIONAL }.sumOf { it.durationMinutes }
}

/**
 * Extension point for future TCF variants. A new profile supplies an ExamProfile and registers it
 * in ExamProfileCatalog; the diagnostic, study-plan and exam engines consume this contract.
 */
interface ExamProfileProvider {
    val profile: ExamProfile
}
