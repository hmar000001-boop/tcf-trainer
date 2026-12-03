package org.tcftrainer.app.mock

import org.tcftrainer.app.ai.SpeakingTask
import org.tcftrainer.app.ai.WritingTask
import org.tcftrainer.app.content.ExerciseCatalog
import org.tcftrainer.app.content.WordCounter
import org.tcftrainer.app.exam.AssessmentFormat
import org.tcftrainer.app.exam.ExamProfile
import org.tcftrainer.app.exam.ExamSkill
import org.tcftrainer.app.exam.SectionMode
import java.util.Random

/** A practice question written for TCF Trainer; it is not an official or recalled exam item. */
data class MockQuestion(
    val id: String,
    val skill: ExamSkill,
    val title: String,
    val stimulus: String,
    val question: String,
    val options: List<MockOption>,
    val correctOptionId: String,
    val explanation: String,
    val levelLabel: String,
) {
    init {
        require(id.isNotBlank() && title.isNotBlank() && question.isNotBlank())
        require(options.size >= 2 && options.map { it.id }.distinct().size == options.size)
        require(options.any { it.id == correctOptionId })
        require(stimulus.isNotBlank())
    }
}

data class MockOption(val id: String, val text: String) {
    init { require(id.isNotBlank() && text.isNotBlank()) }
}

sealed interface MockExamItem {
    val id: String
    val skill: ExamSkill

    data class Question(val question: MockQuestion) : MockExamItem {
        override val id: String get() = question.id
        override val skill: ExamSkill get() = question.skill
    }

    data class Writing(
        override val id: String,
        val task: WritingTask,
        val prompt: String,
    ) : MockExamItem {
        override val skill = ExamSkill.WRITING
    }

    data class Speaking(
        override val id: String,
        val task: SpeakingTask,
        val prompt: String,
    ) : MockExamItem {
        override val skill = ExamSkill.SPEAKING
    }
}

data class MockExamSection(
    val id: String,
    val title: String,
    val skill: ExamSkill,
    val durationSeconds: Long,
    val items: List<MockExamItem>,
    val matchesExamProfile: Boolean,
) {
    init {
        require(id.isNotBlank() && title.isNotBlank())
        require(durationSeconds > 0 && items.isNotEmpty())
        require(items.all { it.skill == skill })
    }
}

data class MockExamPlan(
    val profileId: String,
    val profileTitle: String,
    val seed: Long,
    val includesOptionalModules: Boolean,
    val sections: List<MockExamSection>,
    /** Increment when the bundled question/task definitions change incompatibly. */
    val contentVersion: Int = MockExamPlanBuilder.CURRENT_CONTENT_VERSION,
) {
    init {
        require(profileId.isNotBlank() && profileTitle.isNotBlank())
        require(contentVersion > 0)
        require(sections.isNotEmpty())
        require(sections.map { it.id }.distinct().size == sections.size)
        require(sections.flatMap { it.items }.map { it.id }.distinct().size == sections.sumOf { it.items.size })
    }

    val totalDurationSeconds: Long get() = sections.sumOf { it.durationSeconds }
    val totalQuestionCount: Int get() = sections.sumOf { section -> section.items.count { it is MockExamItem.Question } }
}

object MockExamPlanBuilder {
    fun build(
        profile: ExamProfile,
        includeOptionalModules: Boolean,
        seed: Long,
        questionBank: List<MockQuestion> = MockExamQuestionBank.all,
    ): MockExamPlan {
        val random = Random(seed)
        val sections = profile.sections
            .filter { it.mode == SectionMode.REQUIRED || includeOptionalModules }
            .map { section ->
                val items = when (section.format) {
                    AssessmentFormat.MULTIPLE_CHOICE -> {
                        val expectedCount = requireNotNull(section.questionCount) {
                            "Missing question count for ${section.id}"
                        }
                        val available = questionBank.filter { it.skill == section.skill }
                        require(available.size >= expectedCount) {
                            "Not enough original ${section.skill} practice questions: ${available.size}/$expectedCount"
                        }
                        available.shuffled(random).take(expectedCount).map { MockExamItem.Question(it) }
                    }
                    AssessmentFormat.WRITING_TASKS -> WritingTask.entries.mapIndexed { index, task ->
                        MockExamItem.Writing(
                            id = "${section.id}-${task.name.lowercase()}",
                            task = task,
                            prompt = writingPrompt(index, task),
                        )
                    }
                    AssessmentFormat.ORAL_TASKS -> SpeakingTask.entries.mapIndexed { index, task ->
                        MockExamItem.Speaking(
                            id = "${section.id}-${task.name.lowercase()}",
                            task = task,
                            prompt = speakingPrompt(index, task),
                        )
                    }
                }
                MockExamSection(
                    id = section.id,
                    title = section.title,
                    skill = section.skill,
                    durationSeconds = section.durationMinutes * 60L,
                    items = items,
                    matchesExamProfile = true,
                )
            }
        return MockExamPlan(profile.id, profile.title, seed, includeOptionalModules, sections)
    }

