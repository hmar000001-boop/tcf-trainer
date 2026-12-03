# Project progress

**Delivery:** V3.1 — Safe-area layout and curated local-model acquisition  
**Last updated:** 2026-12-03  
**Current state:** V1/V2/V3 features are preserved and V3.1 adds safe-area layout plus a curated Hugging Face download path. Static/source checks are being completed; GitHub Android build and physical-device acceptance remain release gates.

## Delivery status

| Delivery | Status | Detail |
|---|---|---|
| V1 — Core learning foundation | **Implemented; Android verification pending** | Friendly Compose app, two exam profiles, diagnostic, adaptive planner, original practice exercises, local preferences and responsive phone/tablet shell. |
| V2 — Local AI and voice tutor | **Implemented; Android/device gate pending** | Local GGUF LLM, multilingual Whisper, push-to-talk recording, examiner/teacher modes, speaking conversation, writing review and local model management. |
| V3 — Final preparation product | **Implemented; CI/device/release gate pending** | Timed profile-driven mocks, answer navigation, review flags, section submission confirmation, local result history, conservative readiness indicator and Gradle bootstrap. |

## V3.1 implementation status

- Added edge-to-edge configuration and safeDrawing insets for the custom application top bar, onboarding/settings and loading screens. No fixed status-bar-height constants are used.
- Added a four-entry curated Hugging Face catalogue: Qwen3 1.7B Q4_K_M plus multilingual Whisper Tiny/Base/Small. Every entry uses a full immutable repository commit and a published SHA-256.
- Added a resumable HTTPS downloader that streams directly into private model staging files, uses HTTP Range, manually validates every HTTPS redirect against Hugging Face-owned host suffixes (maximum five hops), rejects URL credentials/nonstandard ports, enforces model size/free-space limits and reports progress/cancellation. Transfers are started only by explicit user action; metered connections require confirmation.
- Added SHA-256 verification and same-directory atomic promotion before replacing an installed model. A failed download/checksum/promotion preserves the previous valid model. Manual SAF import remains available and unchanged in product behaviour.
- Added `INTERNET` and `ACCESS_NETWORK_STATE` permissions solely for the download workflow; no cloud inference, analytics, login, arbitrary repository search, model upload or learner-data transfer was added.
- Added curated catalogue, download-redirect policy and SHA-256 unit tests; updated CI policy to assert the exact approved merged-APK permissions rather than blanket absence of Internet.
- Foreground-only limitation: keep the model manager open during transfer. If Android stops the process, the next attempt resumes from the retained private partial file; no background network service is installed.
- Host Kotlin compilation and smoke tests for the catalogue/download-policy classes passed. Full Android Gradle/Lint/assemble and physical-device download/edge-to-edge tests have not yet been run for V3.1 in this environment; GitHub Actions and device evidence remain required.

## V3 implemented

