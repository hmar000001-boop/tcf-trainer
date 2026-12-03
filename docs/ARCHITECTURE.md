# Architecture — V3 implementation

## Principles

- Offline-first; Android manifest must never request `android.permission.INTERNET`.
- Domain logic is pure Kotlin wherever practical and independent of Compose.
- Exam formats are data supplied through `ExamProfileProvider` and `ExamProfileCatalog`.
- The only initial exam profiles are TCF Canada and TCF tout public. There is no institution/programme acceptance model.
- Candidate AI, audio and model files stay on the device; model files are imported through Android Storage Access Framework.
- Deterministic rules (exam section format, word counts, diagnostics and study-plan ordering) do not depend on generative AI.
- Native model runtimes are hidden behind small adapters so they can be replaced without rewriting the UI or learning engines.

## Source layout

```text
org.tcftrainer.app
  audio/
    LocalFrenchSpeech.kt              Installed French Android TTS voice, local-only
    LocalWavRecorder.kt               Foreground 16 kHz mono PCM16 -> temporary WAV
  ai/
    CoachDomain.kt                     Examiner/teacher prompts and bounded chat domain
    LocalTutorEngine.kt                llama.cpp GGUF load/inference/release adapter
    LocalWhisperTranscriber.kt         Cached Whisper model and French file transcription
  util/
    CoroutineResults.kt                Suspend result helper that preserves cancellation
  mock/                               Timed mock engine, scoring, readiness, feedback and codecs
  model/
    ModelKind.kt                       Two local model slots and accepted file names
    ModelFileValidator.kt               Basic file extension/size/magic validation
    ModelStore.kt                       SAF import, app-private storage, replace/remove
  content/                              Original activities and word-count helpers
  data/                                 Learner repository and Preferences DataStore adapter
  domain/                               CEFR estimates, diagnostics and adaptive planner
  exam/                                 Exam-neutral profile contract and two profiles
  ui/
    TcfTrainerApp.kt                    App shell and app-scoped local audio/AI services
    screens/                            Friendly onboarding, dashboard, coach, model manager,
                                        diagnostic, writing/reading/listening and progress screens
    theme/                              Material 3 design system
```

The repository remains one Android Gradle module. Package boundaries make native and platform dependencies easy to locate without adding module overhead before it is justified. The coach uses one vertically scrolling page with bounded chat history and automatic scrolling to the latest turn; it avoids a nested `LazyColumn` inside a scroll container.

## Exam profile contract

`ExamProfile` describes an exam version; `ExamSection` describes a test skill/module. It includes stable IDs, required/optional modules, durations, question/task counts and source metadata. Supplementary practice skills are explicitly separated from official sections (for example, TCF Canada grammar reinforcement). The contract does not include institution, programme, external acceptance, admission score, exemption or external result-validity fields.

## V1 learning data flow

1. Candidate selects one of two exam profiles, a personal CEFR goal and daily study time.
2. `PreferencesLearnerRepository` persists settings and learner state locally.
3. `ExerciseCatalog`, `DiagnosticEngine` and `StudyPlanEngine` create original profile-aware practice and recommendations.
4. Candidate progress and writing drafts are saved in Preferences DataStore.

## V2 AI and audio data flow

1. Candidate downloads optional model files outside the app and selects them through Android's document picker.
2. `ModelStore.prepare()` performs interrupted-import recovery on `Dispatchers.IO` before the model manager enables controls. `ModelStore` copies the selected file into `noBackupFilesDir/models`, validates filename/extension, minimum/maximum size and basic file signature, then replaces the installed model while retaining an extension-preserving backup. Startup recovery restores a valid backup if an import was interrupted.
3. `LocalTutorEngine` loads a GGUF model via llama.cpp. Model generation runs on `Dispatchers.IO` and is serialized with a coroutine `Mutex`; native resources are unloaded when the candidate leaves the coach or changes a model.
4. `CoachPromptBuilder` constructs a role-specific system prompt. Examiner mode prohibits teaching hints and corrections; teacher mode explains writing/speaking issues.
5. Candidate can type or record a response. `LocalWavRecorder` uses `AudioRecord` to capture 16 kHz mono PCM16 and writes a temporary WAV file in app cache.
6. `LocalWhisperTranscriber` loads and reuses a multilingual Whisper model, setting recognition language to French. The recognized transcript is displayed for user correction before it enters the conversation prompt.
7. The candidate's WAV file is deleted after transcription. Transcript and conversation state currently remain in the active screen only.
8. Model response text is shown in the chat and optionally read through `LocalFrenchSpeech` if an installed Android French voice reports that network access is not required.

