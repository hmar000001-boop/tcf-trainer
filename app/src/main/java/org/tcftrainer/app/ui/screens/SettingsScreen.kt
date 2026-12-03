package org.tcftrainer.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.tcftrainer.app.domain.LearnerData
import org.tcftrainer.app.exam.ExamProfile
import org.tcftrainer.app.ui.components.FriendlyCard
import org.tcftrainer.app.ui.components.SectionHeading

@Composable
fun SettingsScreen(
    data: LearnerData,
    profile: ExamProfile,
    onEditSettings: () -> Unit,
    onManageModels: () -> Unit,
    onReset: () -> Unit,
) {
    var showResetDialog by remember { mutableStateOf(false) }
    Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SectionHeading("Mon profil", "Tes préférences et tes données restent sur cet appareil.")
        FriendlyCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(data.settings.firstName.ifBlank { "Apprenant·e" }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("${profile.title} · ${data.settings.learningGoal.label}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoPill("Objectif ${data.settings.targetLevel.label}")
                    InfoPill("${data.settings.dailyStudyMinutes} min / jour")
                }
                Text(if (data.settings.includeOptionalModules) "Modules optionnels inclus" else "Modules optionnels désactivés", style = MaterialTheme.typography.bodySmall)
                Button(onClick = onEditSettings, modifier = Modifier.fillMaxWidth()) { Text("Modifier mes préférences") }
                OutlinedButton(onClick = onManageModels, modifier = Modifier.fillMaxWidth()) { Text("Gérer mes modèles IA hors ligne") }
            }
        }
        FriendlyCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Conçu pour apprendre hors ligne", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(
                    "Aucun compte, aucune publicité, aucune API payante et aucune permission Internet. Importe des modèles locaux pour activer les conversations IA et la transcription vocale. La voix de réponse utilise une voix française installée sans accès réseau.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
        OutlinedButton(onClick = { showResetDialog = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Effacer ma progression et recommencer")
        }
        Text(
            "Version 3 · Préparation pédagogique indépendante. TCF et France Éducation international sont des marques et organismes tiers ; cette application n'est ni officielle ni affiliée à FEI.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Tout effacer ?") },
            text = { Text("Ton profil, tes résultats, tes réponses et tes brouillons enregistrés sur cet appareil seront supprimés." ) },
            confirmButton = {
                TextButton(onClick = { showResetDialog = false; onReset() }) { Text("Tout effacer") }
            },
            dismissButton = { TextButton(onClick = { showResetDialog = false }) { Text("Annuler") } },
        )
    }
}

@Composable
private fun InfoPill(text: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Text(text, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), style = MaterialTheme.typography.labelMedium)
    }
}
