package org.tcftrainer.app.mock

import org.tcftrainer.app.exam.ExamSkill
import java.nio.charset.StandardCharsets
import java.util.Base64

/** Versioned, dependency-free persistence format for DataStore. Unknown/invalid records are ignored. */
object MockExamPersistenceCodec {
    private const val CHECKPOINT_VERSION_V1 = "TCF-MOCK-CHECKPOINT-1"
    private const val CHECKPOINT_VERSION_V2 = "TCF-MOCK-CHECKPOINT-2"
    private const val CHECKPOINT_VERSION_V3 = "TCF-MOCK-CHECKPOINT-3"
    private const val RESULT_VERSION_V1 = "TCF-MOCK-RESULT-1"
    private const val RESULT_VERSION_V2 = "TCF-MOCK-RESULT-2"
    private val encoder = Base64.getUrlEncoder().withoutPadding()
    private val decoder = Base64.getUrlDecoder()

    fun encodeCheckpoint(value: MockExamCheckpoint): String = buildString {
        appendLine(CHECKPOINT_VERSION_V3)
        appendLine(pack(value.runId))
        appendLine(pack(value.profileId))
        appendLine(value.seed)
        appendLine(value.includesOptionalModules)
        appendLine(value.sectionIndex)
        appendLine(value.itemIndex)
        appendLine(value.startedAtEpochMillis)
        appendLine(value.sectionDeadlineEpochMillis)
        appendLine(value.status.name)
        appendLine(value.completedAtEpochMillis ?: "-")
        appendLine(value.contentVersion)
        value.audioPlayedItemIds.toSortedSet().forEach { id -> append("P\t").append(pack(id)).append('\n') }
        value.answers.toSortedMap().forEach { (id, answer) ->
            append("A\t").append(pack(id)).append('\t').append(pack(answer)).append('\n')
        }
        value.flaggedItemIds.toSortedSet().forEach { id -> append("G\t").append(pack(id)).append('\n') }
    }.trimEnd()

    fun decodeCheckpoint(serialized: String?): MockExamCheckpoint? = runCatching {
        require(!serialized.isNullOrBlank() && serialized.length <= MAX_SERIALIZED_CHARS)
        val lines = serialized.lines()
        require(lines.size >= 11)
        val contentVersion: Int
        val recordsStart: Int
        when (lines[0]) {
            CHECKPOINT_VERSION_V1 -> {
                contentVersion = 1
                recordsStart = 11
            }
            CHECKPOINT_VERSION_V2, CHECKPOINT_VERSION_V3 -> {
                require(lines.size >= 12)
                contentVersion = lines[11].toInt()
                recordsStart = 12
            }
            else -> error("Unknown checkpoint version")
        }
        val audioPlayed = lines.drop(recordsStart).filter { it.startsWith("P\t") }.map { line ->
            val parts = line.split('\t')
            require(parts.size == 2)
            unpack(parts[1])
        }.toSet()
        val answers = lines.drop(recordsStart).filter { it.startsWith("A\t") }.associate { line ->
            val parts = line.split('\t', limit = 3)
            require(parts.size == 3)
            unpack(parts[1]) to unpack(parts[2])
        }
        val flagged = if (lines[0] == CHECKPOINT_VERSION_V3) {
            lines.drop(recordsStart).filter { it.startsWith("G\t") }.map { line ->
                val parts = line.split('\t')
                require(parts.size == 2)
                unpack(parts[1])
            }.toSet()
        } else emptySet()
        MockExamCheckpoint(
            runId = unpack(lines[1]),
            profileId = unpack(lines[2]),
            seed = lines[3].toLong(),
            includesOptionalModules = lines[4].toBooleanStrict(),
            sectionIndex = lines[5].toInt(),
            itemIndex = lines[6].toInt(),
            startedAtEpochMillis = lines[7].toLong(),
            sectionDeadlineEpochMillis = lines[8].toLong(),
            answers = answers,
            audioPlayedItemIds = audioPlayed,
            flaggedItemIds = flagged,
            status = MockExamStatus.valueOf(lines[9]),
            completedAtEpochMillis = lines[10].takeUnless { it == "-" }?.toLong(),
            contentVersion = contentVersion,
        )
    }.getOrNull()

