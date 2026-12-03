package org.tcftrainer.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.tcftrainer.app.ai.LocalTutorEngine
import org.tcftrainer.app.ai.LocalWhisperTranscriber
import org.tcftrainer.app.ai.SpeakingTask
import org.tcftrainer.app.ai.WritingTask
import org.tcftrainer.app.audio.LocalFrenchSpeech
import org.tcftrainer.app.audio.LocalWavRecorder
import org.tcftrainer.app.content.WordCounter
import org.tcftrainer.app.exam.ExamProfile
import org.tcftrainer.app.exam.ExamSkill
import org.tcftrainer.app.mock.MockExamCheckpoint
import org.tcftrainer.app.mock.MockExamFeedbackBuilder
import org.tcftrainer.app.mock.MockExamItem
import org.tcftrainer.app.mock.MockExamPersistenceCodec
import org.tcftrainer.app.mock.MockExamPlan
import org.tcftrainer.app.mock.MockExamPlanBuilder
import org.tcftrainer.app.mock.MockExamReadinessEngine
import org.tcftrainer.app.mock.MockExamResult
import org.tcftrainer.app.mock.MockExamRunner
import org.tcftrainer.app.mock.MockExamScorer
import org.tcftrainer.app.mock.MockExamStatus
import org.tcftrainer.app.model.ModelKind
import org.tcftrainer.app.model.ModelStore