- [x] TCF Canada mock plan: listening 39/35 min, reading 39/60 min, writing 3 tasks/60 min and speaking 3 tasks/12 min; 167 minutes total.
- [x] TCF tout public required plan: listening 29/25 min, language structures 18/15 min and reading 29/45 min; 76 QCM and 85 minutes total.
- [x] TCF tout public all-module plan adds writing 3 tasks/60 min and speaking 3 tasks/12 min; 157 minutes total.
- [x] Original question bank validation, visible nonblank stimuli, four choices, valid answer IDs, unique question IDs and enough items for each supported profile.
- [x] Deterministic question selection from a mock seed.
- [x] Timed section execution with epoch deadlines, resume normalization and device-clock rollback detection.
- [x] Candidate can navigate among items within the active section, back and forward, without losing saved answers.
- [x] Candidate can flag/unflag the active item for review; flags are visible in the horizontal item navigator and persisted.
- [x] Section submission requires explicit confirmation and displays unanswered/flagged counts. Submitted sections cannot be reopened.
- [x] No time extension through delayed UI ticks or background/process interruption; section remainder is not transferred to the next section.
- [x] Only the active item can be edited or receive listening-playback evidence; expired sections reject edits.
- [x] Listening uses only an installed French TTS voice marked as not requiring network. Text fallback is disclosed and is not counted as audio-playback evidence.
- [x] Local result history retains raw per-skill QCM accuracy, candidate writing/oral responses, prompts, word counts, listening evidence and local teacher feedback; capped at ten results.
- [x] Readiness requires three recent mock runs and consistent evidence; it is not an official TCF/NCLC/CEFR conversion or pass prediction.
- [x] Local teacher feedback analyses writing and oral transcripts; the prompt forbids claims about pronunciation, accent or intonation where only text is available.
- [x] Versioned checkpoint format V3 persists review flags and decodes V1/V2 checkpoints; result codec decodes V1/V2 history.
- [x] Persistence decoder rejects malformed, unknown or oversized records; checkpoint validation rejects oversized answers, future-section content and impossible completion metadata.
- [x] Fix process-expiry completion metadata so a mock expiring in the background still lands on a valid final item and can be scored.
- [x] Add regression coverage for within-section navigation, flags, section boundaries, timeout/resume, score aggregation, readiness, persistence migration and payload limits.
- [x] Add checksum-verified Gradle 9.9.3 launchers for Unix/macOS and Windows; no binary wrapper JAR is committed.
- [x] CI uses the launcher, runs unit tests/lint/debug+release APK assembly, checks merged APKs for exactly the approved permissions, and uploads APK/report artifacts.

## V2 implemented

- [x] Local llama.cpp GGUF model integration with bounded context/output and serialized native access.
- [x] Multilingual Whisper ASR integration with reusable model cache.
- [x] User-imported models stored in app-private files; import validation and interrupted-replacement recovery.
- [x] Offline French text-to-speech selection through Android's installed French voice when it reports no network requirement.
- [x] Separate Examiner and Teacher prompt roles, three oral practice patterns, bounded conversation context and writing feedback.
- [x] Push-to-talk WAV capture, transcription review/edit, microphone denial fallback and cleanup.

## V1 implemented

- [x] French-first onboarding, two exam profiles, candidate goal, target CEFR level and available time.
- [x] Per-skill diagnostic with indicative confidence and optional self-assessment of productive skills.
- [x] Weak-skill-first daily plan, spaced practice foundation and 18 original practice activities.
- [x] Locally persisted settings, diagnostic evidence, exercise completion and writing drafts.
- [x] Responsive phone/tablet Jetpack Compose UI with no login or ads. V3.1 adds an approved Internet permission for explicit curated model downloads only; all learning and inference remain offline.

## V3.1 verification performed in this environment

- [x] `python3 scripts/verify_project.py` passes repository policy, manifest/resources, version pins, exact two-profile scope, local AI source contracts, mock engine contracts, launcher checksum and CI policy checks.
- [x] `bash -n gradlew scripts/build-local.sh` passes shell syntax validation.
- [x] `gradlew` bootstrap was smoke-tested with a synthetic local Gradle distribution fixture and a stubbed checksum tool, exercising successful installation, cached reuse, deliberate checksum rejection, and lock cleanup. This validates launcher control flow only; it does not verify or execute the official Gradle binary.
- [x] Platform-independent Kotlin domain, exam, content, coach-prompt, mock-exam, persistence and model-validator sources compile with the available Kotlin compiler.
- [x] The V3.0 host harness previously passed 77 platform-independent test methods. For V3.1, the catalogue, download-policy and model-file-validator sources compiled with the host Kotlin compiler and **18 focused model tests passed** in a local JUnit-compatible harness.
- [ ] The complete current suite (91 discovered test methods), coroutine-wrapper tests, Android Lint and APK assembly still require the real Gradle/GitHub Actions run; the host has no Android SDK or full Gradle distribution.
- [x] V3.1 source archive is generated from the source tree, its integrity is checked, the embedded SHA-256 file manifest is regenerated, and the archive is checked for accidental model binaries, APKs or signing keys.
- [ ] `./gradlew clean testDebugUnitTest lintDebug lintRelease assembleDebug assembleRelease` passes on GitHub Actions with the pinned Android SDK/dependencies.
- [ ] Debug and unsigned release APK install and run on an arm64 Android phone and tablet.
- [ ] Airplane-mode test validates all core learning, local LLM, Whisper ASR, Android offline French TTS, mock exams and local feedback.
- [ ] Accessibility checks with TalkBack, 200% text scaling, landscape tablet and split-screen are recorded.
- [ ] Measure LLM load time, inference latency, RAM peak, Whisper quality for French Canadian accents, thermal behaviour and battery consumption on supported device tiers.
- [ ] Review all third-party native AAR and model/voice licences before public distribution.
- [ ] Production signing and reproducible release from a tagged commit are configured securely.

