package org.tcftrainer.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import org.tcftrainer.app.audio.LocalFrenchSpeech
import org.tcftrainer.app.ai.LocalTutorEngine
import org.tcftrainer.app.ai.LocalWhisperTranscriber
import org.tcftrainer.app.model.ModelStore
import org.tcftrainer.app.content.ExerciseCatalog
import org.tcftrainer.app.data.LearnerRepository
import org.tcftrainer.app.domain.LearnerData
import org.tcftrainer.app.domain.LearnerSettings
import org.tcftrainer.app.domain.StudyPlanEngine
import org.tcftrainer.app.exam.ExamProfileCatalog
import org.tcftrainer.app.exam.ExamSkill
import org.tcftrainer.app.exam.SectionMode
import org.tcftrainer.app.ui.screens.DashboardScreen
import org.tcftrainer.app.ui.screens.DiagnosticScreen
import org.tcftrainer.app.ui.screens.ExerciseScreen
import org.tcftrainer.app.ui.screens.OnboardingScreen
import org.tcftrainer.app.ui.screens.CoachScreen
import org.tcftrainer.app.ui.screens.ModelManagerScreen
import org.tcftrainer.app.ui.screens.MockExamScreen
import org.tcftrainer.app.ui.screens.ProgressScreen
import org.tcftrainer.app.ui.screens.SettingsScreen
import org.tcftrainer.app.ui.screens.StudyScreen
import org.tcftrainer.app.ui.theme.TcfTrainerTheme
import org.tcftrainer.app.ui.components.Pill

private enum class AppTab(val label: String, val emoji: String) {
    HOME("Accueil", "🏡"),
    STUDY("Exercices", "📚"),
    COACH("IA", "🗣️"),
    DIAGNOSTIC("Bilan", "🧭"),
    PROGRESS("Progrès", "📈"),
    PROFILE("Profil", "👤"),
}

@Composable
fun TcfTrainerApp(repository: LearnerRepository) {
    TcfTrainerTheme {
        TcfTrainerAppContent(repository)
    }
}

