# Implementation plan — three deliveries

> **Version history:** The original V1/V2 checklists below record the constraints at those deliveries. V3.1 explicitly supersedes the earlier “no app INTERNET permission/no downloader” installation rule with a curated, user-initiated Hugging Face model-file downloader; all inference and learner-data processing remain offline. Current network policy is defined in `docs/V3_1_ACCEPTANCE.md` and `docs/AI_MODEL_CATALOG.md`.

**Product:** TCF Trainer for Android  
**Plan version:** 3.1  
**Baseline date:** 2026-12-03  
**Initial exam scope:** TCF Canada and TCF tout public only

## 1. Product goal

Build a completely free, offline-first Android French preparation app. It evaluates the learner, creates an explainable personalized programme and trains the candidate against the selected TCF profile. All candidate learning data stays on-device. AI inference, speech recognition and AI speaking/writing evaluation must be local when delivered; no paid API or server is allowed.

## 2. Scope and non-goals

The application initially supports exactly two exam profiles:

- `tcf-canada`
- `tcf-tout-public`

There is deliberately **no institution/programme acceptance catalogue**. Do not add admissions entities or fields for institution, programme, accepted exam, minimum admission score, exemption or external validity. Candidate goal and target CEFR level are personal learning preferences only.

Future TCF variants must implement the common exam-profile contract and register with `ExamProfileCatalog`. Shared diagnostic, planner, persistence and UI code must consume the profile contract rather than accumulating profile-specific branches.

## 3. Delivery summary

| Delivery | User-visible outcome | Exit condition |
|---|---|---|
| **V1 — Core learning** | Installable app, onboarding, two exam profiles, preliminary diagnostic, adaptive study planner, original practice exercises, local history | Android CI green; APK installed on phone/tablet; offline smoke test and acceptance checklist complete |
| **V2 — Local AI and voice** | On-device LLM tutor, offline ASR, local examiner conversations, spoken feedback and writing correction | End-to-end multi-turn speaking task and writing feedback demonstrated on target devices with network disabled; licences cleared |
| **V3 — Final preparation product** | Full timed mocks, richer content, calibrated skill evidence, readiness reporting, accessibility/performance/privacy hardening | Expert-reviewed feedback, release gates, supported-device matrix and signed production APK completed |

---

# Delivery V1 — Core learning

**Objective:** ship a helpful, stable offline learning loop before adding model-runtime complexity.

## V1.0 — Repository, build and CI

### Work
- Native Kotlin + Jetpack Compose Android application.
- Pinned AGP/Gradle/Kotlin/JDK/Compose/DataStore versions.
- GitHub Actions to run repository policy checks, JVM unit tests, Android Lint and debug APK build.
- Documented source/content policy and no-network rule.

### Acceptance criteria
- [ ] `scripts/verify_project.py` exits successfully on a clean runner.
- [ ] CI provisions JDK 17, Android SDK Platform 37.1 (`platforms;android-37.1`), Build Tools 36.0.0 and Gradle 9.9.3.
- [ ] `testDebugUnitTest`, `lintDebug` and `assembleDebug` all succeed.
- [ ] CI uploads the debug APK and test/lint reports.
- [ ] No API key, signing key, model download or personal data is required by CI.
- [ ] At the original V1 release stage, the merged Android manifest contains no `android.permission.INTERNET` (historical V1 condition; superseded by the explicitly scoped V3.1 model-download permission).
- [ ] All versions are pinned; no dynamic `+` dependencies are used.

## V1.1 — Exam-profile contract

### Work
- Define exam-neutral `ExamProfile`, `ExamSection`, `ExamSkill`, section mode and assessment format contracts.
- Register TCF Canada and TCF tout public only.
- Represent required/optional modules, durations, item/task counts and oral preparation time.
- Keep authoritative exam source URL and verification date with each profile.

### Acceptance criteria
- [ ] The registry contains exactly `tcf-canada` and `tcf-tout-public`.
- [ ] TCF Canada contains four required sections: listening 39/35 min; reading 39/60 min; writing 3 tasks/60 min; speaking 3 tasks/12 min with 2 min preparation.
- [ ] TCF Canada grammar/language-structure exercises are explicitly supplementary practice, never an official exam section or a diagnostic score component.
- [ ] TCF Canada required duration calculates to 167 minutes.
- [ ] TCF tout public contains required listening 29/25 min, language structures 18/15 min and reading 29/45 min.
- [ ] TCF tout public optional writing is 3 tasks/60 min; optional speaking is 3 tasks/12 min with 2 min preparation.
- [ ] TCF tout public required duration calculates to 85 minutes and optional duration to 72 minutes.
- [ ] Unknown profile IDs are rejected; they are not silently substituted.
- [ ] A future profile can be added through the provider/registry contract without rewriting the planner or UI.
- [ ] Unit tests cover IDs, sections, counts, modes, durations and official HTTPS references.