## Build and release limitations

This authoring environment has no Android SDK, no installed Gradle and cannot resolve remote build dependencies. The Gradle bootstrap launcher was tested using a synthetic distribution fixture, not the official distribution itself. Therefore no successful Android Gradle build, APK installation or physical-device test is claimed. The first GitHub Actions run is the authoritative Android build gate. Record its run URL, commit, result, APK artifact and device-test evidence here.

Current native inference artifacts target **arm64-v8a only**. x86_64 emulator support is not claimed. TCF tout public optional writing and speaking modules are currently selected as a pair, not independently. AI feedback and readiness remain indicative practice guidance, not official TCF scoring.

## Progress log

### 2026-12-03 — V3.1 safe-area and curated model acquisition

- Implemented edge-to-edge rendering and `WindowInsets.safeDrawing` for the custom top bar (top and horizontal safe areas), first-run/settings onboarding and loading screens. The top-bar status label now describes the persistent capability (`IA LOCALE`) rather than implying the device is disconnected while the candidate downloads a model.
- Added four curated, public Hugging Face model entries: Qwen3 1.7B Q4_K_M and multilingual Whisper Tiny/Base/Small. Each file is pinned to an immutable 40-character commit and a SHA-256 checksum; no arbitrary repository browser or user-supplied URL is exposed.
- Added a user-initiated HTTPS downloader that streams to private `noBackupFilesDir/models` staging files, checks free space and model size, supports cancellation and HTTP Range resume, and reports transfer progress. Cancellation disconnects an in-flight socket so a stalled read does not hold the staging file open. Downloads are kept in the foreground model-manager screen; a retained partial can be resumed after returning to the screen or restarting the app.
- Added manual redirect handling (maximum five hops), validating every URL as HTTPS on a Hugging Face-owned delivery host and rejecting credentials, untrusted domains and nonstandard ports. No candidate transcript, recording, prompt, score or learner data is included in download requests.
- Added full SHA-256 plus GGUF/GGML format verification before same-directory model promotion; a failed download/verification leaves the prior installed model in place. The existing Android document-picker import path remains available.
- Added tests for immutable catalogue metadata, allowed/rejected delivery URLs and redirect status handling; updated CI to inspect both merged APK permission sets and allow exactly `RECORD_AUDIO`, `INTERNET` and `ACCESS_NETWORK_STATE`. Static repository checks and host Kotlin downloader/catalogue smoke compilation pass.
- Full Android Gradle/Lint/assemble, live Hugging Face download/resume, safe-area visual inspection and physical-device testing remain unverified here and are tracked in `docs/V3_1_ACCEPTANCE.md`.


### 2026-12-03 — Guard AudioRecord construction against missing/revoked microphone permission

