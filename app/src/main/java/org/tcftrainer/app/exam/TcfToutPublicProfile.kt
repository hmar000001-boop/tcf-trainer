package org.tcftrainer.app.exam

object TcfToutPublicProfile : ExamProfileProvider {
    override val profile = ExamProfile(
        id = "tcf-tout-public",
        title = "TCF tout public",
        subtitle = "Français général — épreuves modulaires",
        description = "Trois épreuves QCM obligatoires et deux épreuves d'expression facultatives.",
        sourceLabel = "France Éducation international — TCF tout public",
        sourceUrl = "https://www.france-education-international.fr/test/tcf-tout-public",
        verifiedOn = "2026-12-02",
        sections = listOf(
            ExamSection(
                id = "listening",
                skill = ExamSkill.LISTENING,
                title = "Compréhension orale",
                format = AssessmentFormat.MULTIPLE_CHOICE,
                mode = SectionMode.REQUIRED,
                durationMinutes = 25,
                questionCount = 29,
            ),
            ExamSection(
                id = "language-structures",
                skill = ExamSkill.LANGUAGE_STRUCTURES,
                title = "Maîtrise des structures de la langue",
                format = AssessmentFormat.MULTIPLE_CHOICE,
                mode = SectionMode.REQUIRED,
                durationMinutes = 15,
                questionCount = 18,
            ),
            ExamSection(
                id = "reading",
                skill = ExamSkill.READING,
                title = "Compréhension écrite",
                format = AssessmentFormat.MULTIPLE_CHOICE,
                mode = SectionMode.REQUIRED,
                durationMinutes = 45,
                questionCount = 29,
            ),
            ExamSection(
                id = "writing",
                skill = ExamSkill.WRITING,
                title = "Expression écrite",
                format = AssessmentFormat.WRITING_TASKS,
                mode = SectionMode.OPTIONAL,
                durationMinutes = 60,
                taskCount = 3,
            ),
            ExamSection(
                id = "speaking",
                skill = ExamSkill.SPEAKING,
                title = "Expression orale",
                format = AssessmentFormat.ORAL_TASKS,
                mode = SectionMode.OPTIONAL,
                durationMinutes = 12,
                taskCount = 3,
                preparationMinutes = 2,
            ),
        ),
    )
}