## V1.2 — Onboarding and candidate diagnostic

### Work
- Build French-first onboarding for citizenship, Québec education or personal French learning.
- Map the first two objectives to the two agreed exam profiles; personal objective can select either.
- Capture optional first name, personal target CEFR level, daily study minutes and TCF tout public optional-module preference.
- Build an original profile-aware diagnostic with separate skill evidence.
- Use self-assessment for writing/speaking in V1; use AI assessment in V2.

### Acceptance criteria
- [ ] Candidate completes onboarding without account, server or network.
- [ ] Citizenship objective selects TCF Canada; Québec education selects TCF tout public.
- [ ] Candidate can set target CEFR level and daily minutes (15–90 during setup).
- [ ] TCF Canada diagnostic contains 8 questions: 4 listening and 4 reading.
- [ ] TCF tout public diagnostic contains 12 questions: 4 listening, 4 language-structure and 4 reading questions, following the profile's declared section order.
- [ ] Writing and speaking are assessed separately using explicit A1–C2 self-description prompts.
- [ ] Candidate sees independent per-skill results, not one blended global level.
- [ ] Multiple-choice levels show limited/indicative confidence; self-assessed skills are labelled as such.
- [ ] Listening playback is offered only through a local Android French TTS voice that does not require network. A transcript fallback is available if no such voice exists.
- [ ] Diagnostic estimates are not represented as official TCF scores or certified CEFR assessments.
- [ ] Candidate setup and completed diagnostic results persist locally and survive app relaunch.

## V1.3 — Adaptive plan and practice catalogue

### Work
- Build a deterministic local study-plan engine.
- Prioritize the largest target-level gaps and low practice accuracy.
- Rotate remaining eligible skills across days so optional productive skills are not starved.
- Ship original listening, reading, language-structure, writing and speaking activities.
- Add local quiz checking, explanation, writing editor, word counter and guided speaking self-check.

### Acceptance criteria
- [ ] Daily plan derives eligible skills from required sections, selected optional modules and declared supplementary practice skills; supplementary practice is never presented as an exam section.
- [ ] Planned activity durations stay within the candidate's selected daily minute budget, with a maximum of 10 activities.
- [ ] The weakest diagnosed skill is first priority; low practice accuracy can increase priority.
- [ ] Remaining skills rotate by day; planner output is deterministic for the same date, profile and learner state.
- [ ] Every recommendation includes a short reason.
- [ ] Initial content contains 4 listening, 4 reading, 4 language-structure, 3 writing and 3 speaking activities.
- [ ] Quiz answers are checked locally and explanations appear after submission.
- [ ] Writing editor counts words, auto-saves local drafts and only allows task completion inside its configured word range.
- [ ] Speaking prompts include a duration target and practical self-review guidance.
- [ ] V1 does not claim to record or transcribe speech; recording/ASR and AI feedback are deferred to V2.
- [ ] Completion and practice accuracy update learner progress.

## V1.4 — Local persistence, offline policy and responsive UI

### Work
- Store learner settings, diagnostic evidence, exercise completion, per-skill attempts/accuracy and writing drafts in Preferences DataStore.
- Add a complete local erase/reset action.
- Build friendly Compose screens for compact phones and wide tablets.
- Use NavigationBar on phones and NavigationRail on wide layouts.
- Select only a device-installed French TTS voice marked as not requiring network.

### Acceptance criteria
- [ ] At the original V1 release stage, no app internet permission, network client, analytics SDK, advertising SDK, account service or cloud inference dependency existed. The V3.1 scoped model-download exception is documented separately.
- [ ] Candidate settings, scores, exercise completion and drafts persist after app restart.
- [ ] Settings can erase profile and all locally stored candidate learning data.
- [ ] If the device has no French offline TTS voice, the app explains the limitation and provides a transcript path.
- [ ] Main screens use adaptive phone/tablet navigation and do not depend on a fixed screen width.
- [ ] Writing screen resizes for the soft keyboard and retains the editor in view.
- [ ] Core content and feedback remain usable with airplane mode enabled.
- [ ] Manual compact-phone and tablet checks are recorded before a public V1 release.