@Composable
fun MockExamScreen(
    profile: ExamProfile,
    includeOptionalModules: Boolean,
    initialCheckpoint: MockExamCheckpoint?,
    history: List<MockExamResult>,
    store: ModelStore,
    tutor: LocalTutorEngine,
    transcriber: LocalWhisperTranscriber,
    speech: LocalFrenchSpeech,
    onManageModels: () -> Unit,
    onSaveCheckpoint: (MockExamCheckpoint?) -> Unit,
    onSaveResult: (MockExamResult) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recorder = remember(context) {
        LocalWavRecorder(context, java.io.File(context.cacheDir, "mock-exam-recordings"))
    }
    // A saved run is offered on the home screen first; it is never resumed unexpectedly.
    var serializedCheckpoint by rememberSaveable { mutableStateOf<String?>(null) }
    var resultSerialized by rememberSaveable { mutableStateOf<String?>(null) }
    var nowEpochMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var isTranscribing by remember { mutableStateOf(false) }
    var fallbackAudioItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var showAbandonDialog by rememberSaveable { mutableStateOf(false) }
    var showSubmitSectionDialog by rememberSaveable { mutableStateOf(false) }
    val speechAvailability by speech.availability.collectAsState()
    val whisperModel = remember(store) { store.installed(ModelKind.WHISPER) }
    val chatModel = remember(store) { store.installed(ModelKind.CHAT) }
    var isAnalyzingProductions by rememberSaveable { mutableStateOf(false) }
    var analysisError by rememberSaveable { mutableStateOf<String?>(null) }
    val checkpoint = MockExamPersistenceCodec.decodeCheckpoint(serializedCheckpoint)
    val plan = remember(profile.id, checkpoint?.seed, checkpoint?.includesOptionalModules, includeOptionalModules) {
        MockExamPlanBuilder.build(
            profile = profile,
            includeOptionalModules = checkpoint?.includesOptionalModules ?: includeOptionalModules,
            seed = checkpoint?.seed ?: 0L,
        )
    }
    val latestCheckpoint by rememberUpdatedState(checkpoint)

    DisposableEffect(recorder) {
        onDispose { recorder.close() }
    }

    fun persist(next: MockExamCheckpoint) {
        serializedCheckpoint = MockExamPersistenceCodec.encodeCheckpoint(next)
        if (next.status == MockExamStatus.IN_PROGRESS) onSaveCheckpoint(next)
    }

    fun finish(next: MockExamCheckpoint) {
        val result = MockExamScorer.result(plan, next)
        resultSerialized = MockExamPersistenceCodec.encodeResult(result)
        serializedCheckpoint = null
        onSaveResult(result) // Repository saves the result and clears the active checkpoint atomically.
    }

    fun advance(current: MockExamCheckpoint, at: Long = System.currentTimeMillis()) {
        val normalized = MockExamRunner.normalizeAfterResume(plan, current, at)
        if (normalized.status == MockExamStatus.COMPLETED) {
            finish(normalized)
        } else if (normalized != current) {
            // The section expired before the UI timer ticked; move forward, but do not also skip
            // the first question of the next section because of the late tap.
            persist(normalized)
        } else {
            val next = MockExamRunner.advance(plan, current, at)
            if (next.status == MockExamStatus.COMPLETED) finish(next) else persist(next)
        }
    }

    fun updateAnswer(itemId: String, answer: String) {
        val current = MockExamPersistenceCodec.decodeCheckpoint(serializedCheckpoint) ?: return
        if (current.status != MockExamStatus.IN_PROGRESS) return
        runCatching { MockExamRunner.saveAnswer(plan, current, itemId, answer, System.currentTimeMillis()) }
            .onSuccess(::persist)
            .onFailure { statusText = it.message ?: "Impossible d'enregistrer cette réponse." }
    }

    fun navigateToItem(itemId: String) {
        val current = MockExamPersistenceCodec.decodeCheckpoint(serializedCheckpoint) ?: return
        speech.stop()
        runCatching { MockExamRunner.navigateToItem(plan, current, itemId, System.currentTimeMillis()) }
            .onSuccess {
                fallbackAudioItemId = null
                statusText = null
                persist(it)
            }
            .onFailure { statusText = it.message ?: "Impossible d'ouvrir cette question." }
    }

    fun toggleCurrentFlag() {
        val current = MockExamPersistenceCodec.decodeCheckpoint(serializedCheckpoint) ?: return
        val activeId = plan.sections.getOrNull(current.sectionIndex)?.items?.getOrNull(current.itemIndex)?.id ?: return
        val nextFlag = activeId !in current.flaggedItemIds
        runCatching { MockExamRunner.setFlagged(plan, current, activeId, nextFlag, System.currentTimeMillis()) }
            .onSuccess { statusText = if (nextFlag) "Question marquée pour révision." else "Repère retiré."; persist(it) }
            .onFailure { statusText = it.message ?: "Impossible de modifier ce repère." }
    }

    LaunchedEffect(checkpoint?.runId, checkpoint?.sectionDeadlineEpochMillis) {
        while (true) {
            val current = latestCheckpoint ?: break
            if (current.status != MockExamStatus.IN_PROGRESS) break
            val tick = System.currentTimeMillis()
            nowEpochMillis = tick
            val normalized = runCatching {
                MockExamRunner.normalizeAfterResume(plan, current, tick)
            }.getOrElse {
                statusText = "La simulation enregistrée est invalide. Tu peux la quitter et en recommencer une."
                break
            }
            if (normalized != current) {
                if (normalized.status == MockExamStatus.COMPLETED) finish(normalized) else persist(normalized)
                if (normalized.status == MockExamStatus.COMPLETED) break
            }
            delay(1_000)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            scope.launch {
                val startResult = withContext(Dispatchers.IO) { recorder.start() }
                startResult.onSuccess {
                    isRecording = true
                    statusText = "Enregistrement en cours. Parle naturellement, puis arrête pour transcrire."
                }.onFailure { statusText = it.message ?: "Le microphone n'a pas pu démarrer." }
            }
        } else {
            statusText = "Le microphone est refusé. Tu peux saisir ta réponse au clavier."
        }
    }

    fun startRecording() {
        if (whisperModel == null) {
            statusText = "Installe un modèle Whisper multilingue dans Profil → Modèles locaux, ou saisis ta réponse."
            return
        }
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            scope.launch {
                val startResult = withContext(Dispatchers.IO) { recorder.start() }
                startResult.onSuccess { isRecording = true; statusText = "Je t'écoute…" }
                    .onFailure { statusText = it.message ?: "Le microphone n'a pas pu démarrer." }
            }
        } else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    fun stopAndTranscribe(itemId: String) {
        if (!isRecording || isTranscribing || whisperModel == null) return
        scope.launch {
            isTranscribing = true
            statusText = "Transcription française hors ligne…"
            val transcription = runCatching {
                val audio = withContext(Dispatchers.IO) { recorder.stop().getOrThrow() }
                try {
                    transcriber.transcribe(audio, whisperModel.file)
                } finally {
                    audio.delete()
                }
            }
            transcription.onSuccess { text ->
                if (text.isBlank()) statusText = "Aucune parole reconnue. Essaie de nouveau ou saisis ta réponse."
                else {
                    updateAnswer(itemId, text)
                    statusText = "Transcription ajoutée. Relis-la avant de continuer."
                }
            }.onFailure { error -> statusText = error.message ?: "La transcription a échoué." }
            isRecording = false
            isTranscribing = false
        }
    }

    val restoredResult = MockExamPersistenceCodec.decodeResult(resultSerialized)
    if (restoredResult != null) {
        MockExamResultScreen(
            profile = profile,
            result = restoredResult,
            history = history + restoredResult,
            includeOptionalModules = restoredResult.includesOptionalModules,
            analysisAvailable = chatModel != null,
            isAnalyzing = isAnalyzingProductions,
            analysisError = analysisError,
            onManageModels = onManageModels,
            onAnalyze = {
                if (!isAnalyzingProductions) {
                    scope.launch {
                        isAnalyzingProductions = true
                        analysisError = null
                        try {
                            val model = chatModel ?: error("Installe un modèle de conversation dans Profil → Modèles locaux.")
                            tutor.load(model.file)
                            val feedback = tutor.reply(
                                systemPrompt = MockExamFeedbackBuilder.SYSTEM_PROMPT,
                                prompt = MockExamFeedbackBuilder.userPrompt(restoredResult, profile.title),
                                maxTokens = 768,
                            )
                            val updated = restoredResult.copy(teacherFeedback = feedback.take(8_000))
                            resultSerialized = MockExamPersistenceCodec.encodeResult(updated)
                            onSaveResult(updated)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Throwable) {
                            analysisError = error.message ?: "L'analyse locale n'a pas abouti."
                        } finally {
                            isAnalyzingProductions = false
                        }
                    }
                }
            },
            onBack = { resultSerialized = null; onBack() },
        )
        return
    }

    if (checkpoint == null) {
        MockExamHomeScreen(
            profile = profile,
            plan = plan,
            activeCheckpoint = initialCheckpoint,
            history = history,
            speechAvailability = speechAvailability,
            statusMessage = statusText,
            onOpenResult = { savedResult ->
                resultSerialized = MockExamPersistenceCodec.encodeResult(savedResult)
            },
            onStart = {
                val seed = System.currentTimeMillis()
                val newPlan = MockExamPlanBuilder.build(profile, includeOptionalModules, seed)
                val newCheckpoint = MockExamRunner.start(newPlan, seed)
                resultSerialized = null
                serializedCheckpoint = MockExamPersistenceCodec.encodeCheckpoint(newCheckpoint)
                onSaveCheckpoint(newCheckpoint)
                statusText = null
            },
            onResume = {
                val restored = initialCheckpoint ?: return@MockExamHomeScreen
                runCatching {
                    val restoredPlan = MockExamPlanBuilder.build(profile, restored.includesOptionalModules, restored.seed)
                    MockExamRunner.normalizeAfterResume(restoredPlan, restored, System.currentTimeMillis())
                }.onSuccess { normalized ->
                    if (normalized.status == MockExamStatus.COMPLETED) {
                        val restoredPlan = MockExamPlanBuilder.build(profile, restored.includesOptionalModules, restored.seed)
                        val result = MockExamScorer.result(restoredPlan, normalized)
                        resultSerialized = MockExamPersistenceCodec.encodeResult(result)
                        onSaveResult(result)
                        serializedCheckpoint = null
                    } else {
                        serializedCheckpoint = MockExamPersistenceCodec.encodeCheckpoint(normalized)
                        onSaveCheckpoint(normalized)
                    }
                }.onFailure { error ->
                    statusText = error.message ?: "La simulation enregistrée ne peut pas être reprise."
                    serializedCheckpoint = null
                    onSaveCheckpoint(null)
                }
            },
            onBack = onBack,
        )
        return
    }

    val currentSection = plan.sections.getOrNull(checkpoint.sectionIndex)
    val currentItem = currentSection?.items?.getOrNull(checkpoint.itemIndex)
    if (currentSection == null || currentItem == null) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Simulation impossible à reprendre", style = MaterialTheme.typography.titleLarge)
            Text("Le point de reprise ne correspond plus au format de cet examen.")
            Button(onClick = { serializedCheckpoint = null; onSaveCheckpoint(null) }) { Text("Réinitialiser la simulation") }
        }
        return
    }

    if (showAbandonDialog) {
        AlertDialog(
            onDismissRequest = { showAbandonDialog = false },
            title = { Text("Quitter la simulation ?") },
            text = { Text("Ta progression actuelle sera conservée. Tu pourras reprendre plus tard, mais le chronomètre continuera de s'écouler.") },
            confirmButton = {
                TextButton(onClick = { showAbandonDialog = false; onBack() }) { Text("Continuer plus tard") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAbandonDialog = false
                    serializedCheckpoint = null
                    onSaveCheckpoint(null)
                    onBack()
                }) { Text("Abandonner") }
            },
        )
    }

    if (showSubmitSectionDialog) {
        val unansweredCount = currentSection.items.count { item -> checkpoint.answers[item.id].isNullOrBlank() }
        val flaggedCount = currentSection.items.count { item -> item.id in checkpoint.flaggedItemIds }
        val isFinalSection = checkpoint.sectionIndex == plan.sections.lastIndex
        AlertDialog(
            onDismissRequest = { showSubmitSectionDialog = false },
            title = { Text(if (isFinalSection) "Terminer l'examen ?" else "Soumettre cette épreuve ?") },
            text = {
                Text(buildString {
                    append("$unansweredCount réponse(s) non renseignée(s). ")
                    append("$flaggedCount question(s) marquée(s) pour révision. ")
                    append("Après validation, tu ne pourras plus revenir à cette épreuve. Le temps restant ne sera pas transféré.")
                })
            },
            confirmButton = {
                TextButton(onClick = {
                    showSubmitSectionDialog = false
                    speech.stop()
                    advance(checkpoint)
                }) { Text(if (isFinalSection) "Terminer l'examen" else "Soumettre l'épreuve") }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitSectionDialog = false }) { Text("Continuer la révision") }
            },
        )
    }

    val itemAnswer = checkpoint.answers[currentItem.id].orEmpty()
    val sectionProgress = (checkpoint.itemIndex + 1).toFloat() / currentSection.items.size.toFloat()
    val remainingMillis = MockExamRunner.remainingMillis(checkpoint, nowEpochMillis)
    val minutes = remainingMillis / 60_000
    val seconds = (remainingMillis % 60_000) / 1_000

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("⏱️", style = MaterialTheme.typography.headlineMedium)
            Column(Modifier.weight(1f)) {
                Text("Simulation en cours", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(currentSection.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { showAbandonDialog = true }) { Text("Quitter") }
        }
        Card(colors = CardDefaults.cardColors(containerColor = if (remainingMillis < 5 * 60_000) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Temps restant", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("%02d:%02d".format(minutes, seconds), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                }
                androidx.compose.material3.LinearProgressIndicator(progress = { sectionProgress }, modifier = Modifier.fillMaxWidth())
                Text("Étape ${checkpoint.itemIndex + 1} sur ${currentSection.items.size} · ${currentSection.title}", style = MaterialTheme.typography.labelMedium)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Navigation des questions", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                "${currentSection.items.count { !checkpoint.answers[it.id].isNullOrBlank() }} réponse(s) · ${currentSection.items.count { it.id in checkpoint.flaggedItemIds }} à revoir",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                currentSection.items.forEachIndexed { index, item ->
                    val label = buildString {
                        append(index + 1)
                        if (item.id in checkpoint.flaggedItemIds) append(" ⚑")
                        if (!checkpoint.answers[item.id].isNullOrBlank()) append(" ✓")
                    }
                    FilterChip(
                        selected = index == checkpoint.itemIndex,
                        onClick = { if (!isRecording && !isTranscribing) navigateToItem(item.id) },
                        enabled = !isRecording && !isTranscribing,
                        label = { Text(label) },
                    )
                }
            }
        }

        when (currentItem) {
            is MockExamItem.Question -> {
                QuestionCard(
                    item = currentItem,
                    answer = itemAnswer,
                    isAudioPlayed = currentItem.id in checkpoint.audioPlayedItemIds,
                    showAudioTextFallback = fallbackAudioItemId == currentItem.id,
                    onPlayAudio = {
                        val started = speech.speak(currentItem.question.stimulus)
                        if (started) {
                            runCatching {
                                MockExamRunner.markAudioPlayed(plan, checkpoint, currentItem.id, System.currentTimeMillis())
                            }.onSuccess { updated ->
                                persist(updated)
                                fallbackAudioItemId = null
                            }.onFailure { error ->
                                statusText = error.message ?: "Le temps de cette épreuve est écoulé."
                            }
                        } else {
                            fallbackAudioItemId = currentItem.id
                            statusText = "Aucune voix française hors ligne disponible. Le texte est affiché comme solution de remplacement et ne compte pas comme écoute audio."
                        }
                    },
                    onAnswer = { updateAnswer(currentItem.id, it) },
                )
            }
            is MockExamItem.Writing -> WritingTaskCard(
                item = currentItem,
                text = itemAnswer,
                onTextChange = { updateAnswer(currentItem.id, it) },
            )
            is MockExamItem.Speaking -> SpeakingTaskCard(
                item = currentItem,
                text = itemAnswer,
                isRecording = isRecording,
                isTranscribing = isTranscribing,
                canTranscribe = whisperModel != null,
                onTextChange = { updateAnswer(currentItem.id, it) },
                onRecord = ::startRecording,
                onStopAndTranscribe = { stopAndTranscribe(currentItem.id) },
                onPlayPrompt = { speech.speak(currentItem.prompt) },
                onManageModels = onManageModels,
            )
        }

        statusText?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { showAbandonDialog = true },
                modifier = Modifier.weight(1f),
                enabled = !isRecording && !isTranscribing,
            ) { Text("Quitter") }
            OutlinedButton(
                onClick = { toggleCurrentFlag() },
                modifier = Modifier.weight(1f),
                enabled = !isRecording && !isTranscribing,
            ) { Text(if (currentItem.id in checkpoint.flaggedItemIds) "⚑ Repère retiré" else "⚑ À revoir") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    if (checkpoint.itemIndex > 0) navigateToItem(currentSection.items[checkpoint.itemIndex - 1].id)
                },
                modifier = Modifier.weight(1f),
                enabled = checkpoint.itemIndex > 0 && !isRecording && !isTranscribing,
            ) { Text("← Précédent") }
            Button(
                onClick = {
                    if (checkpoint.itemIndex == currentSection.items.lastIndex) showSubmitSectionDialog = true
                    else advance(checkpoint)
                },
                modifier = Modifier.weight(1f),
                enabled = !isRecording && !isTranscribing,
            ) {
                Text(if (checkpoint.itemIndex == currentSection.items.lastIndex) {
                    if (checkpoint.sectionIndex == plan.sections.lastIndex) "Terminer l'examen" else "Soumettre l'épreuve"
                } else "Suivant →")
            }
        }
        Text(
            "Les réponses QCM sont corrigées automatiquement. Les textes et transcriptions sont conservés pour ta révision, mais ne reçoivent pas de note officielle.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MockExamHomeScreen(
    profile: ExamProfile,
    plan: MockExamPlan,
    activeCheckpoint: MockExamCheckpoint?,
    history: List<MockExamResult>,
    speechAvailability: LocalFrenchSpeech.Availability,
    statusMessage: String?,
    onOpenResult: (MockExamResult) -> Unit,
    onStart: () -> Unit,
    onResume: () -> Unit,
    onBack: () -> Unit,
) {
    val readiness = MockExamReadinessEngine.evaluate(profile, history, includeOptionalModules = plan.includesOptionalModules)
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TextButton(onClick = onBack) { Text("← Retour") }
        Text("Examens blancs", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
        Text("Entraîne-toi avec les durées et le nombre de questions du profil choisi. Les exercices et audios sont originaux, pas des contenus officiels du TCF. Le chronomètre continue si tu quittes l'application.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        statusMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(profile.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${plan.sections.size} épreuves · ${plan.totalQuestionCount} questions QCM · ${plan.totalDurationSeconds / 60} minutes", style = MaterialTheme.typography.bodyMedium)
                plan.sections.forEach { section ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("• ${section.title}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        Text("${section.items.size} éléments · ${section.durationSeconds / 60} min", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Avant de commencer", fontWeight = FontWeight.Bold)
                Text("Les questions sont originales et conçues pour l'entraînement. L'écoute utilise une voix française hors ligne installée sur ton appareil, pas les enregistrements officiels du TCF.", style = MaterialTheme.typography.bodySmall)
                Text(
                    when (speechAvailability) {
                        LocalFrenchSpeech.Availability.READY -> "✓ Une voix française hors ligne est disponible."
                        LocalFrenchSpeech.Availability.CHECKING -> "Vérification de la voix française hors ligne…"
                        LocalFrenchSpeech.Availability.NO_LOCAL_FRENCH_VOICE -> "⚠ Aucune voix française hors ligne détectée. Les questions d'écoute s'afficheront en texte et ne compteront pas comme preuve d'écoute audio."
                        LocalFrenchSpeech.Availability.ERROR -> "⚠ La voix hors ligne n'est pas disponible. Vérifie les réglages de synthèse vocale Android."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Régularité", fontWeight = FontWeight.Bold)
                Text("${readiness.completedMockCount}/3 simulations complètes", style = MaterialTheme.typography.titleMedium)
                Text(readiness.note, style = MaterialTheme.typography.bodySmall)
                Text("Aucun pourcentage de cette application n'est une conversion de score TCF.", style = MaterialTheme.typography.labelSmall)
            }
        }
        if (activeCheckpoint?.status == MockExamStatus.IN_PROGRESS) {
            Button(onClick = onResume, modifier = Modifier.fillMaxWidth()) { Text("Reprendre ma simulation") }
        } else {
            Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) { Text("Commencer l'examen blanc") }
        }
        if (history.isNotEmpty()) {
            Text("Historique récent", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            history.filter { it.profileId == profile.id }.take(5).forEachIndexed { index, result ->
                Card(
                    onClick = { onOpenResult(result) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Simulation ${index + 1}", fontWeight = FontWeight.SemiBold)
                            Text("${result.correctAnswers}/${result.totalQuestions} réponses justes · ${result.durationSeconds / 60} min", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(result.overallAccuracyPercent?.let { "$it %" } ?: "—", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuestionCard(
    item: MockExamItem.Question,
    answer: String,
    isAudioPlayed: Boolean,
    showAudioTextFallback: Boolean,
    onPlayAudio: () -> Unit,
    onAnswer: (String) -> Unit,
) {
    val question = item.question
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(question.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(question.levelLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            if (item.skill == ExamSkill.LISTENING) {
                Text("Écoute le message, puis choisis la bonne réponse. Une seule écoute est recommandée.", style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = onPlayAudio, enabled = !isAudioPlayed, modifier = Modifier.fillMaxWidth()) {
                    Text(if (isAudioPlayed) "Audio déjà écouté" else "▶ Écouter le message")
                }
                if (showAudioTextFallback) {
                    HorizontalDivider()
                    Text("Version texte de remplacement", fontWeight = FontWeight.SemiBold)
                    Text(question.stimulus, style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                Text(question.stimulus, style = MaterialTheme.typography.bodyLarge)
            }
            Text(question.question, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            question.options.forEach { option ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    RadioButton(selected = answer == option.id, onClick = { onAnswer(option.id) })
                    Text(option.text, modifier = Modifier.padding(vertical = 4.dp))
                }
            }
        }
    }
}

@Composable
private fun WritingTaskCard(item: MockExamItem.Writing, text: String, onTextChange: (String) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(item.task.label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("${item.task.minWords} à ${item.task.maxWords} mots", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(item.prompt, style = MaterialTheme.typography.bodyLarge)
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                modifier = Modifier.fillMaxWidth(),
                minLines = 8,
                maxLines = 18,
                label = { Text("Ta production écrite") },
                placeholder = { Text("Rédige ton texte ici…") },
            )
            val count = WordCounter.count(text)
            Text("$count mots · objectif : ${item.task.minWords}–${item.task.maxWords}", color = if (count in item.task.minWords..item.task.maxWords) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun SpeakingTaskCard(
    item: MockExamItem.Speaking,
    text: String,
    isRecording: Boolean,
    isTranscribing: Boolean,
    canTranscribe: Boolean,
    onTextChange: (String) -> Unit,
    onRecord: () -> Unit,
    onStopAndTranscribe: () -> Unit,
    onPlayPrompt: () -> Unit,
    onManageModels: () -> Unit,
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(item.task.label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            val timing = if (item.task.preparationSeconds > 0) {
                "Préparation : ${item.task.preparationSeconds / 60} min · Échange : ${item.task.responseSeconds / 60} min ${item.task.responseSeconds % 60} s"
            } else {
                "Temps indicatif : ${item.task.responseSeconds / 60} min ${item.task.responseSeconds % 60} s"
            }
            Text(timing, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(item.prompt, style = MaterialTheme.typography.bodyLarge)
            OutlinedButton(onClick = onPlayPrompt, modifier = Modifier.fillMaxWidth()) { Text("▶ Écouter la consigne") }
            if (canTranscribe) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (isRecording) Button(onClick = onStopAndTranscribe, modifier = Modifier.weight(1f)) { Text("■ Arrêter et transcrire") }
                    else OutlinedButton(onClick = onRecord, enabled = !isTranscribing, modifier = Modifier.weight(1f)) { Text("🎙 Enregistrer ma réponse") }
                    if (isTranscribing) CircularProgressIndicator()
                }
            } else {
                Text("Whisper n'est pas installé. Tu peux saisir une transcription ou installer un modèle local.", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onManageModels) { Text("Gérer les modèles locaux") }
            }
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                modifier = Modifier.fillMaxWidth(),
                minLines = 5,
                maxLines = 12,
                label = { Text("Transcription de ta réponse (modifiable)") },
                placeholder = { Text("Transcris ou saisis ce que tu as dit…") },
                enabled = !isRecording && !isTranscribing,
            )
            Text("La transcription sert à conserver ta réponse. Elle ne mesure pas à elle seule la prononciation ni la fluidité.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MockExamResultScreen(
    profile: ExamProfile,
    result: MockExamResult,
    history: List<MockExamResult>,
    includeOptionalModules: Boolean,
    analysisAvailable: Boolean,
    isAnalyzing: Boolean,
    analysisError: String?,
    onManageModels: () -> Unit,
    onAnalyze: () -> Unit,
    onBack: () -> Unit,
) {
    val readiness = MockExamReadinessEngine.evaluate(profile, history, includeOptionalModules = includeOptionalModules)
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Simulation terminée 🎉", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
        Text(profile.title, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Résultat QCM", fontWeight = FontWeight.Bold)
                Text("${result.correctAnswers} / ${result.totalQuestions}", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold)
                Text(result.overallAccuracyPercent?.let { "$it % de réponses justes" } ?: "Aucune question QCM corrigée", style = MaterialTheme.typography.bodyMedium)
                Text("Durée : ${result.durationSeconds / 60} min", style = MaterialTheme.typography.labelMedium)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Résultats par compétence", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                result.skillScores.forEach { (skill, score) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(skillLabel(skill), modifier = Modifier.weight(1f))
                        Text("${score.correct}/${score.total} · ${score.percent}%", fontWeight = FontWeight.Bold)
                    }
                }
                HorizontalDivider()
                Text("Écrit : ${result.completedWritingTasks}/3 tâches terminées", fontWeight = FontWeight.SemiBold)
                result.wordCounts.forEach { (id, count) ->
                    Text("${id.substringAfterLast('-').replace('-', ' ')} : $count mots", style = MaterialTheme.typography.bodySmall)
                }
                Text("Oral : ${result.completedSpeakingTasks}/3 réponses fournies", fontWeight = FontWeight.SemiBold)
                Text("Audio d'écoute joué : ${result.listeningAudioPlayedCount}/${result.listeningQuestionCount} questions", style = MaterialTheme.typography.bodySmall)
            }
        }
        if (result.expressiveResponses.isNotEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Tes productions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    result.expressiveResponses.toSortedMap().forEach { (id, answer) ->
                        Text(if (id.startsWith("writing-")) "✍ ${id.substringAfterLast('-').replace('_', ' ')} · écrit" else "🎙 ${id.substringAfterLast('-').replace('_', ' ')} · transcription", fontWeight = FontWeight.SemiBold)
                        Text(answer, style = MaterialTheme.typography.bodySmall)
                        HorizontalDivider()
                    }
                    Text("Analyse pédagogique locale", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    when {
                        !result.teacherFeedback.isNullOrBlank() -> Text(result.teacherFeedback, style = MaterialTheme.typography.bodyMedium)
                        !analysisAvailable -> {
                            Text("Installe un modèle de conversation local pour obtenir un retour détaillé sur tes productions.", style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(onClick = onManageModels, modifier = Modifier.fillMaxWidth()) { Text("Gérer les modèles locaux") }
                        }
                        else -> Button(onClick = onAnalyze, enabled = !isAnalyzing, modifier = Modifier.fillMaxWidth()) {
                            if (isAnalyzing) CircularProgressIndicator() else Text("Analyser mes productions avec l'IA locale")
                        }
                    }
                    analysisError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    Text("L'analyse orale porte sur la transcription uniquement. Elle ne mesure pas la prononciation, l'accent ou l'intonation.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Indicateur de préparation", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("${readiness.completedMockCount}/3 simulations complètes", fontWeight = FontWeight.Bold)
                Text(readiness.note, style = MaterialTheme.typography.bodySmall)
                Text("Important : ces résultats sont des mesures d'entraînement. Ils ne sont ni une note TCF, ni une conversion CECRL, ni une garantie de réussite. Les productions écrites et orales nécessitent une évaluation pédagogique distincte.", style = MaterialTheme.typography.labelSmall)
            }
        }
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Terminer") }
    }
}

private fun skillLabel(skill: ExamSkill): String = when (skill) {
    ExamSkill.LISTENING -> "Compréhension orale"
    ExamSkill.READING -> "Compréhension écrite"
    ExamSkill.LANGUAGE_STRUCTURES -> "Structures de la langue"
    ExamSkill.WRITING -> "Expression écrite"
    ExamSkill.SPEAKING -> "Expression orale"
}
