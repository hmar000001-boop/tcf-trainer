package org.tcftrainer.app.ui.screens

import android.net.Uri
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
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.tcftrainer.app.model.CuratedModelCatalog
import org.tcftrainer.app.model.InstalledModel
import org.tcftrainer.app.model.ModelCatalogEntry
import org.tcftrainer.app.model.ModelDownloadNetwork
import org.tcftrainer.app.model.ModelDownloadNetworkStatus
import org.tcftrainer.app.model.ModelDownloadProgress
import org.tcftrainer.app.model.ModelDownloader
import org.tcftrainer.app.model.ModelKind
import org.tcftrainer.app.model.ModelStore
import org.tcftrainer.app.util.runCatchingCancellable
import org.tcftrainer.app.ui.components.FriendlyCard
import org.tcftrainer.app.ui.components.SectionHeading
import java.util.Locale

@Composable
fun ModelManagerScreen(
    store: ModelStore,
    onBack: () -> Unit,
    onBeforeModelChange: suspend () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val downloader = remember(store) { ModelDownloader(store) }
    var installed by remember { mutableStateOf(emptyList<InstalledModel>()) }
    var preparing by remember { mutableStateOf(true) }
    var importingKind by remember { mutableStateOf<ModelKind?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var pendingRemoval by remember { mutableStateOf<ModelKind?>(null) }
    var pendingMeteredDownload by remember { mutableStateOf<ModelCatalogEntry?>(null) }
    var activeDownload by remember { mutableStateOf<ModelCatalogEntry?>(null) }
    var activeDownloadJob by remember { mutableStateOf<Job?>(null) }
    var downloadProgress by remember { mutableStateOf<ModelDownloadProgress?>(null) }
    var partialBytes by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }

    fun refreshModelsAndDownloads() {
        installed = store.allInstalled()
        partialBytes = CuratedModelCatalog.entries.associate { entry -> entry.id to downloader.partialBytes(entry) }
    }

    LaunchedEffect(store) {
        runCatchingCancellable { store.prepare() }
            .onSuccess { refreshModelsAndDownloads() }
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
                    refreshModelsAndDownloads()
                    message = "${model.kind.title} installé (${formatSize(model.sizeBytes)})."
                }.onFailure { error ->
                    message = error.message ?: "Impossible d'importer ce modèle."
                }
                busy = false
            }
        }
    }

    val launchDownload: (ModelCatalogEntry) -> Unit = { entry ->
        if (activeDownload == null && !busy) {
            activeDownload = entry
            downloadProgress = ModelDownloadProgress(
                downloadedBytes = downloader.partialBytes(entry),
                totalBytes = entry.approximateBytes,
            )
            message = null
            activeDownloadJob = scope.launch {
                try {
                    val stagedFile = downloader.download(entry) { progress ->
                        withContext(Dispatchers.Main.immediate) { downloadProgress = progress }
                    }
                    onBeforeModelChange()
                    val model = store.installDownloadedModel(entry, stagedFile)
                    downloader.deletePartial(entry)
                    refreshModelsAndDownloads()
                    message = "${entry.title} installé et vérifié (${formatSize(model.sizeBytes)})."
                } catch (cancelled: CancellationException) {
                    message = "Téléchargement interrompu. ${formatSize(downloader.partialBytes(entry))} pourront être repris."
                    throw cancelled
                } catch (error: Throwable) {
                    val errorMessage = error.message ?: "Le téléchargement a échoué. Tu peux réessayer."
                    if (errorMessage.contains("SHA-256", ignoreCase = true) ||
                        errorMessage.contains("format", ignoreCase = true) ||
                        errorMessage.contains("correspond", ignoreCase = true)
                    ) {
                        runCatchingCancellable { downloader.deletePartial(entry) }
                    }
                    message = errorMessage
                } finally {
                    activeDownload = null
                    activeDownloadJob = null
                    downloadProgress = null
                    refreshModelsAndDownloads()
                }
            }
        }
    }

    fun requestDownload(entry: ModelCatalogEntry) {
        when (ModelDownloadNetworkStatus.current(context)) {
            ModelDownloadNetwork.OFFLINE -> message = "Aucune connexion Internet disponible. Connecte-toi pour télécharger un modèle."
            ModelDownloadNetwork.UNMETERED -> launchDownload(entry)
            ModelDownloadNetwork.METERED -> pendingMeteredDownload = entry
        }
    }

    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = {
                activeDownloadJob?.cancel()
                onBack()
            }) { Text("← Retour") }
            if (busy || preparing || activeDownload != null) CircularProgressIndicator()
        }
        SectionHeading(
            "Mes modèles IA",
            "Télécharge un modèle vérifié depuis Hugging Face ou importe un fichier local. Après installation, toute l'IA fonctionne sur cet appareil.",
        )
        FriendlyCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("Téléchargements contrôlés", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(
                    "Les téléchargements sont lancés uniquement lorsque tu appuies sur un bouton. Ils utilisent HTTPS, reprennent les fichiers partiels et vérifient leur empreinte SHA-256 avant de remplacer un modèle installé. Aucun texte, enregistrement ou résultat n'est envoyé.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }

        ModelKind.entries.forEach { kind ->
            val model = installed.firstOrNull { it.kind == kind }
            ModelKindCard(
                kind = kind,
                model = model,
                entries = CuratedModelCatalog.entriesFor(kind),
                activeDownload = activeDownload,
                downloadProgress = downloadProgress,
                partialBytes = partialBytes,
                enabled = !busy && !preparing && activeDownload == null,
                onDownload = { entry -> requestDownload(entry) },
                onCancelDownload = { activeDownloadJob?.cancel() },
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
        Text(
            "Les modèles sont conservés dans le stockage privé de l'application. Le téléchargement peut être repris après une interruption ou un redémarrage si le fichier partiel est toujours présent. Garde l'application ouverte pendant un téléchargement; aucune activité réseau ne continue lorsque le processus est arrêté.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    pendingMeteredDownload?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingMeteredDownload = null },
            title = { Text("Utiliser les données mobiles ?") },
            text = {
                Text("${entry.title} pèse environ ${entry.sizeLabel}. Le téléchargement peut consommer beaucoup de données mobiles. Continuer ?")
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingMeteredDownload = null
                    launchDownload(entry)
                }) { Text("Télécharger") }
            },
            dismissButton = {
                TextButton(onClick = { pendingMeteredDownload = null }) { Text("Annuler") }
            },
        )
    }

    pendingRemoval?.let { kind ->
        AlertDialog(
            onDismissRequest = { pendingRemoval = null },
            title = { Text("Supprimer ce modèle ?") },
            text = { Text("${kind.title} et ses éventuels téléchargements partiels seront supprimés du stockage local. Tu pourras le réimporter ou le télécharger plus tard.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingRemoval = null
                    scope.launch {
                        busy = true
                        runCatchingCancellable { onBeforeModelChange(); store.remove(kind) }
                            .onSuccess { refreshModelsAndDownloads(); message = "Modèle supprimé." }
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
private fun ModelKindCard(
    kind: ModelKind,
    model: InstalledModel?,
    entries: List<ModelCatalogEntry>,
    activeDownload: ModelCatalogEntry?,
    downloadProgress: ModelDownloadProgress?,
    partialBytes: Map<String, Long>,
    enabled: Boolean,
    onDownload: (ModelCatalogEntry) -> Unit,
    onCancelDownload: () -> Unit,
    onImport: () -> Unit,
    onRemove: () -> Unit,
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(kind.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(kind.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (model != null) {
                Text("✓ Modèle installé · ${formatSize(model.sizeBytes)}", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
            } else {
                Text("Aucun modèle installé", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            }

            entries.forEach { entry ->
                CuratedModelRow(
                    entry = entry,
                    isDownloading = activeDownload?.id == entry.id,
                    progress = if (activeDownload?.id == entry.id) downloadProgress else null,
                    partialBytes = partialBytes[entry.id] ?: 0L,
                    enabled = enabled,
                    onDownload = { onDownload(entry) },
                    onCancel = onCancelDownload,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onImport, enabled = enabled) { Text("Importer un fichier") }
                if (model != null) {
                    OutlinedButton(onClick = onRemove, enabled = enabled) { Text("Supprimer") }
                }
            }
        }
    }
}

@Composable
private fun CuratedModelRow(
    entry: ModelCatalogEntry,
    isDownloading: Boolean,
    progress: ModelDownloadProgress?,
    partialBytes: Long,
    enabled: Boolean,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(entry.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge)
        Text("${entry.sizeLabel} · Licence ${entry.license}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(entry.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (isDownloading) {
            val current = progress?.downloadedBytes ?: partialBytes
            val total = progress?.totalBytes ?: entry.approximateBytes
            val fraction = progress?.fraction
            if (fraction == null) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else {
                LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${formatSize(current)} / ${formatSize(total)}", style = MaterialTheme.typography.labelSmall)
                TextButton(onClick = onCancel) { Text("Annuler") }
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                if (partialBytes > 0L) {
                    Text("Partiel · ${formatSize(partialBytes)} conservés", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                } else {
                    Text("Source vérifiée · Hugging Face", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(onClick = onDownload, enabled = enabled) {
                    Text(if (partialBytes > 0L) "Reprendre" else "Télécharger")
                }
            }
        }
    }
}

private fun formatSize(bytes: Long): String {
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 1.0) String.format(Locale.getDefault(), "%.2f Go", gb)
    else String.format(Locale.getDefault(), "%.0f Mo", bytes / (1024.0 * 1024.0))
}
