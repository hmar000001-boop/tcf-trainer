package org.tcftrainer.app.content

import org.tcftrainer.app.domain.CefrLevel
import org.tcftrainer.app.exam.AssessmentFormat
import org.tcftrainer.app.exam.ExamProfile
import org.tcftrainer.app.exam.ExamSkill

/** Original practice content written for TCF Trainer; it is not copied from secure exam papers. */
object ExerciseCatalog {
    private fun option(id: String, text: String) = ExerciseOption(id, text)

    val all: List<Exercise> = listOf(
        // Listening: transcripts are spoken only through a detected local French TTS voice.
        Exercise(
            id = "listen-station-change", skill = ExamSkill.LISTENING,
            title = "À la gare", level = CefrLevel.A2, kind = ExerciseKind.QUIZ,
            instruction = "Écoute l'annonce, puis réponds à la question.",
            prompt = "À quelle heure partira finalement le train ?",
            listeningScript = "Attention, le train à destination de Québec, initialement prévu à neuf heures cinquante, partira avec trente minutes de retard. Le départ est maintenant annoncé à dix heures vingt, voie quatre.",
            options = listOf(option("a", "À 9 h 50"), option("b", "À 10 h 20"), option("c", "À 10 h 30"), option("d", "À 11 h 20")),
            correctOptionId = "b", explanation = "L'annonce précise que le train partira à 10 h 20, après trente minutes de retard.", suggestedMinutes = 6,
        ),
        Exercise(
            id = "listen-appointment", skill = ExamSkill.LISTENING,
            title = "Un rendez-vous", level = CefrLevel.A2, kind = ExerciseKind.QUIZ,
            instruction = "Écoute le message téléphonique.",
            prompt = "Quand la personne doit-elle se présenter ?",
            listeningScript = "Bonjour Madame. Votre rendez-vous avec la conseillère est déplacé à jeudi prochain, à quatorze heures trente. Merci d'arriver dix minutes en avance et d'apporter votre pièce d'identité.",
            options = listOf(option("a", "Mercredi à 14 h"), option("b", "Jeudi à 14 h 30"), option("c", "Jeudi à 14 h 10"), option("d", "Vendredi à 14 h 30")),
            correctOptionId = "b", explanation = "Le rendez-vous est fixé à jeudi prochain, à 14 h 30. Il faut arriver dix minutes avant.", suggestedMinutes = 6,
        ),
        Exercise(
            id = "listen-library", skill = ExamSkill.LISTENING,
            title = "À la médiathèque", level = CefrLevel.B1, kind = ExerciseKind.QUIZ,
            instruction = "Écoute l'information diffusée aux visiteurs.",
            prompt = "Quelle activité est reportée ?",
            listeningScript = "En raison d'un problème technique dans la salle principale, la rencontre avec l'autrice prévue ce soir est reportée à samedi. L'atelier jeunesse de demain matin est maintenu dans la petite salle du premier étage.",
            options = listOf(option("a", "L'atelier jeunesse"), option("b", "La rencontre avec l'autrice"), option("c", "La visite guidée"), option("d", "La projection du soir")),
            correctOptionId = "b", explanation = "C'est la rencontre avec l'autrice qui est reportée à samedi.", suggestedMinutes = 7,
        ),
        Exercise(
            id = "listen-meeting", skill = ExamSkill.LISTENING,
            title = "Une réunion de travail", level = CefrLevel.B1, kind = ExerciseKind.QUIZ,
            instruction = "Écoute la conversation entre collègues.",
            prompt = "Pourquoi la réunion est-elle déplacée ?",
            listeningScript = "— La réunion de jeudi aura-t-elle lieu dans la salle habituelle ? — Non, elle est déplacée dans le bureau du fond parce que la grande salle accueille une formation toute la journée. L'horaire, lui, ne change pas.",
            options = listOf(option("a", "La salle habituelle est en travaux"), option("b", "Une formation occupe la grande salle"), option("c", "L'horaire a été avancé"), option("d", "Un collègue est absent")),
            correctOptionId = "b", explanation = "La grande salle est réservée à une formation toute la journée.", suggestedMinutes = 7,
        ),

        // Reading: short original texts with one comprehension question each.
        Exercise(
            id = "read-community", skill = ExamSkill.READING,
            title = "Un atelier de quartier", level = CefrLevel.A2, kind = ExerciseKind.QUIZ,
            instruction = "Lis le court message.",
            readingText = "La maison de quartier organise un atelier de cuisine samedi de 10 h à 12 h. L'inscription est gratuite, mais les places sont limitées. Il faut apporter un contenant pour emporter les préparations.",
            prompt = "Que doivent apporter les participants ?",
            options = listOf(option("a", "Leur déjeuner"), option("b", "Un contenant"), option("c", "Des ingrédients"), option("d", "Une contribution financière")),
            correctOptionId = "b", explanation = "Le message demande d'apporter un contenant pour emporter les préparations.", suggestedMinutes = 6,
        ),
        Exercise(
            id = "read-library-card", skill = ExamSkill.READING,
            title = "Un avis de bibliothèque", level = CefrLevel.B1, kind = ExerciseKind.QUIZ,
            instruction = "Lis l'avis et repère la condition.",
            readingText = "À partir du mois prochain, les abonnés pourront emprunter jusqu'à huit documents au lieu de cinq. Cette nouveauté concerne les personnes dont l'abonnement est actif. Les retards de retour continueront d'entraîner des frais.",
            prompt = "Qui peut bénéficier de cette nouveauté ?",
            options = listOf(option("a", "Tous les visiteurs"), option("b", "Les personnes ayant un abonnement actif"), option("c", "Les nouveaux employés"), option("d", "Les personnes qui n'ont jamais eu de retard")),
            correctOptionId = "b", explanation = "La nouvelle limite concerne explicitement les abonnés dont l'abonnement est actif.", suggestedMinutes = 7,
        ),
        Exercise(
            id = "read-opinion", skill = ExamSkill.READING,
            title = "Le travail hybride", level = CefrLevel.B2, kind = ExerciseKind.QUIZ,
            instruction = "Lis le paragraphe argumentatif.",
            readingText = "Le travail hybride est souvent présenté comme un compromis idéal. Il réduit certains déplacements et offre davantage de souplesse, mais il ne garantit pas à lui seul un meilleur équilibre. Sans règles collectives claires, les échanges informels diminuent et les horaires peuvent s'étendre. Son efficacité dépend donc moins du nombre de jours à distance que de l'organisation mise en place.",
            prompt = "Quelle idée l'auteur défend-il principalement ?",
            options = listOf(option("a", "Le travail à distance doit remplacer le bureau"), option("b", "Le travail hybride est efficace seulement avec une organisation adaptée"), option("c", "Les déplacements sont le seul problème du travail"), option("d", "Les échanges informels sont inutiles")),
            correctOptionId = "b", explanation = "La conclusion insiste sur l'importance de l'organisation, plutôt que sur le nombre de jours à distance.", suggestedMinutes = 8,
        ),
        Exercise(
            id = "read-city", skill = ExamSkill.READING,
            title = "Un projet municipal", level = CefrLevel.B2, kind = ExerciseKind.QUIZ,
            instruction = "Lis le texte et identifie la nuance.",
            readingText = "La municipalité envisage de transformer une voie de circulation en espace réservé aux autobus et aux vélos. Si le projet promet de rendre les déplacements plus prévisibles, plusieurs commerçants redoutent une baisse de fréquentation. La ville prévoit donc une période d'essai, au terme de laquelle les effets sur la mobilité et l'activité locale seront évalués.",
            prompt = "Pourquoi la ville prévoit-elle une période d'essai ?",
            options = listOf(option("a", "Pour éviter toute consultation"), option("b", "Pour mesurer les conséquences avant de décider"), option("c", "Pour fermer définitivement les commerces"), option("d", "Pour construire une nouvelle autoroute")),
            correctOptionId = "b", explanation = "La période d'essai permettra d'évaluer les effets du projet avant une décision définitive.", suggestedMinutes = 8,
        ),

        // Language structures: an exam component in TCF tout public; useful reinforcement elsewhere.
        Exercise(
            id = "grammar-passe-compose", skill = ExamSkill.LANGUAGE_STRUCTURES,
            title = "Le passé composé", level = CefrLevel.A2, kind = ExerciseKind.QUIZ,
            instruction = "Choisis la forme correcte.",
            prompt = "Hier, nous _____ un nouveau restaurant près du bureau.",
            options = listOf(option("a", "avons découvert"), option("b", "découvrons"), option("c", "découvrirons"), option("d", "découvrir")),
            correctOptionId = "a", explanation = "« Hier » situe l'action dans le passé. On emploie ici le passé composé : avoir + participe passé.", suggestedMinutes = 5,
        ),
        Exercise(
            id = "grammar-conditionnel", skill = ExamSkill.LANGUAGE_STRUCTURES,
            title = "Le conditionnel de politesse", level = CefrLevel.B1, kind = ExerciseKind.QUIZ,
            instruction = "Complète la demande de façon naturelle.",
            prompt = "Est-ce que vous _____ m'indiquer le chemin, s'il vous plaît ?",
            options = listOf(option("a", "pouvez"), option("b", "pourriez"), option("c", "avez pu"), option("d", "pourrez")),
            correctOptionId = "b", explanation = "Le conditionnel « pourriez » rend la demande plus polie et moins directe.", suggestedMinutes = 5,
        ),
        Exercise(
            id = "grammar-accord", skill = ExamSkill.LANGUAGE_STRUCTURES,
            title = "L'accord du participe passé", level = CefrLevel.B1, kind = ExerciseKind.QUIZ,
            instruction = "Choisis la phrase correctement accordée.",
            prompt = "Quelle phrase est correcte ?",
            options = listOf(option("a", "Les lettres que j'ai écrit sont parties."), option("b", "Les lettres que j'ai écrites sont parties."), option("c", "Les lettres que j'ai écrite sont parti."), option("d", "Les lettres que j'ai écrits sont parties.")),
            correctOptionId = "b", explanation = "Avec l'auxiliaire avoir, le participe passé s'accorde avec le complément direct placé avant le verbe : « que », qui reprend « les lettres ».", suggestedMinutes = 6,
        ),
        Exercise(
            id = "grammar-connectors", skill = ExamSkill.LANGUAGE_STRUCTURES,
            title = "Les connecteurs logiques", level = CefrLevel.B2, kind = ExerciseKind.QUIZ,
            instruction = "Choisis le connecteur qui exprime la concession.",
            prompt = "_____ le trajet soit plus long, elle préfère prendre le train.",
            options = listOf(option("a", "Puisque"), option("b", "Afin que"), option("c", "Bien que"), option("d", "Dès que")),
            correctOptionId = "c", explanation = "« Bien que » introduit une concession et est suivi du subjonctif.", suggestedMinutes = 6,
        ),

        // Writing tasks follow the three TCF Canada task word ranges for guided practice.
        Exercise(
            id = "write-introduction", skill = ExamSkill.WRITING,
            title = "Présenter une expérience", level = CefrLevel.A2, kind = ExerciseKind.WRITING,
            instruction = "Écris un message clair à une personne que tu connais.",
            prompt = "Tu viens de participer à une activité qui t'a plu. Raconte ce que tu as fait, où et avec qui, puis explique pourquoi tu as aimé cette expérience.",
            minimumWords = 60, maximumWords = 120, suggestedMinutes = 12,
        ),
        Exercise(
            id = "write-invite", skill = ExamSkill.WRITING,
            title = "Inviter et organiser", level = CefrLevel.B1, kind = ExerciseKind.WRITING,
            instruction = "Rédige un courriel destiné à un ami.",
            prompt = "Tu organises une sortie le week-end prochain. Présente le programme, donne les informations pratiques et demande à ton ami de confirmer sa présence.",
            minimumWords = 120, maximumWords = 150, suggestedMinutes = 15,
        ),
        Exercise(
            id = "write-opinion", skill = ExamSkill.WRITING,
            title = "Défendre un point de vue", level = CefrLevel.B2, kind = ExerciseKind.WRITING,
            instruction = "Rédige un texte argumentatif structuré.",
            prompt = "Certaines personnes pensent que les villes devraient limiter davantage l'utilisation de la voiture. Présente plusieurs arguments, donne des exemples et exprime ton opinion personnelle.",
            minimumWords = 120, maximumWords = 180, suggestedMinutes = 20,
        ),

        // Speaking prompts are guided oral practice. Recording and AI feedback are V2.
        Exercise(
            id = "speak-introduction", skill = ExamSkill.SPEAKING,
            title = "Parler de soi", level = CefrLevel.A2, kind = ExerciseKind.SPEAKING,
            instruction = "Entraîne-toi à répondre naturellement, sans lire un texte préparé.",
            prompt = "Peux-tu te présenter et parler de ton quotidien ? Décris ton travail ou tes études, tes activités préférées et ce que tu aimerais apprendre cette année.",
            speakingDurationMinutes = 2, suggestedMinutes = 7,
        ),
        Exercise(
            id = "speak-interaction", skill = ExamSkill.SPEAKING,
            title = "Obtenir des renseignements", level = CefrLevel.B1, kind = ExerciseKind.SPEAKING,
            instruction = "Imagine un échange avec une personne qui travaille dans une école de langues.",
            prompt = "Tu souhaites suivre un cours de français. Pose des questions sur les horaires, le prix, le niveau, le matériel nécessaire et les modalités d'inscription. Prépare aussi quelques questions de suivi.",
            speakingDurationMinutes = 3, suggestedMinutes = 8,
        ),
        Exercise(
            id = "speak-opinion", skill = ExamSkill.SPEAKING,
            title = "Exprimer une opinion", level = CefrLevel.B2, kind = ExerciseKind.SPEAKING,
            instruction = "Présente une opinion structurée et illustre-la avec des exemples.",
            prompt = "Penses-tu que les cours en ligne peuvent remplacer les cours en présentiel ? Présente les avantages et les limites, puis défends ton point de vue avec des exemples concrets.",
            speakingDurationMinutes = 4, suggestedMinutes = 10,
        ),
    )

    fun findById(id: String): Exercise? = all.firstOrNull { it.id == id }

    fun forProfile(profile: ExamProfile): List<Exercise> {
        val availableSkills = profile.sections.map { it.skill }.toSet() + profile.supplementaryPracticeSkills
        return all.filter { it.skill in availableSkills }
    }

    fun diagnosticQuestions(profile: ExamProfile): List<Exercise> {
        val assessedMultipleChoiceSkills = profile.sections
            .filter { it.format == AssessmentFormat.MULTIPLE_CHOICE }
            .map { it.skill }

        return assessedMultipleChoiceSkills.flatMap { skill ->
            all.filter { it.kind == ExerciseKind.QUIZ && it.skill == skill }
        }
    }
}