    const val CURRENT_CONTENT_VERSION = 1

    private fun writingPrompt(index: Int, task: WritingTask): String = when (index) {
        0 -> "Vous avez participé récemment à une activité dans votre quartier. Écrivez un message à un proche pour raconter cette expérience, décrire ce que vous avez fait et expliquer ce qui vous a plu."
        1 -> "Un média local prépare un dossier sur les nouvelles habitudes de travail. Rédigez un texte destiné aux lecteurs : racontez une expérience ou présentez votre point de vue, avec des exemples précis."
        else -> "Deux personnes défendent des points de vue différents sur la place des transports en commun dans les villes. Présentez les deux positions, comparez-les et défendez votre opinion avec des arguments et des exemples."
    } + "\n\n${task.guidance} (${task.minWords} à ${task.maxWords} mots)."

    private fun speakingPrompt(index: Int, task: SpeakingTask): String = when (index) {
        0 -> "Présentez-vous. Parlez de votre parcours, de votre quotidien, de vos activités et d'un projet qui vous tient à cœur. L'examinateur pourra vous demander des précisions."
        1 -> "Vous souhaitez vous inscrire à une activité culturelle. Vous téléphonez à l'organisateur pour obtenir des renseignements sur le contenu, les horaires, le coût, le lieu et les conditions d'inscription. Posez des questions et réagissez aux réponses."
        else -> "Selon vous, les bibliothèques et les lieux culturels ont-ils encore un rôle essentiel dans la vie des villes ? Présentez votre opinion, justifiez-la, donnez des exemples et répondez aux objections possibles."
    } + "\n\n${task.description}"
}

data class MockExamCheckpoint(
    val runId: String,
    val profileId: String,
    val seed: Long,
    val includesOptionalModules: Boolean,
    val sectionIndex: Int,
    val itemIndex: Int,
    val startedAtEpochMillis: Long,
    val sectionDeadlineEpochMillis: Long,
    val answers: Map<String, String> = emptyMap(),
    val audioPlayedItemIds: Set<String> = emptySet(),
    val flaggedItemIds: Set<String> = emptySet(),
    val status: MockExamStatus = MockExamStatus.IN_PROGRESS,
    val completedAtEpochMillis: Long? = null,
    val contentVersion: Int = MockExamPlanBuilder.CURRENT_CONTENT_VERSION,
) {
    init {
        require(runId.isNotBlank() && profileId.isNotBlank())
        require(sectionIndex >= 0 && itemIndex >= 0)
        require(startedAtEpochMillis > 0 && sectionDeadlineEpochMillis >= startedAtEpochMillis)
        require(contentVersion > 0)
        require((status == MockExamStatus.COMPLETED) == (completedAtEpochMillis != null)) {
            "Only completed simulations may have a completion timestamp"
        }
        require(completedAtEpochMillis == null || completedAtEpochMillis >= startedAtEpochMillis) {
            "Completion cannot precede the mock start time"
        }
    }
}

enum class MockExamStatus { IN_PROGRESS, COMPLETED, ABANDONED }

