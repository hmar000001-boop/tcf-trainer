> Historical V3 acceptance record. V3.1 supersedes the model-installation no-INTERNET rule with a curated explicit Hugging Face downloader; see `V3_1_ACCEPTANCE.md` for current permissions and privacy boundaries.

# V3 acceptance — mock exams and release hardening

**Scope:** TCF Canada and TCF tout public only. No institution/programme acceptance catalogue.

## Implemented source checks

- [x] Both profiles use the common `ExamProfile` contract.
- [x] Mock exam plans use the profile section counts, task counts and overall section durations.
- [x] TCF tout public required modules are always present; optional writing and speaking are currently enabled or omitted together through one learner preference.
- [x] Mock QCM question bank is original, has unique IDs, valid answer keys and nonblank stimuli.
- [x] Listening items use an installed Android French voice explicitly marked offline. The generated TTS audio is not official TCF audio. If no offline French voice is available, text fallback is visible and does not count as listening-playback evidence.
- [x] The section clock persists as an epoch deadline and continues while the app is backgrounded. Resume normalizes every elapsed section against the stored deadline.
- [x] Candidate answers and audio-played markers are restricted to the active question and current section deadline.
- [x] A checkpoint cannot contain future-item answers/audio markers, another profile, unsupported content version or an inflated deadline.
- [x] The timer rejects a device clock earlier than the mock start time.
- [x] Mock checkpoint and result records use versioned local encoding and support migration decoding of earlier formats.
- [x] Candidate answers, task prompts and local teacher feedback are retained with results; history is limited to ten results.
- [x] QCM results show raw practice accuracy by skill. No official TCF scaled score conversion is attempted.
- [x] Readiness uses multiple recent mocks and conservative consistency rules; it is explicitly not a pass prediction.
- [x] Post-exam teacher feedback is local-model inference. Oral comments are limited to text transcripts and never claim to assess pronunciation/accent/intonation.
- [x] Tests cover exact plan counts/timing, question-bank integrity, deterministic selection, active-item enforcement, same-section navigation, flag/unflag, future-section restrictions, late-answer rejection, resume, clock rollback, oversized answers/payloads, score aggregation, duplicate result IDs, readiness, persistence compatibility and feedback-prompt policy.

## Local test evidence

The platform-independent Kotlin source set was compiled with the available Kotlin compiler and **77 JUnit test methods** were executed successfully through a local JUnit-compatible harness. The three coroutine-helper tests remain for the Gradle test task because the host environment does not contain kotlinx-coroutines. The latest count/output and the limitation are recorded in `docs/PROGRESS.md`.

This local harness is a supplemental validation only; it does not replace Gradle's Android build, lint, DEX packaging, manifest merging or device testing.

## CI acceptance

- [x] Workflow runs `scripts/verify_project.py`.
- [x] Workflow requests JDK 17, Android SDK Platform 37.1 (`platforms;android-37.1`), Build Tools 36.0.0 and invokes the checksum-verified Gradle 9.9.3 bootstrap launcher.
- [x] Workflow runs `clean testDebugUnitTest lintDebug lintRelease assembleDebug assembleRelease`.
- [x] Workflow checks debug and unsigned release APK permissions for absence of `android.permission.INTERNET`.
- [x] Workflow uploads debug APK, unsigned release APK and test/lint reports.
- [ ] First GitHub Actions run is green and linked from the progress log.

## Physical-device acceptance still required

- [ ] Install debug build on an arm64 phone and tablet running Android 8.0/API 26 or later.
- [ ] Complete TCF Canada full mock in airplane mode using an installed offline French TTS voice.
- [ ] Complete TCF tout public required-only and all-module mock modes.
- [ ] Verify section deadlines across background/resume and process termination.
- [ ] Verify microphone permission denial gracefully allows typed oral responses.
- [ ] Verify Whisper transcription and local teacher feedback with airplane mode enabled.
- [ ] Verify that lack of an installed offline French TTS voice does not silently count as listening evidence.
- [ ] Record model RAM peak, load time, inference latency, thermal behaviour, battery drain and French-Canadian transcription quality.
- [ ] Test accessibility with 200% font scaling, TalkBack, landscape tablet and split-screen.
- [ ] Review model/runtime licences and native AAR maintenance before public distribution.
- [ ] Sign production APK with a user-managed private key; never commit signing secrets.

## Explicit limitations

- Mock questions are original training content, not official FEI test items or recalled questions.
- Listening passages are spoken by Android's installed offline French TTS voice, not authentic TCF recordings.
- Mock speaking uses timed prompts and local recording/transcription; the separate V2 AI coach provides multi-turn examiner conversation. The mock result review does not claim to score real pronunciation or prosody.
- The oral section has the official total 12-minute clock; task-level preparation/response allocations are displayed as guidance but are not independently phase-locked by a separate timer.
- Navigation is limited to the active section. Once a candidate submits a section, it cannot be reopened; remaining time is not transferred to later sections.
- TCF tout public writing and speaking are currently treated as one combined optional-module preference. The profile contract marks them as separate optional sections, but the learner setting does not yet allow selecting only one of the two.
- AI writing/oral-transcript feedback is pedagogical and indicative, not official scoring.
- QCM percentages are raw practice percentages, not the TCF scaled score or NCLC/CEFR conversion.
- Native AI AARs target arm64-v8a only. x86_64 emulator support is not promised.
- Gradle CI / APK build and real hardware performance remain pending until the first external build and device tests. The repository includes a checksum-verified self-bootstrapping Gradle launcher, but this environment could not download/run the Android build.
