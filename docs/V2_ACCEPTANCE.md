# V2 — Local AI and voice tutor acceptance

**Delivery:** V2 — Local AI and voice tutor  
**Status:** Source implementation complete; full Android CI and device validation pending.  
**Last reviewed:** 2026-12-03

V2 adds a local language model, offline French speech recognition, examiner/teacher roles and AI writing feedback to the V1 learning application. It does not add timed full examination simulations or calibrated TCF score prediction; those remain V3.

> Historical note: the V2 delivery intentionally had no model downloader or Internet permission. V3.1 supersedes that installation-only restriction with a curated, explicitly user-initiated Hugging Face downloader; all inference and learner data remain offline. See `V3_1_ACCEPTANCE.md`.

## 1. Model lifecycle and import

- [x] Candidate can open the local-model manager from the AI coach or profile settings.
- [x] At V2 delivery, the candidate imported GGUF models via Android Storage Access Framework. V3.1 adds a second curated download route while preserving this import path.
- [x] At V2 delivery, the candidate imported a multilingual Whisper model through the same document picker; V3.1 retains this route.
- [x] Imports are copied into app-private `noBackupFilesDir/models` storage.
- [x] Model identity is checked using extension, minimum size and file magic before replacing an installed model.
- [x] Whisper import accepts known multilingual filenames (`ggml-base.bin`, `ggml-small.bin`, `ggml-tiny.bin`) and rejects `.en` names.
- [x] Whisper GGML file magic is checked as the correct little-endian bytes (`lmgg`).
- [x] Existing model is backed up with an extension-preserving backup name during replacement and restored if the final rename fails.
- [x] On startup, an interrupted import is recovered: a valid previous model is restored when the destination is absent or invalid; stale temporary files are removed.
- [x] Model removal unloads native model state before deleting the file.
- [x] Leaving the AI coach unloads native LLM/ASR models to release working memory.
- [x] Model weights are not bundled in the APK.
- [ ] File checksums/signature verification and signed model manifests are implemented (future hardening; current validation is format-level only).
- [ ] Model import/replace/remove verified on physical Android devices.

## 2. Local language model

- [x] Pinned llama.cpp Android AAR is included in the Gradle version catalog.
- [x] Model load, completion and release are isolated behind `LocalTutorEngine`.
- [x] Native inference runs on `Dispatchers.IO` and serializes access with a coroutine `Mutex`.
- [x] Context length, CPU thread count and output token count are bounded.
- [x] AI responses are cleaned of Qwen `<think>` blocks before display.
- [x] Missing model and load/generation failures produce user-readable status rather than a fake response.
- [x] At the original V2 delivery, the app manifest had no `INTERNET` permission; the current V3.1 app adds it only for curated, user-initiated model-file downloads.
- [ ] Generation latency, tokens/second, RAM peak, thermal impact and battery use benchmarked on low/mid/high hardware.
- [ ] Native memory/load/unload behaviour stress-tested on physical devices.

## 3. Examiner and teacher roles

- [x] Examiner role is distinct from teacher role at the system-prompt layer.
- [x] Examiner prompts explicitly prohibit hints, translation, corrections and sample answers during a simulation.
- [x] Three oral task patterns are available: interview, interaction and opinion/argumentation.
- [x] Conversation prompt includes bounded recent history and the newest candidate response.
- [x] Visible chat history is bounded and automatically scrolls to the newest turn without nesting lazy lists in an unbounded scroll container.
- [x] Teacher prompts distinguish actual errors from merely less-natural phrasing and stylistic preference.
- [x] Candidate text length is bounded before local inference.
- [x] Prompt tests cover role constraints, writing-review sections, history bounds, thought-block stripping and input bounds.
- [ ] Expert French-teacher review of examiner realism and correction quality completed.

## 4. Offline speech recognition and audio capture

- [x] Runtime microphone permission is requested only when the candidate chooses dictation.
- [x] Foreground press-to-talk recording uses mono 16 kHz PCM16 and writes a WAV file in app cache.
- [x] Recording has a five-minute safety limit and explicit start/stop handling.
- [x] Whisper transcribes the WAV file with language explicitly set to French.
- [x] Whisper model is cached between turns and unloaded before model replacement.
- [x] Candidate sees and can edit the transcript before sending it to the examiner/teacher.
- [x] Temporary audio is deleted after transcription; stale temporary captures are cleaned before a new recording after process termination.
- [x] Missing model, denied permission, silence and transcription errors have user-facing fallbacks.
- [ ] Recording behaviour tested across Android OEMs, Bluetooth/headset routes, calls/interruption and app backgrounding.
- [ ] Recognition accuracy benchmark completed using consented, licensed French-Canadian and international French recordings.

