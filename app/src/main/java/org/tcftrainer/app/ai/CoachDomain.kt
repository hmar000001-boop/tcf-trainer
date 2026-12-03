package org.tcftrainer.app.ai

/** The AI has separate, explicit roles so exam simulations never leak teaching hints. */
enum class CoachMode(val label: String) {
    EXAMINER("Examinateur"),
    TEACHER("Professeur"),
}

enum class SpeakingTask(
    val label: String,
    val description: String,
    val responseSeconds: Int,
    val preparationSeconds: Int = 0,
) {
    TASK_1(
        "Tâche 1 · Entretien",
        "Entretien dirigé : pose des questions naturelles sur la personne, son quotidien, son parcours, ses expériences et ses projets.",
        responseSeconds = 120,
    ),
    TASK_2(
        "Tâche 2 · Interaction",
        "Jeu de rôle : le candidat doit obtenir des informations, poser des questions pertinentes, réagir et clarifier une situation de la vie courante.",
        responseSeconds = 210,
        preparationSeconds = 120,
    ),
    TASK_3(
        "Tâche 3 · Opinion",
        "Expression d'un point de vue : le candidat développe une opinion, la justifie avec des arguments et des exemples, puis répond à des relances.",
        responseSeconds = 270,
    ),
}

enum class WritingTask(
    val label: String,
    val minWords: Int,
    val maxWords: Int,
    val guidance: String,
) {
    TASK_1("Tâche 1 · Message", 60, 120, "Raconter, décrire ou expliquer une situation dans un message adapté au destinataire."),
    TASK_2("Tâche 2 · Récit / article", 120, 150, "Raconter une expérience ou présenter un point de vue dans un texte destiné à un public."),
    TASK_3("Tâche 3 · Argumentation", 120, 180, "Comparer des points de vue, défendre une opinion et structurer une argumentation."),
}

enum class Speaker { CANDIDATE, COACH }

data class ChatMessage(
    val id: Long,
    val speaker: Speaker,
    val text: String,
    val createdAtEpochMillis: Long = System.currentTimeMillis(),
)

data class CoachRequest(
    val mode: CoachMode,
    val task: SpeakingTask,
    val examTitle: String,
    val conversation: List<ChatMessage>,
    val candidateText: String,
)

object CoachPromptBuilder {
    fun systemPrompt(mode: CoachMode, task: SpeakingTask, examTitle: String): String = when (mode) {
        CoachMode.EXAMINER -> """
            Tu es un examinateur francophone expérimenté qui conduit une simulation d'expression orale du $examTitle.
            Tu conduis uniquement la tâche suivante : ${task.label}. ${task.description}
            Règles impératives :
            - Parle uniquement en français naturel, clair et adapté au niveau apparent du candidat.
            - Pose une seule question ou relance à la fois et attends la réponse.
            - Ne donne jamais de modèle de réponse, de vocabulaire suggéré, de correction, de traduction ou d'indice.
            - Ne félicite pas excessivement et ne sors pas du rôle d'examinateur.
            - Pour la tâche 2, joue réellement l'interlocuteur de la situation et laisse le candidat demander les informations.
            - Pour la tâche 3, demande un avis, puis relance sur les arguments, exemples, limites ou objections.
            - Si la réponse est très courte, pose une relance neutre au lieu de répondre à la place du candidat.
            - Réponds en 1 à 3 phrases, sauf si une consigne de tâche exige davantage.
            - Ne donne aucune note officielle et ne prétends pas représenter France Éducation international.
        """.trimIndent()

        CoachMode.TEACHER -> """
            Tu es un professeur de français patient, précis et encourageant, spécialisé dans la préparation au $examTitle.
            Tu aides un adulte à progresser vers son objectif CECRL. Réponds en français simple et pédagogique.
            Explique les erreurs réelles sans inventer de fautes. Distingue clairement une erreur de grammaire,
            une formulation simplement moins naturelle et une préférence stylistique. Donne des exemples utiles.
            Ne prétends jamais attribuer une note officielle TCF. Termine par un petit exercice ciblé quand c'est pertinent.
        """.trimIndent()
    }

    fun conversationPrompt(request: CoachRequest): String = buildString {
        appendLine("CONTEXTE DE LA SIMULATION")
        appendLine("Examen : ${request.examTitle}")
        appendLine("Tâche : ${request.task.label}")
        appendLine("Consigne : ${request.task.description}")
        appendLine()
        appendLine("HISTORIQUE (du plus ancien au plus récent)")
        request.conversation.takeLast(MAX_HISTORY_MESSAGES).forEach { message ->
            val role = when {
                message.speaker == Speaker.CANDIDATE -> "CANDIDAT"
                request.mode == CoachMode.EXAMINER -> "EXAMINATEUR"
                else -> "PROFESSEUR"
            }
            appendLine("$role : ${message.text.trim().take(500)}")
        }
        appendLine()
        appendLine("NOUVELLE RÉPONSE DU CANDIDAT")
        appendLine(request.candidateText.trim())
        appendLine()
        append("Réponds maintenant en respectant strictement ton rôle.")
    }

    fun writingReviewPrompt(examTitle: String, task: WritingTask, text: String, wordCount: Int): String = """
        Analyse ce texte de préparation au $examTitle.
        Type de production : ${task.label}
        Consigne de la tâche : ${task.guidance}
        Fourchette de mots à respecter : ${task.minWords} à ${task.maxWords} mots.
        Comptage local de l'application : $wordCount mots.
        Signale explicitement si le texte
        est en dessous ou au-dessus de la fourchette. Ne prétends pas effectuer le comptage officiel.
        TEXTE DU CANDIDAT :
        ${text.trim()}

        Présente la réponse avec ces rubriques précises :
        1. CE QUI FONCTIONNE : deux points concrets au maximum.
        2. CORRECTIONS : cite de courts extraits exacts, propose une correction et explique pourquoi.
        3. VERSION AMÉLIORÉE : propose une version naturelle en conservant les idées du candidat.
        4. PROCHAIN PAS : un conseil et un mini-exercice ciblé.

        N'invente pas d'erreurs. Ne réécris pas les idées en changeant leur sens. Si le texte est trop court,
        hors sujet ou incomplet, dis-le explicitement. Reste encourageant et précis. Le résultat est un retour
        pédagogique indicatif, jamais une note officielle ni une prédiction certifiée du TCF.
    """.trimIndent()

    /** Qwen3 may include a private reasoning block; never display it to a learner. */
    fun learnerVisibleText(raw: String): String = raw
        .replace(Regex("(?s)<think>.*?(?:</think>|$)"), "")
        .replace(Regex("(?m)^\\s*assistant\\s*:?\\s*"), "")
        .trim()

    private const val MAX_HISTORY_MESSAGES = 6
}

/** Adapt the selected exam profile without coupling prompts to a particular exam enum. */
fun validateCandidateMessage(text: String): String? = when {
    text.isBlank() -> "Écris ou dicte une réponse avant de l'envoyer."
    text.trim().length > 2_500 -> "Ta réponse est trop longue. Essaie de la raccourcir à 2 500 caractères."
    else -> null
}