object MockExamRunner {
    fun start(plan: MockExamPlan, nowEpochMillis: Long, runId: String = "mock-$nowEpochMillis"): MockExamCheckpoint {
        require(nowEpochMillis > 0)
        return MockExamCheckpoint(
            runId = runId,
            profileId = plan.profileId,
            seed = plan.seed,
            includesOptionalModules = plan.includesOptionalModules,
            sectionIndex = 0,
            itemIndex = 0,
            startedAtEpochMillis = nowEpochMillis,
            sectionDeadlineEpochMillis = nowEpochMillis + plan.sections.first().durationSeconds * 1_000,
            contentVersion = plan.contentVersion,
        )
    }

    fun saveAnswer(
        plan: MockExamPlan,
        checkpoint: MockExamCheckpoint,
        itemId: String,
        answer: String,
        nowEpochMillis: Long,
    ): MockExamCheckpoint {
        validateActiveItem(plan, checkpoint, itemId, nowEpochMillis)
        require(answer.length <= MAX_ANSWER_CHARS) { "Answer is too long" }
        return checkpoint.copy(answers = checkpoint.answers + (itemId to answer))
    }

    fun advance(plan: MockExamPlan, checkpoint: MockExamCheckpoint, nowEpochMillis: Long): MockExamCheckpoint {
        validateCheckpoint(plan, checkpoint)
        require(nowEpochMillis >= checkpoint.startedAtEpochMillis) { "Device time moved before the mock start time" }
        check(checkpoint.status == MockExamStatus.IN_PROGRESS)
        // A delayed UI tick must never let a late tap advance a question in an expired section.
        if (nowEpochMillis >= checkpoint.sectionDeadlineEpochMillis) {
            return normalizeAfterResume(plan, checkpoint, nowEpochMillis)
        }
        val section = plan.sections[checkpoint.sectionIndex]
        return if (checkpoint.itemIndex + 1 < section.items.size) {
            checkpoint.copy(itemIndex = checkpoint.itemIndex + 1)
        } else {
            advanceSection(plan, checkpoint, nowEpochMillis, usePreviousDeadline = false)
        }
    }

    /**
     * Applies elapsed wall-clock time after a pause/process death. Expired sections are skipped,
     * and their scheduled time is carried forward so the mock cannot gain extra time on resume.
     */
    fun normalizeAfterResume(
        plan: MockExamPlan,
        checkpoint: MockExamCheckpoint,
        nowEpochMillis: Long,
    ): MockExamCheckpoint {
        validateCheckpoint(plan, checkpoint)
        require(nowEpochMillis >= checkpoint.startedAtEpochMillis) { "Device time moved before the mock start time" }
        if (checkpoint.status != MockExamStatus.IN_PROGRESS) return checkpoint
        var current = checkpoint
        var guard = 0
        while (current.status == MockExamStatus.IN_PROGRESS && nowEpochMillis >= current.sectionDeadlineEpochMillis) {
            current = advanceSection(plan, current, nowEpochMillis, usePreviousDeadline = true)
            guard += 1
            check(guard <= plan.sections.size) { "Invalid mock exam timer progression" }
        }
        return current
    }


    /** Move to another item in the current section without changing the section deadline. */
    fun navigateToItem(
        plan: MockExamPlan,
        checkpoint: MockExamCheckpoint,
        itemId: String,
        nowEpochMillis: Long,
    ): MockExamCheckpoint {
        validateCheckpoint(plan, checkpoint)
        check(checkpoint.status == MockExamStatus.IN_PROGRESS) { "The mock exam is not active" }
        require(nowEpochMillis >= checkpoint.startedAtEpochMillis) { "Device time moved before the mock start time" }
        require(nowEpochMillis < checkpoint.sectionDeadlineEpochMillis) { "The section time has expired" }
        val section = plan.sections[checkpoint.sectionIndex]
        val targetIndex = section.items.indexOfFirst { it.id == itemId }
        require(targetIndex >= 0) { "Navigation is limited to the active section" }
        return checkpoint.copy(itemIndex = targetIndex)
    }

