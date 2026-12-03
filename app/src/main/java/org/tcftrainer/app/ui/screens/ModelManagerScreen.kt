package org.tcftrainer.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.net.Uri
import org.tcftrainer.app.model.InstalledModel
import org.tcftrainer.app.model.ModelKind
import org.tcftrainer.app.model.ModelStore
import org.tcftrainer.app.util.runCatchingCancellable
import org.tcftrainer.app.ui.components.FriendlyCard
import org.tcftrainer.app.ui.components.SectionHeading
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun ModelManagerScreen(
    store: ModelStore,
    onBack: () -> Unit,
    onBeforeModelChange: suspend () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var installed by remember { mutableStateOf(emptyList<InstalledModel>()) }
    var preparing by remember { mutableStateOf(true) }
    var importingKind by remember { mutableStateOf<ModelKind?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var pendingRemoval by remember { mutableStateOf<ModelKind?>(null) }

    LaunchedEffect(store) {
        runCatchingCancellable { store.prepare() }
            .onSuccess { installed = store.allInstalled() }
            .onFailure { error -> message = error.message ?: "Impossible de vérifier les modèles locaux." }
        preparing = false
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val kind = importingKind
        importingKind = null
        if (uri != null && kind != null) {
            scope.launch {
                busy = true
                message = null
                runCatchingCancellable {
                    onBeforeModelChange()
                    store.importModel(uri, kind)
                }.onSuccess { model ->
                    installed = store.allInstalled()
                    message = "${model.kind.title} installé (${formatSize(model.sizeBytes)})."
                }.onFailure { error ->
                    message = error.message ?: "Impossible d'importer ce modèle."
                }
                busy = false
            }
        }
    }

    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onBack) { Text("← Retour") }
            if (busy || preparing) CircularProgressIndicator()
        }
        SectionHeading("Mes modèles locaux", "Importe les modèles une fois. Ils restent sur cet appareil et fonctionnent sans connexion.")
        FriendlyCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("Aucun téléchargement dans l'app", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(
                    "Télécharge les fichiers depuis les pages officielles des modèles dans ton navigateur, puis importe-les ici. TCF Trainer n'a pas la permission Internet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
        ModelKind.entries.forEach { kind ->
            val model = installed.firstOrNull { it.kind == kind }
            ModelCard(
                kind = kind,
                model = model,
                enabled = !busy && !preparing,
                onImport = {
                    importingKind = kind
                    picker.launch(arrayOf("*/*"))
                },
                onRemove = { pendingRemoval = kind },
            )
        }
        message?.let { text ->
            FriendlyCard {
                Text(text, modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurface)
            }
        }
        FriendlyCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Modèles recommandés", fontWeight = FontWeight.Bold)
                Text("Coach IA · Qwen3 1.7B GGUF Q4_K_M · environ 1,28 Go", style = MaterialTheme.typography.bodySmall)
                Text("Reconnaissance vocale · Whisper ggml-base.bin · environ 148 Mo", style = MaterialTheme.typography.bodySmall)
                Text("Prévois de l'espace libre supplémentaire pour la copie d'importation. Les modèles ne sont pas inclus dans l'APK.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(
            "Fichiers attendus : un modèle Qwen au format .gguf ; pour Whisper, ggml-base.bin, ggml-small.bin ou ggml-tiny.bin (pas les variantes .en). Les modèles sont volumineux : prévois de l'espace de stockage et de la mémoire vive.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    pendingRemoval?.let { kind ->
        AlertDialog(
            onDismissRequest = { pendingRemoval = null },
            title = { Text("Supprimer ce modèle ?") },
            text = { Text("${kind.title} sera supprimé du stockage local. Tu pourras le réimporter plus tard.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingRemoval = null
                    scope.launch {
                        busy = true
                        runCatchingCancellable { onBeforeModelChange(); store.remove(kind) }
                            .onSuccess { installed = store.allInstalled(); message = "Modèle supprimé." }
                            .onFailure { message = it.message ?: "Suppression impossible." }
                        busy = false
                    }
                }) { Text("Supprimer") }
            },
            dismissButton = { TextButton(onClick = { pendingRemoval = null }) { Text("Annuler") } },
        )
    }
}

@Composable
private fun ModelCard(
    kind: ModelKind,
    model: InstalledModel?,
    enabled: Boolean,
    onImport: () -> Unit,
    onRemove: () -> Unit,
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(kind.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(kind.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (model != null) {
                Text("✓ Installé · ${formatSize(model.sizeBytes)}", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
            } else {
                Text("Pas encore installé", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onImport, enabled = enabled) { Text(if (model == null) "Importer" else "Remplacer") }
                if (model != null) OutlinedButton(onClick = onRemove, enabled = enabled) { Text("Supprimer") }
            }
        }
    }
}

private fun formatSize(bytes: Long): String {
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 1.0) String.format(Locale.getDefault(), "%.2f Go", gb)
    else String.format(Locale.getDefault(), "%.0f Mo", bytes / (1024.0 * 1024.0))
}
