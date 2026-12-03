package org.tcftrainer.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.tcftrainer.app.domain.LearnerData
import org.tcftrainer.app.domain.StudyActivity
import org.tcftrainer.app.exam.ExamProfile
import org.tcftrainer.app.exam.ExamSkill
import org.tcftrainer.app.exam.SectionMode
import org.tcftrainer.app.ui.components.FriendlyCard
import org.tcftrainer.app.ui.components.Pill
import org.tcftrainer.app.ui.components.SectionHeading
import org.tcftrainer.app.ui.components.StatCard

@Composable
fun DashboardScreen(
    data: LearnerData,
    profile: ExamProfile,
    activities: List<StudyActivity>,
    onOpenExercise: (String) -> Unit,
    onOpenStudy: () -> Unit,
    onOpenDiagnostic: () -> Unit,
    onOpenCoach: () -> Unit,
    onOpenMockExams: () -> Unit,
) {
    val hasDiagnostic = data.diagnosticCompletedAtEpochMillis != null
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Bonjour${data.settings.firstName.takeIf { it.isNotBlank() }?.let { ", $it" } ?: ""} 👋", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
            Text("Un petit pas aujourd'hui, un grand progrès demain.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        FriendlyCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Pill("TON PARCOURS", background = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
                    Spacer(Modifier.weight(1f))
                    Text("🌿", style = MaterialTheme.typography.headlineMedium)
                }
                Text(profile.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text("Objectif : ${data.settings.targetLevel.label} · ${data.settings.dailyStudyMinutes} min par jour", color = MaterialTheme.colorScheme.onPrimaryContainer)
                if (!hasDiagnostic) {
                    Text("Commence par un petit bilan pour découvrir tes points forts et les compétences à travailler.", color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Button(onClick = onOpenDiagnostic, modifier = Modifier.fillMaxWidth()) {
                        Text("Faire mon bilan de départ")
                    }
                } else {
                    Text("Ton bilan est enregistré. Ton programme s'adapte à tes résultats.", color = MaterialTheme.colorScheme.onPrimaryContainer)
                    OutlinedButton(onClick = onOpenDiagnostic, modifier = Modifier.fillMaxWidth()) {
                        Text("Refaire mon bilan")
                    }
                }
            }
        }

        FriendlyCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🗣️", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Parle avec ton coach IA", fontWeight = FontWeight.Bold)
                        Text("Simule l'oral et travaille tes textes, hors ligne.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Button(onClick = onOpenCoach, modifier = Modifier.fillMaxWidth()) { Text("Ouvrir le coach") }
            }
        }

        FriendlyCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("📝", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Examen blanc complet", fontWeight = FontWeight.Bold)
                        Text("Entraîne-toi avec un chronomètre, des sections complètes et un bilan détaillé.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Button(onClick = onOpenMockExams, modifier = Modifier.fillMaxWidth()) {
                    Text(if (data.activeMockExam != null) "Reprendre mon examen blanc" else "Préparer un examen blanc")
                }
                if (data.mockExamHistory.isNotEmpty()) {
                    val latest = data.mockExamHistory.firstOrNull { it.profileId == profile.id }
                    if (latest != null) {
                        Text("Dernière simulation : ${latest.overallAccuracyPercent?.let { "$it %" } ?: "résultat disponible"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        val plannedMinutes = activities.sumOf { it.durationMinutes }
        SectionHeading(
            "Aujourd'hui",
            if (plannedMinutes > 0) "$plannedMinutes min prévues sur ${data.settings.dailyStudyMinutes} min disponibles. Des activités choisies selon tes besoins."
            else "Des activités courtes, choisies selon ton objectif.",
        )
        if (activities.isEmpty()) {
            FriendlyCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ton programme est prêt à évoluer.", fontWeight = FontWeight.Bold)
                    Text("Ouvre l'espace d'entraînement pour choisir une activité.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = onOpenStudy) { Text("Voir les exercices") }
                }
            }
        } else {
            activities.forEachIndexed { index, activity ->
                Card(
                    onClick = { onOpenExercise(activity.exercise.id) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Row(
                        modifier = Modifier.padding(15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(skillEmoji(activity.exercise.skill), style = MaterialTheme.typography.headlineMedium)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(activity.exercise.title, fontWeight = FontWeight.Bold)
                            Text(activity.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${activity.durationMinutes} min · ${activity.exercise.level.label}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Text("→", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            OutlinedButton(onClick = onOpenStudy, modifier = Modifier.fillMaxWidth()) { Text("Voir tous les exercices") }
        }

        SectionHeading("Tes repères", "Une estimation indicative, pas une note officielle TCF.")
        val relevantSkills = profile.sections
            .filter { it.mode == SectionMode.REQUIRED || data.settings.includeOptionalModules }
            .map { it.skill }
            .distinct()
        relevantSkills.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { skill ->
                    val estimate = data.skillProgress[skill]?.diagnostic
                    StatCard(
                        emoji = skillEmoji(skill),
                        value = estimate?.level?.label ?: "—",
                        label = when (skill) {
                            ExamSkill.LISTENING -> "Écoute"
                            ExamSkill.READING -> "Lecture"
                            ExamSkill.LANGUAGE_STRUCTURES -> "Structures"
                            ExamSkill.WRITING -> "Écrit"
                            ExamSkill.SPEAKING -> "Expression orale"
                        },
                        modifier = Modifier.weight(1f),
                        tint = MaterialTheme.colorScheme.surface,
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Text(
            "Les repères de niveau sont provisoires. Le bilan écrit et oral repose sur ton autoévaluation dans cette première version.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

fun skillEmoji(skill: ExamSkill): String = when (skill) {
    ExamSkill.LISTENING -> "🎧"
    ExamSkill.READING -> "📖"
    ExamSkill.LANGUAGE_STRUCTURES -> "🧩"
    ExamSkill.WRITING -> "✍️"
    ExamSkill.SPEAKING -> "💬"
}