    /** Mark or unmark the active item for review before the section is submitted. */
    fun setFlagged(
        plan: MockExamPlan,
        checkpoint: MockExamCheckpoint,
        itemId: String,
        flagged: Boolean,
        nowEpochMillis: Long,
    ): MockExamCheckpoint {
        validateActiveItem(plan, checkpoint, itemId, nowEpochMillis)
        val nextFlags = checkpoint.flaggedItemIds.toMutableSet()
        if (flagged) nextFlags += itemId else nextFlags -= itemId
        return checkpoint.copy(flaggedItemIds = nextFlags)
    }

    fun markAudioPlayed(
        plan: MockExamPlan,
        checkpoint: MockExamCheckpoint,
        itemId: String,
        nowEpochMillis: Long,
    ): MockExamCheckpoint {
        validateActiveItem(plan, checkpoint, itemId, nowEpochMillis)
        val activeItem = plan.sections[checkpoint.sectionIndex].items[checkpoint.itemIndex]
        require(activeItem is MockExamItem.Question && activeItem.skill == ExamSkill.LISTENING) {
            "Audio evidence must belong to the active listening question"
        }
        return checkpoint.copy(audioPlayedItemIds = checkpoint.audioPlayedItemIds + itemId)
    }

    fun remainingMillis(checkpoint: MockExamCheckpoint, nowEpochMillis: Long): Long =
        if (nowEpochMillis < checkpoint.startedAtEpochMillis) 0L
        else (checkpoint.sectionDeadlineEpochMillis - nowEpochMillis).coerceAtLeast(0)

    fun complete(plan: MockExamPlan, checkpoint: MockExamCheckpoint, nowEpochMillis: Long): MockExamCheckpoint {
        validateCheckpoint(plan, checkpoint)
        check(checkpoint.status == MockExamStatus.IN_PROGRESS)
        require(checkpoint.sectionIndex == plan.sections.lastIndex) { "The final section has not been reached" }
        require(checkpoint.itemIndex == plan.sections.last().items.lastIndex) { "The final task has not been reached" }
        require(nowEpochMillis >= checkpoint.startedAtEpochMillis)
        require(nowEpochMillis < checkpoint.sectionDeadlineEpochMillis) { "The final section time has expired" }
        return checkpoint.copy(status = MockExamStatus.COMPLETED, completedAtEpochMillis = nowEpochMillis)
    }

    fun abandon(checkpoint: MockExamCheckpoint): MockExamCheckpoint {
        check(checkpoint.status == MockExamStatus.IN_PROGRESS) { "Only an active mock can be abandoned" }
        return checkpoint.copy(status = MockExamStatus.ABANDONED, completedAtEpochMillis = null)
    }

    private fun validateActiveItem(
        plan: MockExamPlan,
        checkpoint: MockExamCheckpoint,
        itemId: String,
        nowEpochMillis: Long,
    ) {
        validateCheckpoint(plan, checkpoint)
        check(checkpoint.status == MockExamStatus.IN_PROGRESS) { "The mock exam is not active" }
        require(nowEpochMillis >= checkpoint.startedAtEpochMillis) { "Device time moved before the mock start time" }
        require(nowEpochMillis < checkpoint.sectionDeadlineEpochMillis) { "The section time has expired" }
        val activeItem = plan.sections[checkpoint.sectionIndex].items[checkpoint.itemIndex]
        require(activeItem.id == itemId) { "Only the active exam item can be changed" }
    }

    private fun advanceSection(
        plan: MockExamPlan,
        checkpoint: MockExamCheckpoint,
        nowEpochMillis: Long,
        usePreviousDeadline: Boolean,
    ): MockExamCheckpoint {
        val nextSectionIndex = checkpoint.sectionIndex + 1
        if (nextSectionIndex >= plan.sections.size) {
            val endTime = if (usePreviousDeadline) checkpoint.sectionDeadlineEpochMillis else nowEpochMillis
            val finalSection = plan.sections.last()
            return checkpoint.copy(
                sectionIndex = plan.sections.lastIndex,
                itemIndex = finalSection.items.lastIndex,
                status = MockExamStatus.COMPLETED,
                completedAtEpochMillis = endTime,
            )
        }
        val nextSection = plan.sections[nextSectionIndex]
        val nextStart = if (usePreviousDeadline) checkpoint.sectionDeadlineEpochMillis else nowEpochMillis
        return checkpoint.copy(
            sectionIndex = nextSectionIndex,
            itemIndex = 0,
            sectionDeadlineEpochMillis = nextStart + nextSection.durationSeconds * 1_000,
        )
    }