    fun encodeResult(value: MockExamResult): String = buildString {
        appendLine(RESULT_VERSION_V2)
        appendLine(pack(value.runId))
        appendLine(pack(value.profileId))
        appendLine(value.startedAtEpochMillis)
        appendLine(value.completedAtEpochMillis)
        appendLine(value.completedWritingTasks)
        appendLine(value.completedSpeakingTasks)
        appendLine(value.listeningAudioPlayedCount)
        appendLine(value.listeningQuestionCount)
        appendLine(value.includesOptionalModules)
        value.skillScores.toSortedMap(compareBy { it.ordinal }).forEach { (skill, score) ->
            append("S\t").append(skill.name).append('\t').append(score.correct).append('\t').append(score.total).append('\n')
        }
        value.wordCounts.toSortedMap().forEach { (id, count) ->
            append("W\t").append(pack(id)).append('\t').append(count).append('\n')
        }
        value.expressiveResponses.toSortedMap().forEach { (id, response) ->
            append("R\t").append(pack(id)).append('\t').append(pack(response)).append('\n')
        }
        value.expressivePrompts.toSortedMap().forEach { (id, prompt) ->
            append("Q\t").append(pack(id)).append('\t').append(pack(prompt)).append('\n')
        }
        value.teacherFeedback?.let { append("F\t").append(pack(it)).append('\n') }
    }.trimEnd()

    fun decodeResult(serialized: String?): MockExamResult? = runCatching {
        require(!serialized.isNullOrBlank() && serialized.length <= MAX_SERIALIZED_CHARS)
        val lines = serialized.lines()
        require(lines.size >= 9)
        val includesOptionalModules: Boolean
        val recordsStart: Int
        when (lines[0]) {
            RESULT_VERSION_V1 -> {
                includesOptionalModules = false
                recordsStart = 9
            }
            RESULT_VERSION_V2 -> {
                require(lines.size >= 10)
                includesOptionalModules = lines[9].toBooleanStrict()
                recordsStart = 10
            }
            else -> error("Unknown result version")
        }
        val records = lines.drop(recordsStart)
        val scores = records.filter { it.startsWith("S\t") }.associate { line ->
            val parts = line.split('\t')
            require(parts.size == 4)
            ExamSkill.valueOf(parts[1]) to MockSkillScore(parts[2].toInt(), parts[3].toInt())
        }
        val words = records.filter { it.startsWith("W\t") }.associate { line ->
            val parts = line.split('\t')
            require(parts.size == 3)
            unpack(parts[1]) to parts[2].toInt()
        }
        val responses = records.filter { it.startsWith("R\t") }.associate { line ->
            val parts = line.split('\t', limit = 3)
            require(parts.size == 3)
            unpack(parts[1]) to unpack(parts[2])
        }
        val prompts = records.filter { it.startsWith("Q\t") }.associate { line ->
            val parts = line.split('\t', limit = 3)
            require(parts.size == 3)
            unpack(parts[1]) to unpack(parts[2])
        }
        val feedback = records.firstOrNull { it.startsWith("F\t") }?.let { line ->
            val parts = line.split('\t', limit = 2)
            require(parts.size == 2)
            unpack(parts[1])
        }
        MockExamResult(
            runId = unpack(lines[1]),
            profileId = unpack(lines[2]),
            startedAtEpochMillis = lines[3].toLong(),
            completedAtEpochMillis = lines[4].toLong(),
            completedWritingTasks = lines[5].toInt(),
            completedSpeakingTasks = lines[6].toInt(),
            listeningAudioPlayedCount = lines[7].toInt(),
            listeningQuestionCount = lines[8].toInt(),
            skillScores = scores,
            wordCounts = words,
            includesOptionalModules = includesOptionalModules,
            expressiveResponses = responses,
            expressivePrompts = prompts,
            teacherFeedback = feedback,
        )
    }.getOrNull()

    private const val MAX_SERIALIZED_CHARS = 1_000_000

    private fun pack(value: String): String = encoder.encodeToString(value.toByteArray(StandardCharsets.UTF_8))
    private fun unpack(value: String): String = String(decoder.decode(value), StandardCharsets.UTF_8)
}
