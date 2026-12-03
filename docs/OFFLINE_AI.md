# Offline AI and privacy design

## Data path

```text
Candidate types or speaks
        |
        +-- typed text -----------------------------+
        |                                           |
        +-- AudioRecord (16 kHz mono PCM16)          |
                  |                                 |
             temporary WAV                          |
                  |                                 |
             whisper.cpp                            |
                  |                                 |
             editable transcript -------------------+
                                                    |
                                            LocalTutorEngine
                                               llama.cpp
                                                    |
                                        local examiner / teacher
                                                    |
                                           response text
                                                    |
                                  optional Android offline French TTS
```

All model inference happens inside the Android process using native CPU libraries. Model files can be imported from a user-selected document URI or downloaded from the curated Hugging Face catalogue after an explicit user action. Both routes install model files into app-private storage. The app declares `RECORD_AUDIO`, `INTERNET` and `ACCESS_NETWORK_STATE`; Internet access is limited by the application architecture and CI policy to pinned, public model-file downloads. No learner content is sent.

## Runtime responsibilities

- `LocalTutorEngine`: loads one GGUF model, serializes inference with a `Mutex`, bounds context/output and releases native memory when the model is replaced or app composition is destroyed. Native cleanup is moved off the main thread and serialized behind the same mutex.
- `LocalWhisperTranscriber`: loads one multilingual Whisper model, reuses it across turns, serializes inference and unloads before model replacement. GGML model magic is read in its on-disk little-endian form (`lmgg`).
- `LocalWavRecorder`: push-to-talk microphone capture, 16 kHz mono PCM16, five-minute cap, temporary WAV generation and cleanup. Screen disposal stops capture without waiting on the UI thread; temporary-file cleanup waits on a dedicated worker and is repeated before the next capture.
- `LocalFrenchSpeech`: uses only a French Android TTS voice marked as not requiring network. If none is installed, text remains visible and speech output is disabled.
- `CoachPromptBuilder`: separates examiner and teacher roles. The examiner prompt forbids hints and corrections; the teacher prompt provides pedagogical corrections after the candidate asks for them. Writing review includes the selected task's word range and the app-side word count.

## Privacy guarantees in the source

- The only HTTP transport is the small `HttpURLConnection` implementation in `ModelDownloader`; there is no general-purpose networking dependency, network AI SDK, telemetry, analytics or advertisement SDK.
- The manifest declares `INTERNET` and `ACCESS_NETWORK_STATE` only to support the explicitly requested curated model-file downloader, alongside `RECORD_AUDIO` for speech capture. Android's `INTERNET` permission is application-wide rather than per-feature; the code and CI enforce the boundary by allowing transport only in `ModelDownloader`, validating every redirect in `ModelDownloadPolicy`, and checking the merged APK permission set.
- Model download and manual import are user-initiated. The downloader accepts only four catalogue entries, immutable revisions and HTTPS Hugging Face file URLs; no arbitrary repository search, inference endpoint, token or upload route exists.
- Downloads go directly to private staging files, resume partial transfers using HTTP Range, and are checked against SHA-256 and file-format magic before atomic installation.
- Inference, transcription, TTS, learning, mock examinations and local persistence do not use network services. After model installation the complete learning experience works in airplane mode.
- Temporary candidate WAV files are deleted after transcription or screen disposal. Stale PCM/WAV captures are cleaned before the next recording if Android killed the app mid-session; original audio is not saved in learner history.
- Model weights live in app-private `noBackupFilesDir/models` storage and can be removed through the model manager.
- Conversation messages and AI feedback are kept in the current screen state only; they are not uploaded or persisted to a backend.

## Limits and third-party dependency risks

The free `llama-android` and `whisper-android` AARs selected for V2 are external, relatively new wrappers maintained under the `ffmpegkit-maintained` GitHub organization. Their repositories and exact APIs should be reviewed before each upgrade. The pinned AARs document CPU/NEON and `arm64-v8a` support. The free LLM tier does not provide token streaming/GPU Vulkan acceleration; the free Whisper tier is file-based and does not provide streaming/VAD.

The source isolates both AARs behind small service classes so a better-maintained runtime or an in-house NDK build can replace them without rewriting the Compose screens or prompt contracts. Production release should include dependency vulnerability review, licence/NOTICE review and device stress tests.

## No false claims

Offline capability does not imply reliable language assessment. The local model may hallucinate corrections, miss subtle errors or behave differently across quantized variants. AI output is explicitly described as indicative learning feedback, not an official TCF score or pass prediction. Audio transcription errors can be corrected by the candidate before the transcript is sent to the tutor.