### V1 release gate

V1 source is considered feature-complete when V1.1–V1.4 are implemented and the unit tests/static checks pass. V1 is **build-verified** only after GitHub Actions succeeds. V1 is **device-verified** only after the APK is installed and checked on a phone and a tablet, including an airplane-mode test. The checklist is in `docs/V1_ACCEPTANCE.md`.

---

# Delivery V2 — Fully local AI and voice tutor

**Objective:** add a working on-device French tutor and turn-based spoken examiner while preserving V1 learning workflows and the no-network app policy.

**Implementation status:** source implementation complete. The full Gradle/Android build and physical-device release gate remain pending CI and device verification.

## V2.0 — Runtime and model installation

### Implemented work
- Add pinned llama.cpp and whisper.cpp Android AAR dependencies behind small service adapters.
- At the V2 delivery stage, import GGUF and multilingual Whisper model files through Android Storage Access Framework; V3.1 later adds the explicitly user-initiated curated downloader.
- Copy imported files into app-private storage and validate filename/extension, size and basic format magic before atomically replacing an installed file.
- Restrict current native package to `arm64-v8a`; do not claim x86_64 emulator compatibility.
- Document exact model sources, quantization, licence, storage/RAM guidance and known dependency risks.

### Acceptance criteria
- [x] Model import is user initiated and no model weights are bundled in the APK.
- [x] Model files are copied into app-private storage.
- [x] A failed import does not replace a previously installed model.
- [x] The Whisper importer rejects English-only `.en` filenames and accepts named multilingual variants only.
- [x] Model removal/replacement unloads active native models first.
- [x] At the original V2 delivery, the manifest had no `INTERNET` permission; the current V3.1 delivery adds it only for curated user-initiated model downloads.
- [ ] Signed model manifests, SHA-256 verification and full model metadata validation are implemented (future hardening).
- [ ] Real device storage, RAM, load-time and thermal benchmarks are recorded.

## V2.1 — Local LLM examiner and teacher

### Implemented work
- Integrate the free llama.cpp Android AAR through `LocalTutorEngine`.
- Serialize model load/inference/unload and move native work off the UI thread.
- Bound context history, input size, context length, output token count and CPU threads.
- Build separate French examiner and teacher prompts.
- Strip Qwen `<think>` blocks before learner-visible output.

### Acceptance criteria
- [x] No external endpoint or paid inference API is used.
- [x] Examiner prompt explicitly prohibits hints, translation, sample answers and correction during the simulation.
- [x] Teacher prompt gives strengths, corrections, improved version and a next exercise.
- [x] Recent conversation history and newest candidate response are passed to the model with a bounded context.
- [x] Missing model/load/inference errors are communicated instead of fabricating a successful response.
- [x] Deterministic prompt tests cover role rules, history bound, thought stripping and input limits.
- [ ] Device benchmark records French accuracy, first response latency, tokens/second, peak RAM and thermal/battery impact.
- [ ] French teacher review validates the response quality before public score-related claims are considered.

## V2.2 — Offline speech capture and recognition

### Implemented work
- Request Android `RECORD_AUDIO` only after the candidate taps the dictation action; independently re-check permission inside the recorder immediately before `AudioRecord` construction and handle revocation races.
- Capture foreground push-to-talk at 16 kHz mono PCM16 and package the result as a temporary WAV.
- Integrate multilingual Whisper through `LocalWhisperTranscriber`, with model caching and explicit French language selection.
- Display the transcript in an editable input before it is submitted to the tutor.
- Delete temporary audio after transcription and cap recording at five minutes.

### Acceptance criteria
- [x] Microphone access is runtime permission-gated and the user can continue typing if permission is denied.
- [x] Speech recognition runs with the network disabled because the model is local.
- [x] Candidate can start and stop a recording using push-to-talk.
- [x] A candidate can review and edit the transcript before submitting it.
- [x] Silence, empty audio, missing model and recognition failure have a readable recovery path.
- [x] Temporary WAV is removed after transcription and the Whisper model is reused between turns.
- [ ] OEM/device-specific interruption, microphone routing, low storage and long-recording behaviour are tested on phones/tablets.
- [ ] French-Canadian speech accuracy benchmark is completed using consented/licensed audio.

## V2.3 — Offline spoken examiner output