@Composable
private fun TcfTrainerAppContent(repository: LearnerRepository) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val learnerData by produceState<LearnerData?>(initialValue = null, key1 = repository) {
        repository.data.collect { value = it }
    }
    val speech = remember(context) { LocalFrenchSpeech(context) }
    val tutor = remember(context) { LocalTutorEngine() }
    val transcriber = remember(context) { LocalWhisperTranscriber(context) }
    val modelStore = remember(context) { ModelStore(context) }
    var showModelManager by rememberSaveable { mutableStateOf(false) }
    var showMockExams by rememberSaveable { mutableStateOf(false) }
    val speechAvailability by speech.availability.collectAsState()
    DisposableEffect(speech, tutor, transcriber) {
        onDispose {
            speech.close()
            tutor.close()
            transcriber.close()
        }
    }

    var selectedTabName by rememberSaveable { mutableStateOf(AppTab.HOME.name) }
    var activeExerciseId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingSettings by rememberSaveable { mutableStateOf(false) }
    val selectedTab = runCatching { AppTab.valueOf(selectedTabName) }.getOrDefault(AppTab.HOME)

    if (learnerData == null) {
        LoadingScreen()
        return
    }
    val data = learnerData ?: LearnerData()
    if (!data.settings.isConfigured || editingSettings) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                OnboardingScreen(
                    initialSettings = if (editingSettings) data.settings else null,
                    onCancel = if (editingSettings) ({ editingSettings = false }) else null,
                ) { settings ->
                    coroutineScope.launch {
                        repository.saveSettings(settings)
                        editingSettings = false
                        selectedTabName = AppTab.HOME.name
                    }
                }
            }
        }
        return
    }

    val profile = ExamProfileCatalog.findById(data.settings.examProfileId) ?: ExamProfileCatalog.all.first()
    val activeExercise = activeExerciseId?.let(ExerciseCatalog::findById)
    val isWide = LocalConfiguration.current.screenWidthDp >= 600

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppTopBar() },
        bottomBar = {
            if (!isWide && activeExercise == null && !showModelManager && !showMockExams && selectedTab != AppTab.DIAGNOSTIC && selectedTab != AppTab.COACH) {
                AppBottomNavigation(selectedTab) { selectedTabName = it.name }
            }
        },
    ) { contentPadding ->
        Row(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
            if (isWide && activeExercise == null && !showModelManager && !showMockExams && selectedTab != AppTab.DIAGNOSTIC && selectedTab != AppTab.COACH) {
                AppNavigationRail(selectedTab) { selectedTabName = it.name }
            }
            Box(
                modifier = Modifier.weight(1f).fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Box(
                    modifier = Modifier.widthIn(max = 900.dp).fillMaxWidth().fillMaxSize(),
                ) {
                    when {
                        showModelManager -> ModelManagerScreen(
                            store = modelStore,
                            onBack = { showModelManager = false },
                            onBeforeModelChange = {
                                tutor.unload()
                                transcriber.unload()
                            },
                        )

                        showMockExams -> MockExamScreen(
                            profile = profile,
                            includeOptionalModules = data.settings.includeOptionalModules,
                            initialCheckpoint = data.activeMockExam,
                            history = data.mockExamHistory,
                            store = modelStore,
                            tutor = tutor,
                            transcriber = transcriber,
                            speech = speech,
                            onManageModels = { showModelManager = true },
                            onSaveCheckpoint = { checkpoint ->
                                coroutineScope.launch { repository.saveMockExamCheckpoint(checkpoint) }
                            },
                            onSaveResult = { result ->
                                coroutineScope.launch { repository.saveMockExamResult(result) }
                            },
                            onBack = {
                                speech.stop()
                                showMockExams = false
                                selectedTabName = AppTab.HOME.name
                            },
                        )

                        activeExercise != null -> ExerciseScreen(
                            exercise = activeExercise,
                            initialDraft = data.writingDrafts[activeExercise.id].orEmpty(),
                            speechAvailability = speechAvailability,
                            onSpeak = { text -> speech.speak(text) },
                            onStopSpeech = speech::stop,
                            onDraftChanged = { draft ->
                                coroutineScope.launch {
                                    repository.saveWritingDraft(activeExercise.id, draft)
                                }
                            },
                            onQuizAnswered = { correct ->
                                coroutineScope.launch {
                                    repository.recordQuizAnswer(activeExercise.id, activeExercise.skill, correct)
                                }
                            },
                            onCompleted = {
                                speech.stop()
                                coroutineScope.launch {
                                    repository.completePracticeExercise(activeExercise.id)
                                }
                                activeExerciseId = null
                            },
                            onBack = { speech.stop(); activeExerciseId = null },
                        )

                        selectedTab == AppTab.HOME -> DashboardScreen(
                            data = data,
                            profile = profile,
                            activities = StudyPlanEngine.createDailyPlan(profile, data),
                            onOpenExercise = { activeExerciseId = it },
                            onOpenStudy = { selectedTabName = AppTab.STUDY.name },
                            onOpenDiagnostic = { selectedTabName = AppTab.DIAGNOSTIC.name },
                            onOpenCoach = { selectedTabName = AppTab.COACH.name },
                            onOpenMockExams = { showMockExams = true },
                        )

                        selectedTab == AppTab.STUDY -> StudyScreen(
                            data = data,
                            profile = profile,
                            onOpenExercise = { activeExerciseId = it },
                        )

                        selectedTab == AppTab.DIAGNOSTIC -> DiagnosticScreen(
                            profile = profile,
                            assessExpressiveSkills = listOf(ExamSkill.WRITING, ExamSkill.SPEAKING).all { skill ->
                                profile.sections.firstOrNull { it.skill == skill }?.let { section ->
                                    section.mode == SectionMode.REQUIRED || data.settings.includeOptionalModules
                                } == true
                            },
                            speechAvailability = speechAvailability,
                            onSpeak = { text -> speech.speak(text) },
                            onCompleted = { results ->
                                coroutineScope.launch { repository.saveDiagnostic(results) }
                            },
                            onBack = { speech.stop(); selectedTabName = AppTab.HOME.name },
                        )

                        selectedTab == AppTab.COACH -> CoachScreen(
                            profile = profile,
                            store = modelStore,
                            tutor = tutor,
                            transcriber = transcriber,
                            speech = speech,
                            onManageModels = { showModelManager = true },
                            onBack = { selectedTabName = AppTab.HOME.name },
                        )

                        selectedTab == AppTab.PROGRESS -> ProgressScreen(data, profile)

                        selectedTab == AppTab.PROFILE -> SettingsScreen(
                            data = data,
                            profile = profile,
                            onEditSettings = { editingSettings = true },
                            onManageModels = { showModelManager = true },
                            onReset = {
                                coroutineScope.launch {
                                    repository.clearAll()
                                    selectedTabName = AppTab.HOME.name
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppTopBar() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("🌿", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.width(9.dp))
            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Text("TCF Trainer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                Text("Ton coach de français", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.weight(1f))
            Pill("IA LOCALE", background = MaterialTheme.colorScheme.primaryContainer)
        }
    }
}

@Composable
private fun AppBottomNavigation(selected: AppTab, onSelect: (AppTab) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        AppTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = selected == tab,
                onClick = { onSelect(tab) },
                icon = { Text(tab.emoji) },
                label = { Text(tab.label) },
            )
        }
    }
}

@Composable
private fun AppNavigationRail(selected: AppTab, onSelect: (AppTab) -> Unit) {
    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
        AppTab.entries.forEach { tab ->
            NavigationRailItem(
                selected = selected == tab,
                onClick = { onSelect(tab) },
                icon = { Text(tab.emoji) },
                label = { Text(tab.label) },
            )
        }
    }
}

@Composable
private fun LoadingScreen() {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("🌿", style = MaterialTheme.typography.displayMedium)
            Text("Préparation de ton espace…", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}
