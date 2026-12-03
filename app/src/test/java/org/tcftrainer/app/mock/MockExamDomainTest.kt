package org.tcftrainer.app.mock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.tcftrainer.app.ai.SpeakingTask
import org.tcftrainer.app.ai.WritingTask
import org.tcftrainer.app.exam.ExamSkill
import org.tcftrainer.app.exam.TcfCanadaProfile
import org.tcftrainer.app.exam.TcfToutPublicProfile

class MockExamDomainTest {
    @Test
    fun `Canada plan has official section counts and durations`() {
        val plan = MockExamPlanBuilder.build(TcfCanadaProfile.profile, includeOptionalModules = false, seed = 42L)

        assertEquals(listOf("listening", "reading", "writing", "speaking"), plan.sections.map { it.id })
        assertEquals(listOf(39, 39, 3, 3), plan.sections.map { it.items.size })
        assertEquals(35 * 60L + 60 * 60L + 60 * 60L + 12 * 60L, plan.totalDurationSeconds)
        assertEquals(78, plan.totalQuestionCount)
        assertEquals(WritingTask.entries.size, plan.sections[2].items.size)
        assertEquals(SpeakingTask.entries.size, plan.sections[3].items.size)
        assertTrue(plan.sections.all { it.matchesExamProfile })
    }

    @Test
    fun `Tout public required modules and optional modules are configured separately`() {
        val requiredOnly = MockExamPlanBuilder.build(TcfToutPublicProfile.profile, false, 101L)
        val allModules = MockExamPlanBuilder.build(TcfToutPublicProfile.profile, true, 101L)

        assertEquals(listOf("listening", "language-structures", "reading"), requiredOnly.sections.map { it.id })
        assertEquals(listOf(29, 18, 29), requiredOnly.sections.map { it.items.size })
        assertEquals(85 * 60L, requiredOnly.totalDurationSeconds)
        assertEquals(76, requiredOnly.totalQuestionCount)
        assertEquals(listOf("listening", "language-structures", "reading", "writing", "speaking"), allModules.sections.map { it.id })
        assertEquals(157 * 60L, allModules.totalDurationSeconds)
        assertEquals(76, allModules.totalQuestionCount)
    }

    @Test
    fun `question bank is unique complete and grammar prompts are visible`() {
        val all = MockExamQuestionBank.all
        assertEquals(all.size, all.map { it.id }.distinct().size)
        assertTrue(MockExamQuestionBank.forSkill(ExamSkill.LISTENING).size >= 39)
        assertTrue(MockExamQuestionBank.forSkill(ExamSkill.READING).size >= 39)
        assertTrue(MockExamQuestionBank.forSkill(ExamSkill.LANGUAGE_STRUCTURES).size >= 18)
        assertTrue(MockExamQuestionBank.forSkill(ExamSkill.LANGUAGE_STRUCTURES).all { it.stimulus.isNotBlank() })
        assertTrue(all.all { question -> question.options.size == 4 && question.options.any { it.id == question.correctOptionId } })
    }

    @Test
    fun `plan generation is deterministic for a seed and varies between seeds`() {
        val first = MockExamPlanBuilder.build(TcfCanadaProfile.profile, false, 77L)
        val repeated = MockExamPlanBuilder.build(TcfCanadaProfile.profile, false, 77L)
        val changed = MockExamPlanBuilder.build(TcfCanadaProfile.profile, false, 78L)

        assertEquals(first.sections.flatMap { it.items }.map { it.id }, repeated.sections.flatMap { it.items }.map { it.id })
        assertNotEquals(first.sections.first().items.map { it.id }, changed.sections.first().items.map { it.id })
    }

