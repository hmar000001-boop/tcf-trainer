package org.tcftrainer.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.tcftrainer.app.audio.LocalFrenchSpeech
import org.tcftrainer.app.content.Exercise
import org.tcftrainer.app.content.ExerciseKind
import org.tcftrainer.app.content.WordCounter
import org.tcftrainer.app.exam.ExamSkill
import org.tcftrainer.app.ui.components.FriendlyCard
import org.tcftrainer.app.ui.components.Pill
import org.tcftrainer.app.ui.components.SectionHeading

@Composable
fun ExerciseScreen(
    exercise: Exercise,
    initialDraft: String,
    speechAvailability: LocalFrenchSpeech.Availability,
    onSpeak: (String) -> Unit,
    onStopSpeech: () -> Unit,
    onDraftChanged: (String) -> Unit,
    onQuizAnswered: (correct: Boolean) -> Unit,
    onCompleted: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp),
    ) {
        OutlinedButton(onClick = onBack) { Text("← Retour aux exercices") }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(exercise.level.label)
            Pill(exerciseTitle(exercise.skill), background = MaterialTheme.colorScheme.surfaceVariant, foreground = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SectionHeading(exercise.title, exercise.instruction)
        when (exercise.kind) {
            ExerciseKind.QUIZ -> QuizContent(
                exercise = exercise,
                speechAvailability = speechAvailability,
                onSpeak = onSpeak,
                onStopSpeech = onStopSpeech,
                onAnswered = onQuizAnswered,
                onCompleted = onCompleted,
            )
            ExerciseKind.WRITING -> WritingContent(
                exercise = exercise,
                initialDraft = initialDraft,
                onDraftChanged = onDraftChanged,
                onCompleted = onCompleted,
            )
            ExerciseKind.SPEAKING -> SpeakingContent(
                exercise = exercise,
                speechAvailability = speechAvailability,
                onSpeak = onSpeak,
                onCompleted = onCompleted,
            )
        }
    }
}

