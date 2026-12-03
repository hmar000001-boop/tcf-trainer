package org.tcftrainer.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.tcftrainer.app.audio.LocalFrenchSpeech
import org.tcftrainer.app.content.Exercise
import org.tcftrainer.app.content.ExerciseCatalog
import org.tcftrainer.app.domain.CefrLevel
import org.tcftrainer.app.domain.DiagnosticEngine
import org.tcftrainer.app.domain.SkillEstimate
import org.tcftrainer.app.exam.ExamProfile
import org.tcftrainer.app.exam.ExamSkill
import org.tcftrainer.app.ui.components.EmptyState
import org.tcftrainer.app.ui.components.FriendlyCard
import org.tcftrainer.app.ui.components.Pill
import org.tcftrainer.app.ui.components.SectionHeading

private enum class DiagnosticPhase { INTRO, QUESTIONS, SELF_ASSESSMENT, RESULTS }

@Composable
fun DiagnosticScreen(
    profile: ExamProfile,
    assessExpressiveSkills: Boolean,
    speechAvailability: LocalFrenchSpeech.Availability,
    onSpeak: (String) -> Unit,
    onCompleted: (Map<ExamSkill, SkillEstimate>) -> Unit,
    onBack: () -> Unit,
) {
    val questions = remember(profile.id) { ExerciseCatalog.diagnosticQuestions(profile) }
    var phase by rememberSaveable(profile.id, assessExpressiveSkills) { mutableStateOf(DiagnosticPhase.INTRO.name) }
    var questionIndex by rememberSaveable(profile.id, assessExpressiveSkills) { mutableStateOf(0) }
    var encodedAnswers by rememberSaveable(profile.id, assessExpressiveSkills) { mutableStateOf("") }
    var writingLevelName by rememberSaveable(profile.id, assessExpressiveSkills) { mutableStateOf<String?>(null) }
    var speakingLevelName by rememberSaveable(profile.id, assessExpressiveSkills) { mutableStateOf<String?>(null) }
    val answers = encodedAnswers.split(";").mapNotNull { entry ->
        val separator = entry.indexOf('=')
        if (separator <= 0) null else entry.substring(0, separator) to entry.substring(separator + 1)
    }.toMap()
    val selfAssessments = if (assessExpressiveSkills) {
        buildMap {
            writingLevelName?.let { put(ExamSkill.WRITING, CefrLevel.fromName(it)) }
            speakingLevelName?.let { put(ExamSkill.SPEAKING, CefrLevel.fromName(it)) }
        }
    } else {
        emptyMap()
    }
    val results = DiagnosticEngine.evaluate(profile, questions, answers, selfAssessments)
    val currentPhase = DiagnosticPhase.valueOf(phase)

    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        OutlinedButton(onClick = onBack) { Text("← Retour") }
        when (currentPhase) {
            DiagnosticPhase.INTRO -> {
                Pill("BILAN DE DÉPART")
                Text("Fais connaissance avec ton niveau 🧭", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                Text(
                    "Ce petit diagnostic va repérer tes points forts et les compétences à travailler en priorité. Il ne remplace pas un examen blanc officiel.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FriendlyCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        DiagnosticIntroRow("📝", "${questions.size} questions", "Compréhension et structures selon ton examen")
                        if (assessExpressiveSkills) {
                            DiagnosticIntroRow("✍️", "2 autoévaluations", "Expression écrite et orale")
                        } else {
                            DiagnosticIntroRow("📘", "Épreuves QCM", "Modules d'expression facultatifs non sélectionnés")
                        }
                        DiagnosticIntroRow("⏱️", "Environ 10 à 15 minutes", "Tu peux prendre ton temps")
                        DiagnosticIntroRow("🔒", "Privé", "Les réponses restent sur ton appareil")
                    }
                }
                Button(onClick = { phase = DiagnosticPhase.QUESTIONS.name }, modifier = Modifier.fillMaxWidth()) {
                    Text("Commencer le bilan")
                }
            }

            DiagnosticPhase.QUESTIONS -> {
                val question = questions[questionIndex]
                val progress = (questionIndex + 1).toFloat() / questions.size
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Question ${questionIndex + 1} sur ${questions.size}", fontWeight = FontWeight.Bold)
                    Text("${(progress * 100).toInt()} %", color = MaterialTheme.colorScheme.primary)
                }
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                QuestionContent(question, answers[question.id], speechAvailability, onSpeak) { selectedOption ->
                    val updated = answers.toMutableMap().apply { put(question.id, selectedOption) }
                    encodedAnswers = updated.entries.joinToString(";") { (id, option) -> "$id=$option" }
                }
                Button(
                    onClick = {
                        if (questionIndex == questions.lastIndex) {
                            if (assessExpressiveSkills) {
                                phase = DiagnosticPhase.SELF_ASSESSMENT.name
                            } else {
                                onCompleted(DiagnosticEngine.evaluate(profile, questions, answers, emptyMap()))
                                phase = DiagnosticPhase.RESULTS.name
                            }
                        } else {
                            questionIndex += 1
                        }
                    },
                    enabled = answers.containsKey(question.id),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (questionIndex == questions.lastIndex) "Continuer" else "Question suivante") }
                Text("Aucune réponse n'est affichée pendant le bilan. Tu découvriras tes repères à la fin.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            DiagnosticPhase.SELF_ASSESSMENT -> {
                SectionHeading("Et pour l'expression ?", "Choisis le descriptif qui ressemble le plus à ce que tu arrives à faire aujourd'hui.")
                SelfAssessmentCard(
                    title = "Expression écrite",
                    description = "Quand tu écris en français, quel énoncé te correspond le mieux ?",
                    selected = writingLevelName?.let(CefrLevel::fromName),
                    onSelect = { writingLevelName = it.name },
                )
                SelfAssessmentCard(
                    title = "Expression orale",
                    description = "Quand tu parles en français, quel énoncé te correspond le mieux ?",
                    selected = speakingLevelName?.let(CefrLevel::fromName),
                    onSelect = { speakingLevelName = it.name },
                )
                Button(
                    onClick = {
                        onCompleted(results)
                        phase = DiagnosticPhase.RESULTS.name
                    },
                    enabled = writingLevelName != null && speakingLevelName != null,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Voir mon bilan") }
            }

            DiagnosticPhase.RESULTS -> {
                Pill("TON PREMIER REPÈRE", background = MaterialTheme.colorScheme.primaryContainer)
                Text("Bravo d'avoir pris ce temps ! ✨", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                Text("Voici les repères qui vont guider tes prochaines activités.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                FriendlyCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        results.forEach { (skill, estimate) ->
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(skillTitle(skill), fontWeight = FontWeight.SemiBold)
                                    Text(estimate.confidence.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Pill(estimate.level.label)
                            }
                        }
                    }
                }
                EmptyState(
                    "🌱",
                    "Un point de départ, pas une étiquette",
                    if (assessExpressiveSkills) {
                        "Les questions sont courtes et donnent une estimation provisoire. L’écrit et l’oral sont autoévalués dans ce bilan initial ; tu peux les approfondir ensuite avec le Coach IA local. Refaire le bilan plus tard permettra de voir tes progrès."
                    } else {
                        "Les résultats QCM sont indicatifs. Tu as choisi de ne pas inclure les modules facultatifs d'expression écrite et orale dans ton parcours actuel."
                    },
                )
                Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Voir mon programme") }
                OutlinedButton(
                    onClick = {
                        encodedAnswers = ""
                        questionIndex = 0
                        writingLevelName = null
                        speakingLevelName = null
                        phase = DiagnosticPhase.INTRO.name
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Recommencer le bilan") }
            }
        }
    }
}

