# Changelog

## 3.1.0 — Safe-area layout and curated model downloads (2026-12-03)

- Enable edge-to-edge and apply safe-drawing insets to the custom top bar, onboarding/settings and loading screens.
- Add curated, immutable Hugging Face entries for Qwen3 1.7B Q4_K_M and multilingual Whisper Tiny/Base/Small.
- Add user-initiated HTTPS downloads with metered-network confirmation, direct private staging, HTTP Range resume, size limits, SHA-256 verification and atomic model promotion.
- Preserve manual Android document-picker model import and on-device-only inference/data processing.
- Scope the `INTERNET` and `ACCESS_NETWORK_STATE` permissions to model acquisition and update repository/CI policy checks accordingly.
- Validate every HTTPS redirect manually (maximum five hops) against Hugging Face file-delivery host families; reject credentials, untrusted hosts and nonstandard ports.
- Apply safe-drawing top and horizontal insets to the custom top bar, and safe-drawing insets to onboarding/settings and loading screens.
- Label the persistent top-bar capability as `IA LOCALE`, which remains accurate while an optional model download is online.
- Bump Android versionCode to 4 and versionName to 3.1.0.

## 3.0.3 — Runtime microphone permission guard (2026-12-03)

- Add an independent `RECORD_AUDIO` permission check inside `LocalWavRecorder.start()` immediately before audio capture initialization, in addition to the existing UI permission request.
- Convert permission/privacy-toggle races into a readable French failure and clean up partially initialized recorder resources.
- Pass application context into both coach and mock-exam recorder instances, and add repository regression checks for the permission boundary.

## 3.0.2 — Mock-exam Compose compilation correction (2026-12-03)

- Correct the `rememberSaveable` import in `MockExamScreen` to `androidx.compose.runtime.saveable`.
- Add the missing `androidx.compose.foundation.horizontalScroll` import used by the question navigator.
- Extend repository verification to reject these known-invalid/missing Compose imports before CI reaches Kotlin compilation.

## 3.0.1 — Android SDK CI package correction (2026-12-03)

- Fix the GitHub Actions SDK setup failure by installing the exact `platforms;android-37.1` package required by the configured `compileSdk` instead of the nonexistent unsuffixed `platforms;android-37` package.
- Align the repository verifier, build instructions, toolchain decision and progress log with the exact SDK package ID.

## 3.0.0 — V3 final preparation product (2026-12-03)

- Add full profile-driven timed mock exams for TCF Canada and TCF tout public.
- Add per-section countdowns, saved checkpoints, answer navigation, review flags and section submission confirmation.
- Add deadline normalization across process interruption, device-clock rollback detection and strict active-section validation.
- Add local mock result history, per-skill raw practice accuracy, writing word counts and saved expressive responses/prompts.
- Add a conservative readiness indicator based on multiple distinct timed mock attempts without attempting official TCF score conversion.
- Add local AI teacher review of completed writing and oral transcripts with explicit limits on pronunciation and official score assessment.
- Add V3 checkpoint persistence with backwards decoding from V1/V2 checkpoint and result records, plus bounded deserialization.
- Fix mock-plan content-version default and feedback prompt compile errors found during V3 audit.
- Fix process-expiry completion metadata so an exam expiring during background/process death is still valid and scoreable.
- Fix mock-question bank initialization by requiring visible stimuli and adding a nonblank grammar stimulus.
- Add a SHA-256 verified Gradle 9.9.3 bootstrap launcher for Unix and Windows.
- Update CI to use the pinned launcher, run release lint/assembly, inspect debug and unsigned release APKs for Internet permission and upload artifacts.

## 2.0.0 — Local AI and voice tutor

- Add a local GGUF LLM adapter using llama.cpp for examiner conversations and teacher-style writing feedback.
- Add multilingual Whisper transcription for French push-to-talk responses, with editable transcript before submission.
- Add optional playback through an installed French Android TTS voice marked as not requiring a network connection.
- Add examiner/teacher modes, three speaking task patterns, bounded conversation context and task-aware writing review.
- Add local model import/replace/remove, format and size validation, interrupted-import recovery and extension-preserving backups.
- Improve recorder and native model lifecycle handling so teardown does not wait on the Compose UI thread.
- Extend unit tests, CI policy checks, merged-APK offline permission verification and V2 setup/acceptance documentation.

## 1.0.0 — Core learning foundation

- Add onboarding, TCF Canada and TCF tout public profiles, diagnostic, adaptive study planner, original exercises, local persistence and responsive Compose layouts.