- The next GitHub Actions run successfully compiled debug and release Kotlin, ran `testDebugUnitTest`, and assembled the debug and unsigned release APKs. Both `lintDebug` and `lintRelease` then reported the same blocking `MissingPermission` error at `LocalWavRecorder.kt:38`, where `AudioRecord` was constructed without a permission check inside the recorder.
- Added an explicit `Context.checkSelfPermission(RECORD_AUDIO)` guard in `LocalWavRecorder.start()` immediately before `AudioRecord` initialization. The recorder now retains only `applicationContext`; both CoachScreen and MockExamScreen pass context when creating it.
- Added handling for `SecurityException` from `AudioRecord` construction and `startRecording()` to cover a permission/privacy-toggle race after the permission check; partial files and recorder resources are cleaned up and the candidate receives a French recovery message. Existing UI permission requests and keyboard fallback remain in place.
- Extended `scripts/verify_project.py` to require the recorder-level permission guard, explicit denied-state handling, SecurityException handling and context wiring from both screens.
- The supplied CI log shows Kotlin compilation, unit tests and debug/release APK assembly completing; the command failed only because lint reported the microphone permission error. Lint has not yet been rerun with this fix, so a clean lint/build is not claimed.

### 2026-12-03 — Correct MockExamScreen Compose imports after first Android compile

- Diagnosed the next GitHub Actions blocker from the Gradle output: `MockExamScreen.kt` imported `rememberSaveable` from the wrong package (`androidx.compose.runtime` instead of `androidx.compose.runtime.saveable`) and called `Modifier.horizontalScroll` without importing `androidx.compose.foundation.horizontalScroll`.
- Corrected both imports. The reported `!` / `not` error on `isAnalyzingProductions` is a downstream diagnostic caused by the unresolved `rememberSaveable` delegate; no boolean logic change was made.
- Added static verifier guards for both Compose imports so this exact regression is detected before CI Kotlin compilation.
- The supplied log shows Kotlin compilation failed for both debug and release. Unit tests, lint and APK assembly were consequently blocked by compilation; this does not establish separate test/lint/package failures.
- Attempted the exact full Gradle task locally after the patch. The repository launcher could not download pinned Gradle 9.9.3 because this environment cannot resolve `services.gradle.org` (`curl: (6) Could not resolve host`); no Android SDK is installed here either. Therefore the real Android compilation, tests, Lint and APK tasks could not execute locally.
- Android Gradle build remains unverified in this environment; rerun the full GitHub Actions command to identify any subsequent errors.

### 2026-12-03 — Correct Android 17 SDK package identifier in CI

- Diagnosed the first GitHub Actions failure: CI requested the nonexistent package `platforms;android-37`, while the app's Gradle configuration explicitly compiles against Android API 37.1. Android 37 SDK platform package identifiers include the minor version, so the matching package is `platforms;android-37.1`.
- Updated the workflow install command to request `platforms;android-37.1` and updated the repository policy verifier and toolchain documentation to enforce the same exact package. The Build Tools 36.0.0 pin and offline manifest checks remain unchanged.
- The SDK installation failure is fixed at the configuration level. This archive does not claim a successful GitHub-hosted SDK installation or Android Gradle build; rerun CI and record the result below.


### 2026-12-03 — V3 implementation and audit

- Audited V2 and fixed the mock-plan content-version default and `const val` feedback-prompt compile defects found during review.
- Fixed the nonblank-stimulus grammar-item issue and added full question-bank validation.
- Added full mock plans for both exam profiles, with exact section counts and durations.
- Added checkpointed section timers, resume normalization, clock rollback checks and strict active-section time validation.
- Added same-section answer navigation, review flags, persisted flags, visual navigator chips and end-of-section confirmation.
- Updated checkpoint codec to V3 and preserved decoding for V1/V2 checkpoints and V1/V2 result records.
- Fixed expiration during process death so the result checkpoint normalizes onto the final task before scoring.
- Added payload/answer length guards and regression tests for navigation, flags and persistence limits.
- Added saved result review, raw per-skill accuracy, expressive-response retention, local teacher feedback and conservative readiness evidence.
- Added SHA-256-verified Gradle 9.9.3 bootstrap launchers for Unix/macOS and Windows; updated local build and CI to use the launchers.
- Updated README, changelog, consolidated three-delivery plan, V3 acceptance, architecture/decision records and CI to run tests, lint and both debug/unsigned release assemblies.
- Verified 77 platform-independent tests; full Android build/device gate remains pending CI and physical devices.