## Native service lifecycle

- `LocalTutorEngine` owns one native LLM model handle, serializes load/inference/unload and bounds context size, threads and output tokens.
- `LocalWhisperTranscriber` owns one Whisper model handle, serializes transcription and reuses the loaded model across turns.
- Both services live at app composition scope and are unloaded before model replacement/removal.
- Native model work and filesystem recovery are moved away from the Compose main thread.
- `runCatchingCancellable` is used for suspend UI operations so cancellation is rethrown rather than presented as an ordinary failure.
- Leaving the coach releases native model memory; recorder disposal schedules file cleanup off the UI thread.
- UI state is not treated as a persistent learning record. V2 conversation messages and writing-feedback results are not currently stored in DataStore.

## Local model contract

Two model slots exist: `CHAT` (`.gguf`) and `WHISPER` (`.bin`). The supported initial model candidates and setup instructions are documented in `MODEL_SETUP.md` and `AI_MODEL_CATALOG.md`. Model validation is intentionally format-level only (extension, size bounds and a four-byte magic prefix); it does not cryptographically authenticate files or inspect all tensor metadata. This remains a known limitation: users should import model files from the documented upstream sources and verify model provenance independently.

## Speech output contract

`LocalFrenchSpeech` uses Android `TextToSpeech`. It selects a French voice only when `Voice.isNetworkConnectionRequired == false`. No voice model is bundled. The candidate can disable auto-speech and all text remains available when a local voice is missing.

## V3 mock-exam data flow

1. `MockExamPlanFactory` creates a deterministic plan for one of the two registered TCF profiles and a saved seed.
2. The question bank supplies original local practice items. It validates IDs, answer keys, options, stimuli and counts before a plan is used.
3. `MockExamRunner` is the sole domain authority for starting/resuming, answering, navigating within the active section, flagging, recording listening playback, advancing sections and completion. It rejects future-section edits and late answers.
4. Checkpoints preserve profile, plan, active section/item, epoch deadline, responses, listening evidence and review flags. Versioned codecs migrate older checkpoint/result formats.
5. The scorer reports raw practice accuracy by objective skill and retains bounded written/oral productions with their prompts. It does not calculate a TCF scaled score, NCLC or certified CEFR result.
6. `MockExamReadiness` summarizes consistency across recent independent results. The UI labels the result as practice evidence, never a pass guarantee.
7. Post-exam teacher feedback is generated locally from bounded task/transcript evidence. Oral transcript feedback does not assess audio pronunciation or prosody.

Mock task deadlines use an epoch timestamp so they can survive process death. The engine detects a clock rollback before the mock start; a forward device-clock change may expire an exam early. A trusted tamper-proof clock is not claimed.

## CI and build contract

GitHub Actions checks repository policy, runs unit tests, debug/release Android Lint, builds debug and unsigned release APKs, inspects both merged manifests for absence of `android.permission.INTERNET` and uploads reports/artifacts. `./gradlew` and `gradlew.bat` self-bootstrap the pinned Gradle distribution and verify the official SHA-256 before use; they are not the standard Gradle Wrapper JAR. The free native llama.cpp/Whisper AARs currently package `arm64-v8a` only, so x86_64 emulator support is not claimed. The full Android build remains unverified until a green CI run is attached to progress documentation.