    fun validateCheckpoint(plan: MockExamPlan, checkpoint: MockExamCheckpoint) {
        require(plan.profileId == checkpoint.profileId) { "Checkpoint belongs to another exam profile" }
        require(checkpoint.contentVersion == plan.contentVersion) { "Checkpoint content version is no longer supported" }
        require(checkpoint.sectionIndex in plan.sections.indices) { "Invalid section index" }
        require(checkpoint.itemIndex in plan.sections[checkpoint.sectionIndex].items.indices) {
            "Invalid item index"
        }
        val maximumDeadline = checkpoint.startedAtEpochMillis +
            plan.sections.take(checkpoint.sectionIndex + 1).sumOf { it.durationSeconds } * 1_000L
        require(checkpoint.sectionDeadlineEpochMillis <= maximumDeadline) {
            "Checkpoint grants more time than the configured exam sections"
        }
        require(checkpoint.answers.size <= plan.sections.sumOf { it.items.size }) {
            "Checkpoint contains too many answers"
        }
        require(checkpoint.answers.values.all { it.length <= MAX_ANSWER_CHARS }) {
            "Checkpoint contains an answer that exceeds the allowed size"
        }
        require(checkpoint.answers.keys.all { id -> plan.sections.any { section -> section.items.any { it.id == id } } }) {
            "Checkpoint contains an answer for an unknown item"
        }
        val sectionIndexByItemId = plan.sections.flatMapIndexed { sectionIndex, section ->
            section.items.map { item -> item.id to sectionIndex }
        }.toMap()
        require(checkpoint.answers.keys.all { id ->
            (sectionIndexByItemId[id] ?: Int.MAX_VALUE) <= checkpoint.sectionIndex
        }) {
            "Checkpoint contains an answer for a future exam section"
        }
        val listeningIds = plan.sections.flatMap { it.items }
            .filterIsInstance<MockExamItem.Question>()
            .filter { it.skill == ExamSkill.LISTENING }
            .map { it.id }.toSet()
        require(checkpoint.audioPlayedItemIds.all { id ->
            id in listeningIds && (sectionIndexByItemId[id] ?: Int.MAX_VALUE) <= checkpoint.sectionIndex
        }) {
            "Checkpoint contains invalid or future listening audio evidence"
        }
        require(checkpoint.flaggedItemIds.all { id ->
            id in sectionIndexByItemId && (sectionIndexByItemId[id] ?: Int.MAX_VALUE) <= checkpoint.sectionIndex
        }) {
            "Checkpoint contains a flag for an unknown or future exam section"
        }
        if (checkpoint.status == MockExamStatus.COMPLETED) {
            require(checkpoint.sectionIndex == plan.sections.lastIndex) {
                "A completed checkpoint must be in the final section"
            }
            require(checkpoint.itemIndex == plan.sections.last().items.lastIndex) {
                "A completed checkpoint must be on the final task"
            }
            require(checkpoint.completedAtEpochMillis!! <= checkpoint.sectionDeadlineEpochMillis) {
                "A completed checkpoint cannot finish after its scheduled section deadline"
            }
        }
    }

    private const val MAX_ANSWER_CHARS = 6_000
}

data class MockSkillScore(val correct: Int, val total: Int) {
    init { require(correct in 0..total && total >= 0) }
    val percent: Int? get() = if (total == 0) null else correct * 100 / total
}

