package org.tcftrainer.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.app.ActivityManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.withFrameNanos
import org.tcftrainer.app.ai.ChatMessage
import org.tcftrainer.app.ai.CoachMode
import org.tcftrainer.app.ai.CoachPromptBuilder
import org.tcftrainer.app.ai.CoachRequest
import org.tcftrainer.app.ai.LocalTutorEngine
import org.tcftrainer.app.ai.LocalWhisperTranscriber
import org.tcftrainer.app.ai.Speaker
import org.tcftrainer.app.ai.SpeakingTask
import org.tcftrainer.app.ai.WritingTask
import org.tcftrainer.app.ai.validateCandidateMessage
import org.tcftrainer.app.audio.LocalFrenchSpeech
import org.tcftrainer.app.audio.LocalWavRecorder
import org.tcftrainer.app.exam.ExamProfile
import org.tcftrainer.app.content.WordCounter
import org.tcftrainer.app.model.ModelKind
import org.tcftrainer.app.model.ModelStore
import org.tcftrainer.app.util.runCatchingCancellable
import org.tcftrainer.app.ui.components.FriendlyCard
import org.tcftrainer.app.ui.components.SectionHeading
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CoachScreen(
    profile: ExamProfile,
    store: ModelStore,
    tutor: LocalTutorEngine,
    transcriber: LocalWhisperTranscriber,
    speech: LocalFrenchSpeech,
    onManageModels: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recorder = remember(context) { LocalWavRecorder(context, FileProvider.recordingDirectory(context)) }
    val messages = remember { mutableStateListOf<ChatMessage>() }
    val pageScrollState = rememberScrollState()

    // Keep the newest examiner/learner turn visible without nesting a lazy list in this page.
    LaunchedEffect(messages.size) {
        withFrameNanos { }
        pageScrollState.animateScrollTo(pageScrollState.maxValue)
    }

    var modelReady by remember { mutableStateOf(tutor.isLoaded) }
    val whisperReady = store.installed(ModelKind.WHISPER) != null
    var isBusy by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    val ttsAvailability by speech.availability.collectAsState()
    var autoSpeak by rememberSaveable { mutableStateOf(speech.availability.value == LocalFrenchSpeech.Availability.READY) }
    var modeName by rememberSaveable { mutableStateOf(CoachMode.EXAMINER.name) }
    var taskName by rememberSaveable { mutableStateOf(SpeakingTask.TASK_1.name) }
    var isWritingMode by rememberSaveable { mutableStateOf(false) }
    var input by rememberSaveable { mutableStateOf("") }
    var writingText by rememberSaveable { mutableStateOf("") }
    var writingTaskName by rememberSaveable { mutableStateOf(WritingTask.TASK_1.name) }
    var feedback by rememberSaveable { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }

    val mode = CoachMode.valueOf(modeName)
    val task = SpeakingTask.valueOf(taskName)
    val writingTask = WritingTask.valueOf(writingTaskName)

    DisposableEffect(recorder) {
        onDispose { recorder.close() }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            scope.launch {
                val startResult = withContext(Dispatchers.IO) { recorder.start() }
                startResult.onSuccess {
                    isRecording = true
                    status = "Je t'écoute… Appuie sur Arrêter quand tu as terminé."
                }.onFailure { error -> status = error.message ?: "Microphone indisponible." }
            }
        } else {
            status = "L'accès au microphone est nécessaire pour dicter une réponse. Tu peux aussi écrire au clavier."
        }
    }

    fun leaveCoach() {
        if (isRecording) {
            recorder.close()
            isRecording = false
        }
        scope.launch {
            isBusy = true
            status = "Fermeture des modèles locaux…"
            speech.stop()
            // Free several gigabytes of native working memory when the candidate leaves the coach.
            runCatchingCancellable { tutor.unload() }
            runCatchingCancellable { transcriber.unload() }
            isBusy = false
            onBack()
        }
    }

    fun loadChatModel() {
        val model = store.installed(ModelKind.CHAT)
        if (model == null) {
            status = "Importe d'abord un modèle GGUF depuis Profil → Modèles locaux."
            return
        }
        val activityManager = context.getSystemService(ActivityManager::class.java)
        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memoryInfo)
        val estimatedWorkingSetBytes = (model.file.length() * 1.25).toLong() + 512L * 1024L * 1024L
        // If Android does not expose ActivityManager, don't block a user from trying the model.
        val lowMemoryHint = activityManager != null && memoryInfo.availMem < estimatedWorkingSetBytes
        scope.launch {
            isBusy = true
            status = if (lowMemoryHint) {
                "La mémoire disponible paraît inférieure à l'estimation du modèle. Ferme les autres applications ; le chargement peut échouer sur cet appareil."
            } else {
                "Chargement du modèle sur cet appareil…"
            }
            runCatchingCancellable { tutor.load(model.file) }
                .onSuccess {
                    modelReady = true
                    status = if (lowMemoryHint) "Modèle chargé. Les performances peuvent être limitées sur cet appareil." else "Ton coach IA est prêt. Les échanges restent sur cet appareil."
                }
                .onFailure { error -> modelReady = false; status = error.message ?: "Le modèle n'a pas pu être chargé." }
            isBusy = false
        }
    }

    fun beginSpeakingTask() {
        if (!modelReady || isBusy) return
        messages.clear()
        val greetingPrompt = "Commence maintenant ${task.label.lowercase()}. Présente brièvement la consigne au candidat, puis pose ta première question. Ne réponds pas à sa place."
        scope.launch {
            isBusy = true
            status = "L'examinateur prépare la première question…"
            runCatchingCancellable {
                tutor.reply(
                    CoachPromptBuilder.systemPrompt(CoachMode.EXAMINER, task, profile.title),
                    greetingPrompt,
                    maxTokens = 180,
                )
            }.onSuccess { response ->
                appendBoundedMessage(messages, ChatMessage(System.nanoTime(), Speaker.COACH, response))
                if (autoSpeak) speech.speak(response)
                status = null
            }.onFailure { error -> status = error.message ?: "La conversation n'a pas pu démarrer." }
            isBusy = false
        }
    }

    fun sendCandidateMessage() {
        val candidateText = input.trim()
        val validation = validateCandidateMessage(candidateText)
        if (validation != null) {
            status = validation
            return
        }
        if (!modelReady || isBusy) return
        val oldHistory = messages.toList()
        appendBoundedMessage(messages, ChatMessage(System.nanoTime(), Speaker.CANDIDATE, candidateText))
        input = ""
        status = null
        scope.launch {
            isBusy = true
            runCatchingCancellable {
                tutor.reply(
                    CoachPromptBuilder.systemPrompt(mode, task, profile.title),
                    CoachPromptBuilder.conversationPrompt(
                        CoachRequest(
                            mode = mode,
                            task = task,
                            examTitle = profile.title,
                            conversation = oldHistory,
                            candidateText = candidateText,
                        ),
                    ),
                )
            }.onSuccess { response ->
                appendBoundedMessage(messages, ChatMessage(System.nanoTime(), Speaker.COACH, response))
                if (autoSpeak) speech.speak(response)
            }.onFailure { error ->
                status = error.message ?: "Le coach n'a pas pu répondre. Réessaie."
            }
            isBusy = false
        }
    }

    fun reviewWriting() {
        if (writingText.isBlank()) {
            status = "Ajoute ton texte avant de demander une correction."
            return
        }
        if (writingText.length > 6_000) {
            status = "Ton texte est trop long pour une seule analyse. Garde-le sous 6 000 caractères."
            return
        }
        if (!modelReady || isBusy) return
        scope.launch {
            isBusy = true
            feedback = ""
            status = "Le professeur analyse ton texte localement…"
            runCatchingCancellable {
                tutor.reply(
                    CoachPromptBuilder.systemPrompt(CoachMode.TEACHER, task, profile.title),
                    CoachPromptBuilder.writingReviewPrompt(
                        profile.title,
                        writingTask,
                        writingText,
                        WordCounter.count(writingText),
                    ),
                    maxTokens = 640,
                )
            }.onSuccess { response -> feedback = response; status = null }
                .onFailure { error -> status = error.message ?: "La correction a échoué." }
            isBusy = false
        }
    }

    fun startRecording() {
        if (!whisperReady) {
            status = "Importe d'abord le modèle Whisper multilingue dans Profil → Modèles locaux."
            return
        }
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            scope.launch {
                val result = withContext(Dispatchers.IO) { recorder.start() }
                result.onSuccess { isRecording = true; status = "Je t'écoute…" }
                    .onFailure { status = it.message ?: "Microphone indisponible." }
            }
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun stopAndTranscribe() {
        scope.launch {
            isBusy = true
            isRecording = false
            status = "Transcription française hors ligne…"
            val audioResult = recorder.stop()
            audioResult.onSuccess { audio ->
                val whisper = store.installed(ModelKind.WHISPER)
                if (whisper == null) {
                    audio.delete()
                    status = "Le modèle Whisper n'est plus installé."
                } else {
                    runCatchingCancellable { withContext(Dispatchers.IO) { transcriber.transcribe(audio, whisper.file) } }
                        .onSuccess { text ->
                            val transcript = text.trim()
                            if (transcript.isNotBlank()) {
                                input = listOf(input.trim(), transcript).filter { it.isNotBlank() }.joinToString(" ")
                            }
                            status = if (transcript.isBlank()) "Je n'ai pas reconnu de parole. Réessaie dans un endroit plus calme." else "Relis la transcription, corrige-la si nécessaire, puis envoie-la."
                        }.onFailure { error -> status = error.message ?: "La transcription a échoué." }
                    audio.delete()
                }
            }.onFailure { error -> status = error.message ?: "L'enregistrement n'a pas pu être finalisé." }
            isBusy = false
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().imePadding().verticalScroll(pageScrollState).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TextButton(onClick = ::leaveCoach, enabled = !isBusy) { Text("← Accueil") }
        SectionHeading("Ton coach IA", "Une conversation en français, un professeur patient et des corrections privées sur ton téléphone.")
        FriendlyCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("100 % sur ton appareil", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text("Le modèle est chargé depuis le stockage local. Aucun message ni enregistrement n'est envoyé sur Internet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        if (!modelReady) {
            FriendlyCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("Préparons ton coach", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        if (store.installed(ModelKind.CHAT) == null) "Il manque le modèle GGUF. Importe-le dans la gestion des modèles."
                        else "Ton modèle est installé. Son premier chargement peut prendre un peu de temps.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = ::loadChatModel, enabled = !isBusy && store.installed(ModelKind.CHAT) != null) { Text("Charger le coach") }
                        OutlinedButton(onClick = onManageModels) { Text("Gérer les modèles") }
                    }
                }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !isWritingMode, onClick = { isWritingMode = false }, label = { Text("🎙 Oral") })
                FilterChip(selected = isWritingMode, onClick = { isWritingMode = true }, label = { Text("✍️ Écrit") })
            }
            if (isWritingMode) {
                WritingReviewPanel(
                    text = writingText,
                    onTextChange = { writingText = it },
                    task = writingTask,
                    onTaskChange = { writingTaskName = it.name; feedback = "" },
                    feedback = feedback,
                    busy = isBusy,
                    onReview = ::reviewWriting,
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = mode == CoachMode.EXAMINER, onClick = { modeName = CoachMode.EXAMINER.name; messages.clear() }, label = { Text("Examinateur") })
                    FilterChip(selected = mode == CoachMode.TEACHER, onClick = { modeName = CoachMode.TEACHER.name; messages.clear() }, label = { Text("Professeur") })
                }
                if (mode == CoachMode.EXAMINER) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Choisis ta tâche", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        SpeakingTask.entries.forEach { option ->
                            FilterChip(
                                selected = task == option,
                                onClick = { taskName = option.name; messages.clear() },
                                label = { Text(option.label) },
                            )
                        }
                    }
                }
                ChatHistory(messages = messages)
                if (mode == CoachMode.EXAMINER && messages.isEmpty()) {
                    Button(onClick = ::beginSpeakingTask, enabled = !isBusy) { Text("Commencer la simulation") }
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it; status = null },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 5,
                    label = { Text("Ta réponse en français") },
                    placeholder = { Text("Écris ou dicte naturellement…") },
                    enabled = !isBusy && !isRecording,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (isRecording) {
                        Button(onClick = ::stopAndTranscribe, enabled = !isBusy) { Text("■ Arrêter et transcrire") }
                    } else {
                        OutlinedButton(onClick = ::startRecording, enabled = !isBusy && whisperReady) { Text("🎙 Dicter") }
                    }
                    Button(onClick = ::sendCandidateMessage, enabled = !isBusy && !isRecording && input.isNotBlank() && (messages.isNotEmpty() || mode == CoachMode.TEACHER)) { Text("Envoyer") }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(checked = autoSpeak, onCheckedChange = { autoSpeak = it }, enabled = ttsAvailability == LocalFrenchSpeech.Availability.READY)
                    Text(
                        when (ttsAvailability) {
                            LocalFrenchSpeech.Availability.READY -> "Lire les réponses avec la voix française locale"
                            LocalFrenchSpeech.Availability.CHECKING -> "Vérification de la voix française hors ligne…"
                            LocalFrenchSpeech.Availability.NO_LOCAL_FRENCH_VOICE -> "Aucune voix française hors ligne n'est installée. Tu peux en ajouter une dans les réglages de synthèse vocale Android."
                            LocalFrenchSpeech.Availability.ERROR -> "La synthèse vocale locale n'est pas disponible sur cet appareil. Les réponses restent affichées."
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (!whisperReady) {
                    TextButton(onClick = onManageModels) { Text("Installer la reconnaissance vocale pour dicter") }
                }
            }
        }
        if (isBusy) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CircularProgressIndicator()
            Text("Traitement sur ton appareil…", style = MaterialTheme.typography.bodySmall)
        }
        status?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }
        Text("Les retours de l'IA sont des conseils pédagogiques indicatifs, pas des notes officielles TCF.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ChatHistory(messages: List<ChatMessage>) {
    if (messages.isEmpty()) return
    // The page already owns vertical scrolling. A nested LazyColumn here would receive
    // unbounded height and can crash at runtime; the visible conversation is deliberately bounded.
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        messages.takeLast(MAX_VISIBLE_CHAT_MESSAGES).forEach { message ->
            val candidate = message.speaker == Speaker.CANDIDATE
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (candidate) Arrangement.End else Arrangement.Start,
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(0.88f),
                    colors = CardDefaults.cardColors(
                        containerColor = if (candidate) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surface,
                    ),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (candidate) "Toi" else "Coach",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(message.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

private const val MAX_VISIBLE_CHAT_MESSAGES = 18

private fun appendBoundedMessage(messages: MutableList<ChatMessage>, message: ChatMessage) {
    messages.add(message)
    if (messages.size > MAX_VISIBLE_CHAT_MESSAGES) {
        repeat(messages.size - MAX_VISIBLE_CHAT_MESSAGES) { messages.removeAt(0) }
    }
}

@Composable
private fun WritingReviewPanel(
    text: String,
    onTextChange: (String) -> Unit,
    task: WritingTask,
    onTaskChange: (WritingTask) -> Unit,
    feedback: String,
    busy: Boolean,
    onReview: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Choisis une tâche, puis rédige ton texte. Le professeur local repérera les erreurs, expliquera les corrections et proposera une version améliorée.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            WritingTask.entries.forEach { option ->
                FilterChip(
                    selected = task == option,
                    onClick = { onTaskChange(option) },
                    label = { Text("${option.label} · ${option.minWords}–${option.maxWords} mots") },
                )
            }
        }
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            modifier = Modifier.fillMaxWidth(),
            minLines = 8,
            maxLines = 14,
            label = { Text("Ma production écrite") },
            placeholder = { Text("Écris ton texte ici…") },
            enabled = !busy,
        )
        val wordCount = WordCounter.count(text)
        val wordRangeOk = wordCount in task.minWords..task.maxWords
        Text(
            "$wordCount / ${task.minWords}–${task.maxWords} mots" + if (wordCount == 0) "" else if (wordRangeOk) " · bonne longueur" else " · à ajuster",
            style = MaterialTheme.typography.labelSmall,
            color = if (wordRangeOk) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onReview, enabled = !busy && text.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Corriger avec le professeur IA") }
        if (feedback.isNotBlank()) {
            FriendlyCard {
                Text(feedback, modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

private object FileProvider {
    fun recordingDirectory(context: android.content.Context) = java.io.File(context.cacheDir, "voice-captures")
}
