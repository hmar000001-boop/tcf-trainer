package org.tcftrainer.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.tcftrainer.app.domain.LearnerData
import org.tcftrainer.app.exam.ExamProfile
import org.tcftrainer.app.exam.ExamSkill
import org.tcftrainer.app.exam.SectionMode
import org.tcftrainer.app.ui.components.EmptyState
import org.tcftrainer.app.ui.components.FriendlyCard
import org.tcftrainer.app.ui.components.SectionHeading
import org.tcftrainer.app.ui.components.SkillProgressRow
import org.tcftrainer.app.ui.components.StatCard

@Composable
fun ProgressScreen(data: LearnerData, profile: ExamProfile) {
    val relevantSkills = profile.sections
        .filter { it.mode == SectionMode.REQUIRED || data.settings.includeOptionalModules }
        .map { it.skill } + profile.supplementaryPracticeSkills
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        SectionHeading("Ta progression", "Observe tes acquis et les prochaines compétences à renforcer.")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            StatCard("✅", data.completedExerciseCount.toString(), "Activités terminées", modifier = Modifier.weight(1f))
            StatCard("🎯", data.overallAccuracyPercent?.let { "$it %" } ?: "—", "Réponses justes", modifier = Modifier.weight(1f), tint = MaterialTheme.colorScheme.secondaryContainer)
        }
        FriendlyCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Niveau par compétence", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (data.diagnosticCompletedAtEpochMillis == null) {
                    EmptyState(
                        emoji = "🧭",
                        title = "Ton bilan n'a pas encore été fait",
                        body = "Passe le diagnostic pour obtenir des repères de départ. Les résultats restent indicatifs.",
                    )
                } else {
                    relevantSkills.forEach { skill ->
                        val progress = data.skillProgress[skill]
                        val estimate = progress?.diagnostic
                        SkillProgressRow(
                            title = if (skill in profile.supplementaryPracticeSkills) {
                                "${skillTitle(skill)} · renforcement"
                            } else {
                                skillTitle(skill)
                            },
                            level = estimate?.level?.label ?: "À évaluer",
                            confidence = estimate?.confidence?.label ?: "Pas encore évalué",
                            progress = estimate?.level?.rank?.div(6f) ?: 0f,
                        )
                        Text(
                            "Pratique : ${progress?.accuracyPercent?.let { "$it % de réussite" } ?: "pas encore de réponse"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        FriendlyCard(containerColor = MaterialTheme.colorScheme.tertiaryContainer) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Comment lire ces résultats ?", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                Text(
                    "Les niveaux sont des repères de travail et ne reproduisent pas le calcul officiel des scores TCF. Ce bilan comprend une autoévaluation de l’écrit et de l’oral ; tu peux approfondir ces compétences avec le Coach IA local. Ses retours restent pédagogiques et indicatifs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }
        }
    }
}