### Implemented work
- Reuse Android `TextToSpeech` and select only a French voice for which `isNetworkConnectionRequired == false`.
- Add optional auto-speech playback for model responses while always keeping the text visible.
- Provide visible fallback when no qualifying offline French voice is installed.

### Acceptance criteria
- [x] The app does not download or bundle a TTS voice.
- [x] The selected voice is marked by Android as not requiring a network connection.
- [x] The candidate can disable automatic speech output.
- [x] Text remains readable when the local voice is unavailable.
- [x] Speech is stopped/released with app lifecycle.
- [ ] French-Canadian and France French voices are tested for intelligibility and accent suitability on supported devices.

## V2.4 — Interactive speaking coach

### Implemented work
- Add three task modes: interview, real-life interaction and opinion/argumentation.
- Add examiner/teacher mode switch, start-task prompt, multi-turn history, typed input and voice dictation.
- Display coach and candidate turns in a friendly chat interface with auto-scroll.

### Acceptance criteria
- [x] Candidate can start a multi-turn oral task and receive follow-up questions grounded in recent history.
- [x] The three task modes have different task-specific prompt instructions.
- [x] Examiner mode does not provide live correction or sample answers.
- [x] Candidate can use typing instead of microphone input.
- [x] All LLM response text remains visible even when offline TTS is unavailable.
- [ ] Official TCF section clocks, preparation countdowns, strict exam transitions and end-of-task marking are implemented (V3 timed mock engine).
- [ ] Conversation realism and level appropriateness are reviewed by French teachers and learners.

## V2.5 — AI writing feedback

### Implemented work
- Add a writing mode to the AI coach with local teacher feedback.
- Bound input to 6,000 characters and output size to a defined token budget.
- Ask the teacher to preserve candidate intent and distinguish actual errors from stylistic alternatives.

### Acceptance criteria
- [x] Writing feedback runs through the local LLM.
- [x] Feedback includes strengths, exact corrections, improved version and next practice step.
- [x] Candidate is told feedback is indicative learning guidance, not an official TCF result.
- [x] Long input is rejected with a helpful message rather than silently truncated.
- [x] TCF writing task selection, word range and app-side word count are integrated into the local AI writing-review prompt.
- [ ] Review quality is measured against a teacher-scored test set across A2–C1.

## V2.6 — CI, documentation and release verification

### Implemented work
- Extend static repository checks to require local inference, audio, model manager and scoped-network permission contracts.
- Add prompt and model file validator unit tests.
- Document model setup, offline data flow, dependency licenses and V2 acceptance status.

### Acceptance criteria
- [x] Unit tests cover V1 domain/profile behaviour plus V2 prompt and file-format contracts.
- [x] At the original V2 delivery, static verification rejected `INTERNET`; V3.1 replaces the blanket rule with a narrow source-level transport and merged-APK permission allowlist. Both local AI adapters remain present.
- [x] CI workflow runs tests, Android Lint and debug APK assembly and uploads artifacts.
- [ ] GitHub Actions build is green with the actual AAR artifacts.
- [ ] Phone and tablet installation and airplane-mode end-to-end test are recorded.
- [ ] Performance, licence and native-wrapper maintenance review is signed off.

### V2 release gate

V2 source is implemented but is not called build-verified yet. The gate is complete only when CI builds the APK and a physical arm64 Android device demonstrates this end-to-end sequence in airplane mode: load the imported local GGUF model → start one of the three oral tasks → record a French response → transcribe with local Whisper → edit/submit transcript → generate a local examiner response → optionally speak that response with a French system voice marked offline. A separate writing sample must receive local teacher feedback. V1 exercises must continue to work when AI models are absent.

The selected free native AARs are CPU/NEON and `arm64-v8a` only. Their documented free APIs are file-based/non-streaming. The project intentionally does not claim full-duplex conversation, partial live transcription, VAD, GPU acceleration or emulator-native ABI support in V2.

---

# Delivery V3 — Final preparation product

**Objective:** deliver full profile-aware timed mock exams, transparent scoring/readiness evidence, durable local results and a release-hardened repository. V3 completes the three-delivery product architecture; it does not claim a signed production release until external CI and device gates pass.

## V3 feature phase — Timed mock examination engine

### Implemented
- Deterministic mock plans for TCF Canada and TCF tout public, using the shared profile definitions and original local practice content.
- Required TCF Canada sections; required TCF tout public listening/language-structures/reading, with writing and speaking selectable as optional modules.
- Official section-level durations and item/task counts.
- Section countdown deadlines persisted as epoch timestamps; resume reconciliation, negative-clock/rollback detection and expired-section normalization.
- In-section question navigation, answer editing, review flags, per-section submit confirmation and a checkpointed result.
- Listening TTS playback evidence is recorded only for the active item and cannot be replayed after it has been played in exam mode.
- Process-death recovery, versioned checkpoint/result codecs and backwards decoding for earlier local formats.