    @Test
    fun `answer is checked against active plan and bounded`() {
        val plan = MockExamPlanBuilder.build(TcfCanadaProfile.profile, false, 11L)
        val checkpoint = MockExamRunner.start(plan, 1_000L)
        val itemId = plan.sections.first().items.first().id

        assertEquals("answer", MockExamRunner.saveAnswer(plan, checkpoint, itemId, "answer", 1_001L).answers[itemId])
        assertThrows(IllegalArgumentException::class.java) {
            MockExamRunner.saveAnswer(plan, checkpoint, "not-a-real-item", "answer", 1_001L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            MockExamRunner.saveAnswer(plan, checkpoint, itemId, "x".repeat(20_001), 1_001L)
        }
    }

    @Test
    fun `audio evidence is limited to real listening questions`() {
        val plan = MockExamPlanBuilder.build(TcfCanadaProfile.profile, false, 12L)
        val checkpoint = MockExamRunner.start(plan, 1_000L)
        val listeningId = plan.sections.first().items.first().id
        val readingId = plan.sections[1].items.first().id

        assertTrue(MockExamRunner.markAudioPlayed(plan, checkpoint, listeningId, 1_001L).audioPlayedItemIds.contains(listeningId))
        assertThrows(IllegalArgumentException::class.java) {
            MockExamRunner.markAudioPlayed(plan, checkpoint, readingId, 1_001L)
        }
    }

    @Test
    fun `only the active item can be answered and expired sections reject late answers`() {
        val plan = MockExamPlanBuilder.build(TcfCanadaProfile.profile, false, 121L)
        val checkpoint = MockExamRunner.start(plan, 10_000L)
        val active = plan.sections.first().items.first().id
        val future = plan.sections[1].items.first().id

        assertThrows(IllegalArgumentException::class.java) {
            MockExamRunner.saveAnswer(plan, checkpoint, future, "réponse trop tôt", 10_001L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            MockExamRunner.saveAnswer(plan, checkpoint, active, "réponse tardive", checkpoint.sectionDeadlineEpochMillis)
        }
        assertThrows(IllegalArgumentException::class.java) {
            MockExamRunner.saveAnswer(plan, checkpoint, active, "horloge incohérente", 9_999L)
        }
    }


    @Test
    fun `candidate can navigate backward and forward within the active section`() {
        val plan = MockExamPlanBuilder.build(TcfCanadaProfile.profile, false, 127L)
        val checkpoint = MockExamRunner.start(plan, 10_000L)
        val section = plan.sections.first()
        val secondId = section.items[1].id
        val movedForward = MockExamRunner.navigateToItem(plan, checkpoint, secondId, 10_001L)
        val answered = MockExamRunner.saveAnswer(plan, movedForward, secondId, "b", 10_002L)
        val movedBack = MockExamRunner.navigateToItem(plan, answered, section.items.first().id, 10_003L)

        assertEquals(0, movedBack.itemIndex)
        assertEquals("b", movedBack.answers[secondId])
        MockExamRunner.validateCheckpoint(plan, movedBack)
    }

    @Test
    fun `navigation and flags cannot target a future section`() {
        val plan = MockExamPlanBuilder.build(TcfCanadaProfile.profile, false, 128L)
        val checkpoint = MockExamRunner.start(plan, 10_000L)
        val futureSectionItem = plan.sections[1].items.first()
        assertThrows(IllegalArgumentException::class.java) {
            MockExamRunner.navigateToItem(plan, checkpoint, futureSectionItem.id, 10_001L)
        }
    }

    @Test
    fun `active item can be marked and unmarked for review`() {
        val plan = MockExamPlanBuilder.build(TcfCanadaProfile.profile, false, 129L)
        val checkpoint = MockExamRunner.start(plan, 10_000L)
        val activeId = plan.sections.first().items.first().id
        val flagged = MockExamRunner.setFlagged(plan, checkpoint, activeId, true, 10_001L)
        assertTrue(activeId in flagged.flaggedItemIds)
        val unflagged = MockExamRunner.setFlagged(plan, flagged, activeId, false, 10_002L)
        assertFalse(activeId in unflagged.flaggedItemIds)
    }

    @Test
    fun `only the active listening item can receive audio evidence`() {
        val plan = MockExamPlanBuilder.build(TcfCanadaProfile.profile, false, 122L)
        val checkpoint = MockExamRunner.start(plan, 10_000L)
        val first = plan.sections.first().items.first().id
        val future = plan.sections.first().items[1].id

        assertThrows(IllegalArgumentException::class.java) {
            MockExamRunner.markAudioPlayed(plan, checkpoint, future, 10_001L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            MockExamRunner.markAudioPlayed(plan, checkpoint, first, checkpoint.sectionDeadlineEpochMillis)
        }
    }

    @Test
    fun `checkpoint rejects deadlines that exceed the configured exam duration`() {
        val plan = MockExamPlanBuilder.build(TcfCanadaProfile.profile, false, 124L)
        val checkpoint = MockExamRunner.start(plan, 10_000L)
        assertThrows(IllegalArgumentException::class.java) {
            MockExamRunner.validateCheckpoint(
                plan,
                checkpoint.copy(sectionDeadlineEpochMillis = 10_000L + plan.totalDurationSeconds * 1_000L + 1L),
            )
        }
    }

    @Test
    fun `resume rejects a device clock that moved before the mock began`() {
        val plan = MockExamPlanBuilder.build(TcfCanadaProfile.profile, false, 125L)
        val checkpoint = MockExamRunner.start(plan, 10_000L)
        assertThrows(IllegalArgumentException::class.java) {
            MockExamRunner.normalizeAfterResume(plan, checkpoint, 9_999L)
        }
        assertEquals(0L, MockExamRunner.remainingMillis(checkpoint, 9_999L))
    }

    @Test
    fun `checkpoint rejects answers assigned to future questions`() {
        val plan = MockExamPlanBuilder.build(TcfCanadaProfile.profile, false, 123L)
        val checkpoint = MockExamRunner.start(plan, 10_000L)
        val future = plan.sections[1].items.first().id
        assertThrows(IllegalArgumentException::class.java) {
            MockExamRunner.validateCheckpoint(plan, checkpoint.copy(answers = mapOf(future to "future")))
        }
    }


    @Test
    fun `checkpoint validation rejects oversized persisted answers`() {
        val plan = MockExamPlanBuilder.build(TcfCanadaProfile.profile, false, 126L)
        val checkpoint = MockExamRunner.start(plan, 10_000L)
        val activeId = plan.sections.first().items.first().id
        assertThrows(IllegalArgumentException::class.java) {
            MockExamRunner.validateCheckpoint(plan, checkpoint.copy(answers = mapOf(activeId to "x".repeat(6_001))))
        }
    }

    @Test
    fun `oral task allocations sum to the twelve minute speaking section`() {
        assertEquals(120, SpeakingTask.TASK_1.responseSeconds)
        assertEquals(120, SpeakingTask.TASK_2.preparationSeconds)
        assertEquals(210, SpeakingTask.TASK_2.responseSeconds)
        assertEquals(270, SpeakingTask.TASK_3.responseSeconds)
        assertEquals(720, SpeakingTask.entries.sumOf { it.preparationSeconds + it.responseSeconds })
    }

    @Test
    fun `readiness uses the newest result when the same run id appears more than once`() {
        val base = (1L..3L).map { index ->
            MockExamResult(
                runId = "duplicate-$index",
                profileId = TcfCanadaProfile.profile.id,
                startedAtEpochMillis = index * 10_000L,
                completedAtEpochMillis = index * 10_000L + 100L,
                skillScores = mapOf(
                    ExamSkill.LISTENING to MockSkillScore(33, 39),
                    ExamSkill.READING to MockSkillScore(33, 39),
                ),
                completedWritingTasks = 3,
                completedSpeakingTasks = 3,
                wordCounts = mapOf("writing-task_1" to 90, "writing-task_2" to 130, "writing-task_3" to 150),
                listeningAudioPlayedCount = 39,
                listeningQuestionCount = 39,
            )
        }
        val correctedLatest = base.last().copy(
            completedAtEpochMillis = base.last().completedAtEpochMillis + 100L,
            skillScores = mapOf(
                ExamSkill.LISTENING to MockSkillScore(10, 39),
                ExamSkill.READING to MockSkillScore(10, 39),
            ),
        )
        val readiness = MockExamReadinessEngine.evaluate(TcfCanadaProfile.profile, base + correctedLatest)
        assertEquals(ReadinessStatus.BUILDING_CONSISTENCY, readiness.status)
        assertEquals((84 + 84 + 25) / 3, readiness.objectiveSkillAverages.getValue(ExamSkill.LISTENING))
    }

    @Test
    fun `advance cannot grant extra question time after section deadline`() {
        val plan = MockExamPlanBuilder.build(TcfCanadaProfile.profile, false, 13L)
        val checkpoint = MockExamRunner.start(plan, 10_000L)
        val expiredAt = checkpoint.sectionDeadlineEpochMillis
        val advanced = MockExamRunner.advance(plan, checkpoint, expiredAt)

        assertEquals(1, advanced.sectionIndex)
        assertEquals(0, advanced.itemIndex)
        assertEquals(expiredAt + plan.sections[1].durationSeconds * 1_000L, advanced.sectionDeadlineEpochMillis)
    }

    @Test
    fun `resume carries elapsed time through every section and completes deterministically`() {
        val plan = MockExamPlanBuilder.build(TcfCanadaProfile.profile, false, 14L)
        val start = 100_000L
        val checkpoint = MockExamRunner.start(plan, start)
        val expectedEnd = start + plan.totalDurationSeconds * 1_000L
        val resumed = MockExamRunner.normalizeAfterResume(plan, checkpoint, expectedEnd + 60 * 60 * 1_000L)

        assertEquals(MockExamStatus.COMPLETED, resumed.status)
        assertEquals(expectedEnd, resumed.completedAtEpochMillis)
        assertEquals(plan.sections.lastIndex, resumed.sectionIndex)
        assertEquals(plan.sections.last().items.lastIndex, resumed.itemIndex)
        assertTrue(MockExamRunner.remainingMillis(resumed, expectedEnd) >= 0L)
        // A run that expires during process death must still be scoreable and archivable.
        assertEquals(plan.totalQuestionCount, MockExamScorer.result(plan, resumed).totalQuestions)
    }

    @Test
    fun `checkpoint validation rejects another profile and impossible positions`() {
        val canada = MockExamPlanBuilder.build(TcfCanadaProfile.profile, false, 15L)
        val toutPublic = MockExamPlanBuilder.build(TcfToutPublicProfile.profile, false, 15L)
        val checkpoint = MockExamRunner.start(canada, 1_000L)

        assertThrows(IllegalArgumentException::class.java) { MockExamRunner.validateCheckpoint(toutPublic, checkpoint) }
        val invalidPosition = checkpoint.copy(sectionIndex = canada.sections.size)
        assertThrows(IllegalArgumentException::class.java) { MockExamRunner.validateCheckpoint(canada, invalidPosition) }
    }

    @Test
    fun `completed result reports practice accuracy without scaled tcf score`() {
        val plan = MockExamPlanBuilder.build(TcfCanadaProfile.profile, false, 16L)
        var checkpoint = MockExamRunner.start(plan, 1_000L, "run-scoring")
        var now = 1_001L
        plan.sections.forEach { section ->
            section.items.forEach { item ->
                when (item) {
                    is MockExamItem.Question -> {
                        checkpoint = MockExamRunner.saveAnswer(plan, checkpoint, item.id, item.question.correctOptionId, now)
                        if (item.skill == ExamSkill.LISTENING) {
                            checkpoint = MockExamRunner.markAudioPlayed(plan, checkpoint, item.id, now)
                        }
                    }
                    is MockExamItem.Writing -> checkpoint = MockExamRunner.saveAnswer(plan, checkpoint, item.id, "Une réponse de pratique suffisamment longue.", now)
                    is MockExamItem.Speaking -> checkpoint = MockExamRunner.saveAnswer(plan, checkpoint, item.id, "Je présente mon expérience et mon opinion.", now)
                }
                checkpoint = MockExamRunner.advance(plan, checkpoint, now++)
            }
        }

        assertEquals(MockExamStatus.COMPLETED, checkpoint.status)
        val result = MockExamScorer.result(plan, checkpoint)
        assertEquals(78, result.totalQuestions)
        assertEquals(78, result.correctAnswers)
        assertEquals(100, result.overallAccuracyPercent)
        assertEquals(39, result.listeningAudioPlayedCount)
        assertEquals(3, result.completedWritingTasks)
        assertEquals(3, result.completedSpeakingTasks)
        assertEquals(3, result.wordCounts.size)
        assertEquals(6, result.expressiveResponses.size)
        assertEquals(6, result.expressivePrompts.size)
    }

    @Test
    fun `readiness needs three consistent mocks and full listening playback`() {
        val results = (1L..3L).map { index ->
            MockExamResult(
                runId = "run-$index",
                profileId = TcfCanadaProfile.profile.id,
                startedAtEpochMillis = index * 10_000L,
                completedAtEpochMillis = index * 10_000L + 100L,
                skillScores = mapOf(
                    ExamSkill.LISTENING to MockSkillScore(33, 39),
                    ExamSkill.READING to MockSkillScore(32, 39),
                ),
                completedWritingTasks = 3,
                completedSpeakingTasks = 3,
                wordCounts = mapOf("writing-task_1" to 90, "writing-task_2" to 130, "writing-task_3" to 150),
                listeningAudioPlayedCount = 39,
                listeningQuestionCount = 39,
            )
        }
        val insufficient = MockExamReadinessEngine.evaluate(TcfCanadaProfile.profile, results.take(2))
        val consistent = MockExamReadinessEngine.evaluate(TcfCanadaProfile.profile, results)
        val missingAudio = MockExamReadinessEngine.evaluate(
            TcfCanadaProfile.profile,
            results.dropLast(1) + results.last().copy(listeningAudioPlayedCount = 38),
        )

        assertEquals(ReadinessStatus.NOT_ENOUGH_MOCKS, insufficient.status)
        assertEquals(ReadinessStatus.CONSISTENT_OBJECTIVE_EVIDENCE, consistent.status)
        assertEquals(ReadinessStatus.BUILDING_CONSISTENCY, missingAudio.status)
    }

    @Test
    fun `readiness history is isolated by exam profile`() {
        val wrongProfile = MockExamResult(
            runId = "other-profile",
            profileId = TcfToutPublicProfile.profile.id,
            startedAtEpochMillis = 1_000L,
            completedAtEpochMillis = 2_000L,
            skillScores = emptyMap(),
            completedWritingTasks = 0,
            completedSpeakingTasks = 0,
            wordCounts = emptyMap(),
            listeningAudioPlayedCount = 0,
            listeningQuestionCount = 0,
        )
        val status = MockExamReadinessEngine.evaluate(TcfCanadaProfile.profile, listOf(wrongProfile)).status
        assertEquals(ReadinessStatus.NOT_ENOUGH_MOCKS, status)
    }

    @Test
    fun `readiness requires completed in-range writing and speaking responses for Canada`() {
        val incomplete = (1L..3L).map { index ->
            MockExamResult(
                runId = "incomplete-$index",
                profileId = TcfCanadaProfile.profile.id,
                startedAtEpochMillis = index * 10_000L,
                completedAtEpochMillis = index * 10_000L + 100L,
                skillScores = mapOf(
                    ExamSkill.LISTENING to MockSkillScore(33, 39),
                    ExamSkill.READING to MockSkillScore(33, 39),
                ),
                completedWritingTasks = 0,
                completedSpeakingTasks = 0,
                wordCounts = emptyMap(),
                listeningAudioPlayedCount = 39,
                listeningQuestionCount = 39,
            )
        }
        assertEquals(
            ReadinessStatus.BUILDING_CONSISTENCY,
            MockExamReadinessEngine.evaluate(TcfCanadaProfile.profile, incomplete).status,
        )
    }

    @Test
    fun `tout public readiness respects disabled optional modules`() {
        val results = (1L..3L).map { index ->
            MockExamResult(
                runId = "required-only-$index",
                profileId = TcfToutPublicProfile.profile.id,
                startedAtEpochMillis = index * 10_000L,
                completedAtEpochMillis = index * 10_000L + 100L,
                skillScores = mapOf(
                    ExamSkill.LISTENING to MockSkillScore(25, 29),
                    ExamSkill.LANGUAGE_STRUCTURES to MockSkillScore(16, 18),
                    ExamSkill.READING to MockSkillScore(25, 29),
                ),
                completedWritingTasks = 0,
                completedSpeakingTasks = 0,
                wordCounts = emptyMap(),
                listeningAudioPlayedCount = 29,
                listeningQuestionCount = 29,
                includesOptionalModules = false,
            )
        }
        assertEquals(
            ReadinessStatus.CONSISTENT_OBJECTIVE_EVIDENCE,
            MockExamReadinessEngine.evaluate(TcfToutPublicProfile.profile, results, includeOptionalModules = false).status,
        )
        assertEquals(
            ReadinessStatus.BUILDING_CONSISTENCY,
            MockExamReadinessEngine.evaluate(TcfToutPublicProfile.profile, results, includeOptionalModules = true).status,
        )
    }

    @Test
    fun `abandoned and completed statuses have consistent timestamps`() {
        val plan = MockExamPlanBuilder.build(TcfCanadaProfile.profile, false, 17L)
        val checkpoint = MockExamRunner.start(plan, 1_000L)
        assertEquals(MockExamStatus.ABANDONED, MockExamRunner.abandon(checkpoint).status)
        assertThrows(IllegalArgumentException::class.java) {
            checkpoint.copy(status = MockExamStatus.COMPLETED)
        }
        val completed = checkpoint.copy(
            sectionIndex = MockExamPlanBuilder.build(TcfCanadaProfile.profile, false, 17L).sections.lastIndex,
            itemIndex = MockExamPlanBuilder.build(TcfCanadaProfile.profile, false, 17L).sections.last().items.lastIndex,
        ).copy(status = MockExamStatus.COMPLETED, completedAtEpochMillis = 1_001L)
        assertThrows(IllegalStateException::class.java) { MockExamRunner.abandon(completed) }
    }
}