@Composable
private fun QuizContent(
    exercise: Exercise,
    speechAvailability: LocalFrenchSpeech.Availability,
    onSpeak: (String) -> Unit,
    onStopSpeech: () -> Unit,
    onAnswered: (Boolean) -> Unit,
    onCompleted: () -> Unit,
) {
    var selected by rememberSaveable(exercise.id) { mutableStateOf<String?>(null) }
    var submitted by rememberSaveable(exercise.id) { mutableStateOf(false) }
    var showTranscript by rememberSaveable(exercise.id) { mutableStateOf(false) }
    val correct = selected == exercise.correctOptionId

    exercise.readingText?.let { context ->
        FriendlyCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("À lire", fontWeight = FontWeight.Bold)
                Text(context, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }

    exercise.listeningScript?.let { script ->
        FriendlyCard(containerColor = MaterialTheme.colorScheme.tertiaryContainer) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("🎧 Écoute", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Button(
                    onClick = { onSpeak(script) },
                    enabled = speechAvailability == LocalFrenchSpeech.Availability.READY,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Écouter l'annonce") }
                if (speechAvailability == LocalFrenchSpeech.Availability.READY) {
                    OutlinedButton(onClick = onStopSpeech, modifier = Modifier.fillMaxWidth()) { Text("Arrêter l'écoute") }
                } else {
                    VoiceAvailabilityMessage(speechAvailability)
                }
                OutlinedButton(onClick = { showTranscript = !showTranscript }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (showTranscript) "Masquer la transcription" else "Afficher la transcription")
                }
                if (showTranscript) Text(script, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }

    FriendlyCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(exercise.prompt, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            exercise.options.forEach { option ->
                Card(
                    onClick = { if (!submitted) selected = option.id },
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = when {
                            submitted && option.id == exercise.correctOptionId -> MaterialTheme.colorScheme.primaryContainer
                            selected == option.id -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                    ),
                ) {
                    Row(Modifier.padding(13.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(if (selected == option.id) "◉" else "○", color = MaterialTheme.colorScheme.primary)
                        Text(option.text, modifier = Modifier.weight(1f))
                    }
                }
            }
            if (submitted) {
                FriendlyCard(containerColor = if (correct) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer) {
                    Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(if (correct) "Bien joué ! ✨" else "On apprend de chaque essai 🌱", fontWeight = FontWeight.Bold)
                        Text(exercise.explanation.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Button(onClick = onCompleted, modifier = Modifier.fillMaxWidth()) { Text("Terminer l'activité") }
            } else {
                Button(
                    onClick = {
                        submitted = true
                        onAnswered(correct)
                    },
                    enabled = selected != null,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Vérifier ma réponse") }
            }
        }
    }
}

@Composable
private fun WritingContent(
    exercise: Exercise,
    initialDraft: String,
    onDraftChanged: (String) -> Unit,
    onCompleted: () -> Unit,
) {
    var text by rememberSaveable(exercise.id) { mutableStateOf(initialDraft) }
    var completed by rememberSaveable(exercise.id) { mutableStateOf(false) }
    val wordCount = remember(text) { WordCounter.count(text) }
    val minimum = exercise.minimumWords ?: 0
    val maximum = exercise.maximumWords ?: Int.MAX_VALUE
    val inRange = wordCount in minimum..maximum

    LaunchedEffect(text, exercise.id) {
        delay(350)
        onDraftChanged(text)
    }

    FriendlyCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Ta consigne", fontWeight = FontWeight.Bold)
            Text(exercise.prompt, style = MaterialTheme.typography.bodyLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("${exercise.minimumWords}–${exercise.maximumWords} mots")
                Pill("${exercise.suggestedMinutes} min", background = MaterialTheme.colorScheme.surfaceVariant, foreground = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedTextField(
                value = text,
                onValueChange = { text = it; completed = false },
                modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp),
                label = { Text("Commence à écrire ici…") },
                placeholder = { Text("Bonjour…") },
                minLines = 8,
            )
            Text(
                "$wordCount / ${exercise.maximumWords} mots",
                color = when {
                    wordCount > maximum -> MaterialTheme.colorScheme.error
                    inRange -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                when {
                    wordCount < minimum -> "Il te manque ${minimum - wordCount} mots pour atteindre la limite minimale."
                    wordCount > maximum -> "Ton texte dépasse la limite de ${wordCount - maximum} mots."
                    else -> "Parfait : ton texte est dans la fourchette demandée."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    FriendlyCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("Relis-toi avant de terminer", fontWeight = FontWeight.Bold)
            Text("• Ai-je répondu à toutes les parties de la consigne ?")
            Text("• Mon texte est-il organisé et facile à suivre ?")
            Text("• Ai-je vérifié les accords, les temps et la ponctuation ?")
            Text("• Ai-je respecté le registre demandé ?")
        }
    }
    if (!completed) {
        Button(onClick = { onDraftChanged(text); completed = true; onCompleted() }, enabled = inRange, modifier = Modifier.fillMaxWidth()) {
            Text("J'ai terminé mon texte")
        }
    } else {
        Pill("Texte enregistré sur cet appareil")
    }
    Text(
        "Tu peux aussi demander une relecture personnalisée au Coach IA local après avoir terminé. Son retour est pédagogique et ne constitue pas une note TCF officielle.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SpeakingContent(
    exercise: Exercise,
    speechAvailability: LocalFrenchSpeech.Availability,
    onSpeak: (String) -> Unit,
    onCompleted: () -> Unit,
) {
    var practiced by rememberSaveable(exercise.id) { mutableStateOf(false) }
    FriendlyCard(containerColor = MaterialTheme.colorScheme.tertiaryContainer) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("💬 À toi de parler !", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(exercise.prompt, style = MaterialTheme.typography.bodyLarge)
            Pill("Environ ${exercise.speakingDurationMinutes} min", background = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
            OutlinedButton(
                onClick = { onSpeak(exercise.prompt) },
                enabled = speechAvailability == LocalFrenchSpeech.Availability.READY,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Écouter la consigne") }
            if (speechAvailability != LocalFrenchSpeech.Availability.READY) VoiceAvailabilityMessage(speechAvailability)
        }
    }
    FriendlyCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Petit conseil", fontWeight = FontWeight.Bold)
            Text("• Réponds avec tes propres mots, sans lire un texte.")
            Text("• Donne un exemple précis pour développer tes idées.")
            Text("• Utilise des connecteurs pour organiser ta réponse.")
            Text("• Essaie de parler jusqu'au bout du temps proposé.")
        }
    }
    if (!practiced) {
        Button(onClick = { practiced = true; onCompleted() }, modifier = Modifier.fillMaxWidth()) {
            Text("J'ai pratiqué à voix haute")
        }
    } else {
        Pill("Pratique orale terminée")
    }
    Text(
        "Pour une conversation enregistrée, une transcription et un retour oral, ouvre le Coach IA local. Cette activité sert ici à pratiquer librement à voix haute.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun VoiceAvailabilityMessage(availability: LocalFrenchSpeech.Availability) {
    val message = when (availability) {
        LocalFrenchSpeech.Availability.CHECKING -> "Recherche d'une voix française installée…"
        LocalFrenchSpeech.Availability.READY -> "Une voix française locale est disponible."
        LocalFrenchSpeech.Availability.NO_LOCAL_FRENCH_VOICE -> "Aucune voix française hors ligne n'est installée. Dans les paramètres Android, télécharge une voix française pour la synthèse vocale. L'application ne téléchargera rien elle-même."
        LocalFrenchSpeech.Availability.ERROR -> "La synthèse vocale n'a pas pu démarrer sur cet appareil."
    }
    Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}


private fun exerciseTitle(skill: ExamSkill): String = when (skill) {
    ExamSkill.LANGUAGE_STRUCTURES -> "Grammaire"
    else -> skillTitle(skill)
}