@Composable
private fun DiagnosticIntroRow(emoji: String, title: String, detail: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(emoji, style = MaterialTheme.typography.titleLarge)
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, fontWeight = FontWeight.Bold)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun QuestionContent(
    question: Exercise,
    selected: String?,
    speechAvailability: LocalFrenchSpeech.Availability,
    onSpeak: (String) -> Unit,
    onSelect: (String) -> Unit,
) {
    var showTranscript by rememberSaveable(question.id) { mutableStateOf(false) }
    FriendlyCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Pill(if (question.skill == ExamSkill.LISTENING) "Compréhension orale" else skillTitle(question.skill))
            question.listeningScript?.let { script ->
                Button(
                    onClick = { onSpeak(script) },
                    enabled = speechAvailability == LocalFrenchSpeech.Availability.READY,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("🎧 Écouter le passage") }
                if (speechAvailability != LocalFrenchSpeech.Availability.READY) VoiceAvailabilityMessage(speechAvailability)
                Text("Écoute autant de fois que nécessaire pour ce bilan de départ.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = { showTranscript = !showTranscript }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (showTranscript) "Masquer la transcription" else "Afficher la transcription à la place")
                }
                if (showTranscript) Text(script, style = MaterialTheme.typography.bodyMedium)
            }
            question.readingText?.let { text ->
                Text(text, style = MaterialTheme.typography.bodyLarge)
            }
            Text(question.prompt, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            question.options.forEach { option ->
                Card(
                    onClick = { onSelect(option.id) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected == option.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    ),
                ) {
                    Row(Modifier.padding(13.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(if (selected == option.id) "◉" else "○", color = MaterialTheme.colorScheme.primary)
                        Text(option.text)
                    }
                }
            }
        }
    }
}

@Composable
private fun SelfAssessmentCard(
    title: String,
    description: String,
    selected: CefrLevel?,
    onSelect: (CefrLevel) -> Unit,
) {
    FriendlyCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant)
            CefrLevel.entries.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    row.forEach { level ->
                        FilterChip(
                            selected = selected == level,
                            onClick = { onSelect(level) },
                            label = { Text(level.label) },
                        )
                    }
                }
            }
            selected?.let {
                Text("${it.label} · ${selfAssessmentDescription(it)}", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private fun selfAssessmentDescription(level: CefrLevel): String = when (level) {
    CefrLevel.A1 -> "Je peux me présenter et utiliser des phrases très simples."
    CefrLevel.A2 -> "Je peux décrire mon quotidien et échanger sur des sujets familiers."
    CefrLevel.B1 -> "Je peux raconter une expérience et expliquer mon opinion."
    CefrLevel.B2 -> "Je peux argumenter clairement et développer mes idées."
    CefrLevel.C1 -> "Je peux m'exprimer avec aisance sur des sujets complexes."
    CefrLevel.C2 -> "Je peux nuancer avec précision et adapter mon registre."
}