data class MockExamResult(
    val runId: String,
    val profileId: String,
    val startedAtEpochMillis: Long,
    val completedAtEpochMillis: Long,
    val skillScores: Map<ExamSkill, MockSkillScore>,
    val completedWritingTasks: Int,
    val completedSpeakingTasks: Int,
    val wordCounts: Map<String, Int>,
    val listeningAudioPlayedCount: Int,
    val listeningQuestionCount: Int,
    val includesOptionalModules: Boolean = false,
    /** Only the candidate's writing and oral transcripts are retained for private review. */
    val expressiveResponses: Map<String, String> = emptyMap(),
    val expressivePrompts: Map<String, String> = emptyMap(),
    val teacherFeedback: String? = null,
) {
    init {
        require(runId.isNotBlank() && profileId.isNotBlank())
        require(startedAtEpochMillis > 0 && completedAtEpochMillis >= startedAtEpochMillis)
        require(completedWritingTasks in 0..3 && completedSpeakingTasks in 0..3)
        require(skillScores.values.all { it.correct in 0..it.total })
        require(wordCounts.values.all { it >= 0 })
        require(listeningAudioPlayedCount in 0..listeningQuestionCount)
        require(expressiveResponses.keys.all { it.isNotBlank() } && expressiveResponses.values.all { it.length <= MAX_EXPRESSION_CHARS })
        require(expressivePrompts.keys.all { it.isNotBlank() } && expressivePrompts.values.all { it.length <= MAX_EXPRESSION_CHARS })
        require(teacherFeedback == null || teacherFeedback.length <= MAX_FEEDBACK_CHARS)
    }

    private companion object {
        const val MAX_EXPRESSION_CHARS = 20_000
        const val MAX_FEEDBACK_CHARS = 8_000
    }

    val durationSeconds: Long get() = (completedAtEpochMillis - startedAtEpochMillis) / 1_000
    val correctAnswers: Int get() = skillScores.values.sumOf { it.correct }
    val totalQuestions: Int get() = skillScores.values.sumOf { it.total }
    val overallAccuracyPercent: Int? get() = if (totalQuestions == 0) null else correctAnswers * 100 / totalQuestions
}

object MockExamScorer {
    fun result(plan: MockExamPlan, checkpoint: MockExamCheckpoint): MockExamResult {
        MockExamRunner.validateCheckpoint(plan, checkpoint)
        require(checkpoint.status == MockExamStatus.COMPLETED)
        val scores = plan.sections
            .filter { it.items.any { item -> item is MockExamItem.Question } }
            .associate { section ->
                val questions = section.items.filterIsInstance<MockExamItem.Question>()
                section.skill to MockSkillScore(
                    correct = questions.count { checkpoint.answers[it.id] == it.question.correctOptionId },
                    total = questions.size,
                )
            }
        val writing = plan.sections.flatMap { it.items }.filterIsInstance<MockExamItem.Writing>()
        val speaking = plan.sections.flatMap { it.items }.filterIsInstance<MockExamItem.Speaking>()
        val wordCounts = writing.associate { item -> item.id to WordCounter.count(checkpoint.answers[item.id].orEmpty()) }
        val expressiveItems = plan.sections.flatMap { it.items }.filter { it is MockExamItem.Writing || it is MockExamItem.Speaking }
        val expressiveResponses = expressiveItems.mapNotNull { item ->
            checkpoint.answers[item.id]?.takeIf(String::isNotBlank)?.let { item.id to it.take(20_000) }
        }.toMap()
        val expressivePrompts = expressiveItems.associate { item ->
            item.id to when (item) {
                is MockExamItem.Writing -> item.prompt
                is MockExamItem.Speaking -> item.prompt
                is MockExamItem.Question -> error("Question is not an expressive task")
            }
        }
        return MockExamResult(
            runId = checkpoint.runId,
            profileId = checkpoint.profileId,
            startedAtEpochMillis = checkpoint.startedAtEpochMillis,
            completedAtEpochMillis = requireNotNull(checkpoint.completedAtEpochMillis),
            skillScores = scores,
            completedWritingTasks = writing.count { !checkpoint.answers[it.id].isNullOrBlank() },
            completedSpeakingTasks = speaking.count { !checkpoint.answers[it.id].isNullOrBlank() },
            wordCounts = wordCounts,
            listeningAudioPlayedCount = checkpoint.audioPlayedItemIds.size,
            listeningQuestionCount = plan.sections.flatMap { it.items }
                .filterIsInstance<MockExamItem.Question>()
                .count { it.skill == ExamSkill.LISTENING },
            includesOptionalModules = checkpoint.includesOptionalModules,
            expressiveResponses = expressiveResponses,
            expressivePrompts = expressivePrompts,
        )
    }
}

