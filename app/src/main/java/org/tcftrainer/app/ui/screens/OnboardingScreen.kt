package org.tcftrainer.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.tcftrainer.app.domain.CefrLevel
import org.tcftrainer.app.domain.LearnerSettings
import org.tcftrainer.app.domain.LearningGoal
import org.tcftrainer.app.exam.ExamProfileCatalog
import org.tcftrainer.app.ui.components.FriendlyCard
import org.tcftrainer.app.ui.components.Pill
import org.tcftrainer.app.ui.components.SectionHeading

@Composable
fun OnboardingScreen(
    initialSettings: LearnerSettings? = null,
    onCancel: (() -> Unit)? = null,
    onContinue: (LearnerSettings) -> Unit,
) {
    var firstName by rememberSaveable(initialSettings?.firstName) { mutableStateOf(initialSettings?.firstName.orEmpty()) }
    var goal by rememberSaveable(initialSettings?.learningGoal) { mutableStateOf(initialSettings?.learningGoal ?: LearningGoal.CITIZENSHIP) }
    var profileId by rememberSaveable(initialSettings?.examProfileId) { mutableStateOf(initialSettings?.examProfileId ?: "tcf-canada") }
    var targetLevelName by rememberSaveable(initialSettings?.targetLevel) { mutableStateOf(initialSettings?.targetLevel?.name ?: CefrLevel.B1.name) }
    var dailyMinutes by rememberSaveable(initialSettings?.dailyStudyMinutes) { mutableStateOf((initialSettings?.dailyStudyMinutes ?: 30).toFloat()) }
    var includeOptional by rememberSaveable(initialSettings?.includeOptionalModules) { mutableStateOf(initialSettings?.includeOptionalModules ?: true) }
    val targetLevel = CefrLevel.fromName(targetLevelName)

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("100 % gratuit · hors ligne")
            Text(if (initialSettings == null) "Bienvenue !" else "Ajustons ton parcours", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
            Text(
                "On va construire un parcours de français qui correspond à ton objectif, à ton niveau et au temps dont tu disposes.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        FriendlyCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeading("Comment pouvons-nous t'aider ?")
                GoalChoice(
                    emoji = "🍁",
                    title = "Citoyenneté canadienne",
                    detail = "Préparation au TCF Canada",
                    selected = goal == LearningGoal.CITIZENSHIP,
                    onClick = { goal = LearningGoal.CITIZENSHIP; profileId = "tcf-canada" },
                )
                GoalChoice(
                    emoji = "🎓",
                    title = "Études au Québec",
                    detail = "Préparation au TCF tout public",
                    selected = goal == LearningGoal.EDUCATION,
                    onClick = { goal = LearningGoal.EDUCATION; profileId = "tcf-tout-public" },
                )
                GoalChoice(
                    emoji = "🌱",
                    title = "Progresser en français",
                    detail = "Choisir le format qui te convient",
                    selected = goal == LearningGoal.PERSONAL,
                    onClick = { goal = LearningGoal.PERSONAL },
                )
            }
        }

        if (goal == LearningGoal.PERSONAL) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeading("Choisis ton examen")
                ExamProfileCatalog.all.forEach { profile ->
                    GoalChoice(
                        emoji = if (profile.id == "tcf-canada") "🍁" else "📘",
                        title = profile.title,
                        detail = profile.subtitle,
                        selected = profileId == profile.id,
                        onClick = { profileId = profile.id },
                    )
                }
            }
        }

        FriendlyCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeading("Ton objectif d'apprentissage")
                OutlinedTextField(
                    value = firstName,
                    onValueChange = { firstName = it.take(40) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Comment t'appeler ? (facultatif)") },
                    singleLine = true,
                )
                Text("Quel niveau souhaites-tu atteindre ?", fontWeight = FontWeight.SemiBold)
                CefrLevel.entries.chunked(3).forEach { levels ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        levels.forEach { level ->
                            FilterChip(
                                selected = targetLevel == level,
                                onClick = { targetLevelName = level.name },
                                label = { Text(level.label) },
                            )
                        }
                    }
                }
                Text("Temps disponible chaque jour : ${dailyMinutes.toInt()} min", fontWeight = FontWeight.SemiBold)
                Slider(
                    value = dailyMinutes,
                    onValueChange = { dailyMinutes = it },
                    valueRange = 15f..90f,
                    steps = 14,
                )
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("15 min", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("90 min", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (profileId == "tcf-tout-public") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeOptional, onCheckedChange = { includeOptional = it })
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Inclure l'expression orale et écrite", fontWeight = FontWeight.SemiBold)
                            Text("Ces modules sont facultatifs dans le TCF tout public.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        Button(
            onClick = {
                onContinue(
                    LearnerSettings(
                        isConfigured = true,
                        firstName = firstName.trim(),
                        examProfileId = profileId,
                        learningGoal = goal,
                        targetLevel = targetLevel,
                        dailyStudyMinutes = dailyMinutes.toInt(),
                        includeOptionalModules = includeOptional,
                    ),
                )
            },
            modifier = Modifier.fillMaxWidth().height(54.dp),
        ) {
            Text(if (initialSettings == null) "Créer mon parcours  →" else "Enregistrer mes préférences")
        }
        if (onCancel != null) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Annuler") }
        }
        Text(
            "Tes réponses et ta progression restent sur cet appareil. Aucun compte n'est nécessaire.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GoalChoice(
    emoji: String,
    title: String,
    detail: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        ),
        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(emoji, style = MaterialTheme.typography.headlineSmall)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontWeight = FontWeight.Bold)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (selected) Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
        }
    }
}
