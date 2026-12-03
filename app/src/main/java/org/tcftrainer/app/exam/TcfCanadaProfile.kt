package org.tcftrainer.app.exam

object TcfCanadaProfile : ExamProfileProvider {
    override val profile = ExamProfile(
        id = "tcf-canada",
        title = "TCF Canada",
        subtitle = "Citoyenneté et démarches au Canada",
        description = "Quatre épreuves obligatoires : compréhension orale, compréhension écrite, expression écrite et expression orale.",
        sourceLabel = "France Éducation international — TCF Canada",
        sourceUrl = "https://www.france-education-international.fr/test/tcf-canada",
        verifiedOn = "2026-12-02",
        supplementaryPracticeSkills = setOf(ExamSkill.LANGUAGE_STRUCTURES),
        sections = listOf(
            ExamSection(
                id = "listening",
                skill = ExamSkill.LISTENING,
                title = "Compréhension orale",
                format = AssessmentFormat.MULTIPLE_CHOICE,
                mode = SectionMode.REQUIRED,
                durationMinutes = 35,
                questionCount = 39,
            ),
            ExamSection(
                id = "reading",
                skill = ExamSkill.READING,
                title = "Compréhension écrite",
                format = AssessmentFormat.MULTIPLE_CHOICE,
                mode = SectionMode.REQUIRED,
                durationMinutes = 60,
                questionCount = 39,
            ),
            ExamSection(
                id = "writing",
                skill = ExamSkill.WRITING,
                title = "Expression écrite",
                format = AssessmentFormat.WRITING_TASKS,
                mode = SectionMode.REQUIRED,
                durationMinutes = 60,
                taskCount = 3,
            ),
            ExamSection(
                id = "speaking",
                skill = ExamSkill.SPEAKING,
                title = "Expression orale",
                format = AssessmentFormat.ORAL_TASKS,
                mode = SectionMode.REQUIRED,
                durationMinutes = 12,
                taskCount = 3,
                preparationMinutes = 2,
            ),
        ),
    )
}
