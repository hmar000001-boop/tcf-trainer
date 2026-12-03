package org.tcftrainer.app.mock

import org.tcftrainer.app.exam.ExamSkill

/** Builds a bounded, task-aware local-teacher review. It never requests an official TCF score. */
object MockExamFeedbackBuilder {
    val SYSTEM_PROMPT: String = """
        Tu es un professeur de français expérimenté et bienveillant. Tu relis des productions d'un candidat
        qui prépare un examen de français. Réponds uniquement en français clair et précis.
        Analyse uniquement les réponses et consignes fournies. N'invente pas de faute, ne suppose pas
        qu'une phrase est incorrecte si elle est simplement moins naturelle. Distingue la grammaire,
        le vocabulaire, la cohérence, l'adéquation à la consigne et le registre.
        Pour les productions orales, tu ne disposes que d'une transcription : n'évalue ni la prononciation,
        ni l'accent, ni l'intonation, ni la fluidité réelle. Signale cette limite.
        Ne donne jamais de note officielle TCF, de conversion NCLC/CECRL ou de garantie de réussite.
        Donne un retour pédagogique concret, proportionné au texte, avec des exemples courts.
    """.trimIndent()

    fun userPrompt(result: MockExamResult, examTitle: String): String = buildString {
        appendLine("BILAN DE SIMULATION — $examTitle")
        appendLine("Les résultats QCM sont traités séparément. Relis uniquement les productions ci-dessous.")
        appendLine()
        if (result.expressiveResponses.isEmpty()) {
            appendLine("Aucune production écrite ou orale n'a été enregistrée.")
        } else {
            result.expressiveResponses.toSortedMap().forEach { (id, answer) ->
                val isWriting = id.startsWith("writing-")
                val label = if (isWriting) "PRODUCTION ÉCRITE" else "TRANSCRIPTION DE PRODUCTION ORALE"
                appendLine("### $label — ${id.substringAfterLast('-').replace('_', ' ')}")
                appendLine("Consigne : ${result.expressivePrompts[id].orEmpty().take(MAX_PROMPT_CHARS)}")
                if (isWriting) appendLine("Nombre de mots calculé localement : ${result.wordCounts[id] ?: 0}.")
                appendLine("Réponse du candidat :")
                appendLine(answer.take(MAX_RESPONSE_CHARS))
                appendLine()
            }
        }
        appendLine("Pour chaque réponse, fournis :")
        appendLine("1. Adéquation à la consigne et éléments réussis.")
        appendLine("2. Deux à cinq corrections concrètes si elles sont justifiées, avec explication.")
        appendLine("3. Cohérence, organisation et vocabulaire : un point fort et une priorité.")
        appendLine("4. Un exercice bref pour progresser.")
        appendLine("Termine par trois priorités de révision. Pas de note numérique ni de score officiel.")
    }.take(MAX_TOTAL_PROMPT_CHARS)

    private const val MAX_PROMPT_CHARS = 500
    private const val MAX_RESPONSE_CHARS = 1_200
    private const val MAX_TOTAL_PROMPT_CHARS = 10_000
}