## 5. Offline speech output

- [x] Android TextToSpeech is used only with a French voice whose `isNetworkConnectionRequired` property is false.
- [x] Examiner/teacher output is optionally spoken; text remains available if no offline French voice exists.
- [x] Playback can be stopped and is closed with the app lifecycle.
- [ ] French (Canada) and French (France) voice quality and pronunciation manually checked on supported devices.

## 6. Writing feedback

- [x] Candidate can enter a written response in the AI coach.
- [x] Local teacher prompt requests strengths, specific corrections, an improved version and a next exercise.
- [x] Writing input is bounded to 6,000 characters and results are described as indicative learning feedback.
- [x] Candidate selects one of the three TCF writing tasks; the matching task prompt includes its word range and the app-side word count.
- [x] No official TCF score or guaranteed result is displayed.
- [ ] Teacher-reviewed quality benchmark completed across A2–C1 and all TCF Canada writing tasks.
- [x] Profile-aware writing-task word ranges and local word count are connected directly to the AI writing coach.

## 7. Privacy, packaging and compatibility

- [x] At V2 delivery, no `INTERNET` permission, cloud AI endpoint, paid API or analytics SDK was introduced. V3.1 supersedes the permission rule only for curated model-file downloads.
- [x] No user recording or conversation is transmitted.
- [x] At V2 delivery, model files were imported explicitly through the Android document picker; V3.1 preserves import and adds optional curated downloads.
- [x] Local model storage is app-private and can be deleted by the candidate.
- [x] Pinned runtime and model references are documented in `docs/AI_MODEL_CATALOG.md`.
- [x] At V2 delivery, CI static checks required V2 AI/audio source files and enforced the no-network baseline. V3.1 supersedes only the model-installation/network portion with the documented curated download exception.
- [x] Native runtime packaging is restricted to `arm64-v8a` because the selected free AARs do not provide the x86_64 emulator ABI.
- [x] At V2 delivery, GitHub Actions rejected APKs declaring Internet permission. V3.1 replaces this with an exact allowlist for `RECORD_AUDIO`, `INTERNET` and `ACCESS_NETWORK_STATE`.
- [ ] GitHub Actions `testDebugUnitTest lintDebug assembleDebug` run passes with the pinned dependencies.
- [ ] Debug APK installed and exercised in airplane mode on at least one phone and one tablet.

## 8. Explicit V2 boundaries

- No continuous/streaming ASR, voice activity detection (VAD) or full-duplex interruption. The free Whisper integration is file-based; candidate uses push-to-talk and waits for transcription.
- No token-by-token LLM streaming. The free llama.cpp AAR returns a completed response.
- No separate bundled TTS model. Speech output uses an existing installed Android French voice explicitly marked offline.
- No official exam clock, preparation countdown or full 12-minute section timing.
- No official score prediction or CEFR certification.
- No persistent conversation transcript or audio archive; the current voice recording is temporary and deleted after transcription.
- Conversation UI displays a bounded recent window (18 messages); the model prompt includes the six most recent messages, bounded to 500 characters per message.
- No automatic model download inside the app; candidate downloads source files separately and imports them.

These are deliberate V2 scope limits, not claims that the features already exist. Full timed mocks, stronger score evidence, calibration, persistent training history and advanced streaming belong to V3 or a later performance milestone.

## V2 release gate

V2 source is implemented. V2 is **not marked build-verified or device-accepted** until:

1. GitHub Actions builds the APK and runs the full JVM unit test + Android Lint suite.
2. A physical arm64 Android phone imports the documented models, starts an examiner session, records a response, produces an editable French transcript, generates a local answer and reads it with an installed offline French voice while airplane mode is enabled.
3. The written teacher produces a useful review while airplane mode is enabled.
4. A tablet layout and accessibility/font-scaling pass is recorded.
5. Performance and model-library risks are documented using real-device measurements.