### Acceptance criteria
- [x] TCF Canada mock has listening 39/35 min, reading 39/60 min, writing 3 tasks/60 min and speaking 3 tasks/12 min (167 min total).
- [x] TCF tout public required-only mock has listening 29/25 min, language structures 18/15 min and reading 29/45 min (85 min total); its optional writing/speaking add 72 min.
- [x] The original question bank contains enough unique, validated items for each objective section; each QCM item has four options, a valid answer key and a nonblank stimulus.
- [x] Question selection is deterministic for a saved seed and varies across different seeds.
- [x] A candidate can navigate within the active section, revisit answers and flag/unflag items; future-section items cannot be opened early.
- [x] Answer changes and audio evidence are rejected after the section deadline or after completion.
- [x] A late timer tick or app process restart cannot grant extra time; saved deadlines are reconciled on resume and expired sections are normalized.
- [x] Device-clock rollback is detected. Forward wall-clock changes can cause an early expiry; the app does not claim a tamper-proof monotonic clock across process death/reboot.
- [x] Checkpoints reject another profile, unsupported content version, invalid future-section state, oversized answers/payloads and inflated deadlines.
- [x] Checkpoints/results are bounded, locally encoded and decoded with backwards compatibility for earlier record versions.
- [x] Section submission requires confirmation and explains unanswered items, flagged items and the fact that time is not carried forward.
- [ ] Android UI/instrumented tests exercise the complete mock flow on real device configurations.

## V3.2 — Scoring, review and readiness evidence

### Implemented
- Per-skill correct/total/raw-percentage scoring for objective questions.
- Deterministic writing word counts against configured task ranges.
- Local retention of written responses, oral transcripts and their task prompts in mock results.
- Post-exam local teacher feedback prompts with explicit boundaries: oral transcript feedback does not assess pronunciation, accent, intonation or prosody.
- A conservative readiness indicator based on multiple recent independent results, per-skill evidence, expressive-task completion and listening-playback evidence.
- Duplicate run-ID handling and profile isolation in the result history.

### Acceptance criteria
- [x] Results present raw practice accuracy only; no conversion to TCF scaled scores, NCLC or certified CEFR is performed.
- [x] Written responses are checked against the relevant profile/task word range.
- [x] Candidate productions and corresponding prompts are retained for revision in a bounded local history (maximum 10 results).
- [x] Local teacher feedback requests specific strengths, justified corrections and a next exercise, and clearly describes limitations.
- [x] Readiness uses up to three distinct recent mock results for the selected profile and chooses the latest record for duplicate run IDs.
- [x] Default consistency gate requires three mocks, an average of at least 80% on required objective skills, at least 70% on each individual run, complete listening evidence and completed/in-range expressive tasks when those modules are selected.
- [x] Readiness is labelled practice evidence only and never claims a pass, official score or certified language level.
- [ ] Writing/speaking feedback is calibrated against a qualified-teacher review set before any predictive-accuracy claim is made.

## V3.3 — Build, CI and security hardening

### Implemented
- Audit and repair of V2 compile defects and mock question-bank validation defect.
- Checkpoint and input bounds, active-item/time checks, process-death recovery and result-history safeguards.
- Pinned Android/Gradle/Kotlin/Compose/native AI dependencies without dynamic versions.
- Unix/macOS and Windows checksum-verifying Gradle bootstrap launchers. The launchers are intentionally self-bootstrapping scripts rather than the standard Gradle Wrapper JAR; the first run downloads the pinned Gradle distribution and verifies its SHA-256 before execution.
- At the original V3 checkpoint, CI rejected the INTERNET permission. V3.1 supersedes that rule with an exact allowlist for `RECORD_AUDIO`, `INTERNET` and `ACCESS_NETWORK_STATE`, with transport confined to user-initiated curated model downloads.
- CI uploads debug/unsigned-release APKs and test/lint reports.

