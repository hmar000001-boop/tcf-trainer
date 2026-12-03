package org.tcftrainer.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.tcftrainer.app.content.Exercise
import org.tcftrainer.app.content.ExerciseCatalog
import org.tcftrainer.app.content.ExerciseKind
import org.tcftrainer.app.domain.LearnerData
import org.tcftrainer.app.exam.ExamProfile
import org.tcftrainer.app.exam.ExamSkill
import org.tcftrainer.app.exam.SectionMode
import org.tcftrainer.app.ui.components.EmptyState
import org.tcftrainer.app.ui.components.SectionHeading

@Composable
fun StudyScreen(
    data: LearnerData,
    profile: ExamProfile,
    onOpenExercise: (String) -> Unit,
) {
    val assessedSkills = profile.sections
        .filter { it.mode == SectionMode.REQUIRED || data.settings.includeOptionalModules }
        .map { it.skill }
        .toSet()
    val availableSkills = assessedSkills + profile.supplementaryPracticeSkills
    var selectedSkill by remember(profile.id, data.settings.includeOptionalModules) { mutableStateOf<ExamSkill?>(null) }
    val exercises = ExerciseCatalog.forProfile(profile).filter { exercise ->
        exercise.skill in availableSkills
    }.filter { selectedSkill == null || it.skill == selectedSkill }

    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SectionHeading("S'entraîner", "Choisis une compétence et avance à ton rythme.")
        val filterSkills = availableSkills.sortedBy { it.ordinal }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            FilterChip(selected = selectedSkill == null, onClick = { selectedSkill = null }, label = { Text("Tout") })
            filterSkills.forEach { skill ->
                FilterChip(
                    selected = selectedSkill == skill,
                    onClick = { selectedSkill = skill },
                    label = { Text(skillFilterLabel(skill, isSupplemental = profile.id == "tcf-canada" && skill == ExamSkill.LANGUAGE_STRUCTURES)) },
                )
            }
        }
        if (exercises.isEmpty()) {
            EmptyState("🌱", "Aucun exercice dans ce filtre", "Choisis une autre compétence pour continuer.")
        } else {
            exercises.groupBy { it.skill }.forEach { (skill, skillExercises) ->
                SectionHeading(
                    studySkillTitle(skill, profile),
                    "${skillExercises.size} activités",
                )
                skillExercises.forEach { exercise ->
                    ExerciseListCard(
                        exercise = exercise,
                        completed = exercise.id in data.completedExerciseIds,
                        onClick = { onOpenExercise(exercise.id) },
                    )
                }
            }
        }
        if (profile.supplementaryPracticeSkills.isNotEmpty()) {
            Text(
                "La grammaire est proposée comme renforcement linguistique : elle n'est pas une épreuve distincte du TCF Canada.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            "Les exercices sont des créations originales de TCF Trainer. Ils servent à apprendre et ne reproduisent pas les sujets sécurisés de l'examen.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun ExerciseListCard(exercise: Exercise, completed: Boolean, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(skillEmoji(exercise.skill), style = MaterialTheme.typography.headlineMedium)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(exercise.title, fontWeight = FontWeight.Bold)
                Text(exercise.instruction, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(exerciseMeta(exercise), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            Text(if (completed) "✓" else "→", color = if (completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
        }
    }
}

private fun skillFilterLabel(skill: ExamSkill, isSupplemental: Boolean): String = when (skill) {
    ExamSkill.LISTENING -> "🎧 Écoute"
    ExamSkill.READING -> "📖 Lecture"
    ExamSkill.LANGUAGE_STRUCTURES -> if (isSupplemental) "🧩 Grammaire" else "🧩 Structures"
    ExamSkill.WRITING -> "✍️ Écrit"
    ExamSkill.SPEAKING -> "💬 Expression orale"
}

private fun studySkillTitle(skill: ExamSkill, profile: ExamProfile): String =
    if (skill in profile.supplementaryPracticeSkills) {
        "Grammaire — renforcement"
    } else {
        skillTitle(skill)
    }

fun skillTitle(skill: ExamSkill): String = when (skill) {
    ExamSkill.LISTENING -> "Compréhension orale"
    ExamSkill.READING -> "Compréhension écrite"
    ExamSkill.LANGUAGE_STRUCTURES -> "Maîtrise des structures"
    ExamSkill.WRITING -> "Expression écrite"
    ExamSkill.SPEAKING -> "Expression orale"
}

private fun exerciseMeta(exercise: Exercise): String = when (exercise.kind) {
    ExerciseKind.QUIZ -> "QCM · ${exercise.suggestedMinutes} min · ${exercise.level.label}"
    ExerciseKind.WRITING -> "Production écrite · ${exercise.minimumWords}–${exercise.maximumWords} mots"
    ExerciseKind.SPEAKING -> "Pratique orale · ${exercise.speakingDurationMinutes} min"
}