enum class ReadinessStatus { NOT_ENOUGH_MOCKS, BUILDING_CONSISTENCY, CONSISTENT_OBJECTIVE_EVIDENCE }

data class MockExamReadiness(
    val status: ReadinessStatus,
    val completedMockCount: Int,
    val objectiveSkillAverages: Map<ExamSkill, Int>,
    val note: String,
)

object MockExamReadinessEngine {
    fun evaluate(
        profile: ExamProfile,
        history: List<MockExamResult>,
        includeOptionalModules: Boolean = true,
        minimumMocks: Int = 3,
        averageTargetPercent: Int = 80,
        minimumSingleRunPercent: Int = 70,
    ): MockExamReadiness {
        require(minimumMocks >= 1)
        require(averageTargetPercent in 1..100 && minimumSingleRunPercent in 1..100)
        val recent = history.asSequence()
            .filter { it.profileId == profile.id }
            .groupBy { it.runId }
            .values
            .mapNotNull { runs -> runs.maxByOrNull { it.completedAtEpochMillis } }
            .sortedByDescending { it.completedAtEpochMillis }
            .take(minimumMocks)
        val objectiveSkills = profile.sections
            .filter { it.format == AssessmentFormat.MULTIPLE_CHOICE && (it.mode == SectionMode.REQUIRED) }
            .map { it.skill }
        val averages = objectiveSkills.mapNotNull { skill ->
            val values = recent.mapNotNull { it.skillScores[skill]?.percent }
            if (values.size != recent.size || values.isEmpty()) null
            else skill to (values.sum() / values.size)
        }.toMap()
        val writingRequired = profile.sections.any {
            it.format == AssessmentFormat.WRITING_TASKS && (it.mode == SectionMode.REQUIRED || includeOptionalModules)
        }
        val speakingRequired = profile.sections.any {
            it.format == AssessmentFormat.ORAL_TASKS && (it.mode == SectionMode.REQUIRED || includeOptionalModules)
        }
        val expressiveTasksAttempted = recent.all { result ->
            val writingComplete = !writingRequired || (
                result.completedWritingTasks == WritingTask.entries.size &&
                    result.wordCounts.toSortedMap().values.toList().let { counts ->
                        counts.size == WritingTask.entries.size && counts.zip(WritingTask.entries).all { (count, task) ->
                            count in task.minWords..task.maxWords
                        }
                    }
                )
            val speakingComplete = !speakingRequired || result.completedSpeakingTasks == SpeakingTask.entries.size
            writingComplete && speakingComplete
        }
        val consistent = recent.size >= minimumMocks &&
            averages.size == objectiveSkills.size &&
            averages.values.all { it >= averageTargetPercent } &&
            expressiveTasksAttempted &&
            recent.all { result ->
                val listening = result.skillScores[ExamSkill.LISTENING]
                listening == null || result.listeningAudioPlayedCount >= result.listeningQuestionCount
            } &&
            objectiveSkills.all { skill ->
                recent.all { (it.skillScores[skill]?.percent ?: 0) >= minimumSingleRunPercent }
            }
        return when {
            recent.size < minimumMocks -> MockExamReadiness(
                ReadinessStatus.NOT_ENOUGH_MOCKS,
                recent.size,
                averages,
                "Termine encore ${minimumMocks - recent.size} simulation(s) complète(s) pour mesurer la régularité.",
            )
            consistent -> MockExamReadiness(
                ReadinessStatus.CONSISTENT_OBJECTIVE_EVIDENCE,
                recent.size,
                averages,
                "Tes résultats QCM sont réguliers sur les dernières simulations. Les productions obligatoires ont été complétées, mais leur qualité doit encore être appréciée avec le retour pédagogique local ou par un enseignant. Ces indicateurs ne sont pas une note TCF." ,
            )
            else -> MockExamReadiness(
                ReadinessStatus.BUILDING_CONSISTENCY,
                recent.size,
                averages,
                "Continue à travailler les compétences dont les résultats varient ou restent sous ton objectif. Les pourcentages sont des résultats d'entraînement, pas une conversion de score TCF.",
            )
        }
    }
}