### Acceptance criteria
- [x] `scripts/verify_project.py` enforces the exact two-profile scope, absence of admission catalogue fields/network SDKs, dependency pins, source contracts and metadata consistency.
- [x] `./gradlew` and `gradlew.bat` bootstrap Gradle 9.9.3 and verify the published SHA-256 before executing the build.
- [x] CI invokes `clean testDebugUnitTest lintDebug lintRelease assembleDebug assembleRelease`; current V3.1 CI checks both APK manifests for exactly the three approved permissions and rejects any additional permission.
- [x] 77 platform-independent Kotlin/JUnit test methods pass in the available host harness; 3 coroutine-helper tests remain in the Gradle test suite but were not executable in the host harness because the required coroutine runtime is absent.
- [x] The synthetic Gradle bootstrap fixture passes the valid-checksum install path and rejects a deliberately incorrect checksum.
- [ ] The first full GitHub Actions Android build/lint run is green and linked in `docs/PROGRESS.md`.
- [ ] A release APK is signed using a user-owned signing key outside the public repository.

## V3.4 — Device and release acceptance (external gates)

The source package is complete, but these release gates require Android SDK/Gradle access and physical devices. They must not be marked complete based on host-side static tests.

- [ ] Install and run on an arm64 Android phone and tablet, API 26 or later.
- [ ] Complete TCF Canada and TCF tout public required-only/all-module mock modes in airplane mode.
- [ ] Test section deadline persistence across backgrounding, process death and device-clock changes.
- [ ] Test microphone denial, no installed offline French TTS voice, Whisper transcription and local LLM feedback.
- [ ] Measure model RAM, load time, inference latency, thermal behaviour, battery use and French-Canadian ASR quality on target devices.
- [ ] Test TalkBack, 200% font scaling, landscape tablet and split-screen.
- [ ] Review licenses for native AARs, LLM/ASR weights, Android TTS voice dependencies and bundled content.
- [ ] Attach CI run, APK hashes, device matrix, accessibility evidence and signed release record.

## Global definition of done

A feature is done only when its behaviour is reachable, error/empty/permission/offline states are handled, deterministic logic has tests, critical UI journeys have instrumented/device evidence, accessibility and adaptive layouts are checked, and documentation/progress are updated. The app remains free and local-first: no account backend, advertising, analytics or cloud inference. The only app networking path is explicit, pinned model-file download.

## CI policy

Every pull request and main-branch push must run repository verification, unit tests, Android Lint and APK assembly. V3.1 checks both debug and unsigned-release APK manifests for exactly the microphone permission plus the two approved model-download networking permissions. Instrumented UI/device tests and signed release remain explicit external gates until the workflow and hardware evidence exist.


# Delivery V3.1 — system insets and curated model acquisition

**Objective:** correct edge-to-edge layout on modern Android and make supported local models easier to install without changing the local-inference/privacy model. The prior manual document-picker import remains available.

## V3.1.1 — Safe-area layout

- Enable Android edge-to-edge from `MainActivity`.
- Apply `WindowInsets.safeDrawing` to custom top bars, loading and onboarding/settings entry screens. Do not hardcode status-bar heights or stack duplicate system-bar padding.
- Verify cutouts, gesture/three-button navigation, landscape and tablet layouts on devices.

## V3.1.2 — Curated Hugging Face models

- Add a compile-time catalogue containing Qwen3 1.7B GGUF Q4_K_M and multilingual Whisper Tiny/Base/Small only.
- Pin repository commit IDs, exact filenames, approximate sizes, licence identifiers and SHA-256 hashes.
- Allow HTTPS downloads only when the candidate taps the model action; use unmetered connections by default and ask before using a metered connection.
- Stream to app-private `noBackupFilesDir/models` staging files, support HTTP Range resume and cancellation, enforce model size/free-space bounds, and verify SHA-256 plus file magic before atomic promotion.
- Preserve the existing Android SAF import path and the old installed model when a download/verification/promotion fails.
- Do not add background work, arbitrary Hugging Face search, accounts, tokens, telemetry, uploads or remote inference.

## V3.1 acceptance

- Static policy checker allows only `RECORD_AUDIO`, `INTERNET` and `ACCESS_NETWORK_STATE`, and confines network client code to `ModelDownloader` plus the fixed catalogue.
- Unit tests validate catalogue size, immutable revisions, file names, hash metadata and local SHA-256 calculation.
- GitHub Actions runs unit tests, debug/release Lint and debug/unsigned-release APK assembly, then verifies merged APK permissions.
- Physical-device tests must still establish safe-area appearance, resumable downloads, metered-network confirmation, checksum rejection, model installation and airplane-mode inference. See `docs/V3_1_ACCEPTANCE.md`.
