# AI and speech model catalogue — V2

## Integrated runtime dependencies

| Capability | Dependency | Version | Licence | Current status |
|---|---|---:|---|---|
| Local LLM inference | `dev.ffmpegkit-maintained:llama-android` (llama.cpp) | 0.1.1 | MIT | Integrated; native CPU/NEON; arm64-v8a; non-streaming free API |
| Local ASR | `dev.ffmpegkit-maintained:whisper-android` (whisper.cpp) | 1.0.0 | MIT | Integrated; file-based; arm64-v8a; French set via `language = "fr"` |
| Speech output | Android `TextToSpeech` | System supplied | System/voice dependent | Integrated; only a French voice flagged as non-network is selected |

These AARs are free, but their upstream wrapper repositories are relatively new and have a small contributor/user footprint. The project pins exact versions, isolates each dependency behind an adapter and should review source, releases, issues, licences and vulnerabilities before upgrades. A future in-house JNI/NDK build or better-maintained runtime may replace either adapter.

## Selected model files

| Role | Initial model | Approx. size | Licence | Import name |
|---|---|---:|---|---|
| Conversation / tutor | [ggml-org/Qwen3-1.7B-GGUF](https://huggingface.co/ggml-org/Qwen3-1.7B-GGUF), Q4_K_M | 1.28 GB | Apache-2.0 per model card | Any `.gguf` source name |
| French speech recognition | [ggerganov/whisper.cpp](https://huggingface.co/ggerganov/whisper.cpp), `ggml-base.bin` | ~142 MiB | See upstream Whisper model/code licence | `ggml-base.bin` |

The Whisper importer also accepts `ggml-small.bin` and `ggml-tiny.bin` (multilingual). It explicitly rejects English-only `.en` names. The model picker enforces exact supported Whisper source filenames and rejects `.en` variants. File validation is still format-level rather than cryptographic and cannot prove publisher identity. GGML model magic is validated as the on-disk little-endian bytes `lmgg`.

## Model storage and download policy

- No model weights are included in the APK or source ZIP.
- The app does not download model files and has no Internet permission.
- Candidate downloads model files separately and imports via Android Storage Access Framework.
- The app copies model files to app-private storage; replacement/removal unloads native models first.
- Current file validation checks the accepted source filename (for Whisper), destination extension, minimum and maximum size (up to 8 GiB for GGUF and 1 GiB for Whisper), and the first four format bytes (`GGUF` for GGUF; `lmgg` for Whisper). It does not calculate a SHA-256 digest or verify a signed publisher manifest. This is not cryptographic authenticity validation.

## Hardware profile and limitations

The Qwen Q4_K_M model file is about 1.28 GB. llama.cpp's upstream Android AAR documentation recommends additional runtime RAM beyond the file size. TCF Trainer estimates working memory per imported model (approximately 1.25 × file size + 512 MiB) and compares the estimate with Android's currently available RAM. This is a warning only, not a guaranteed compatibility test.

The selected free AAR builds are arm64-v8a only. The LLM AAR documents CPU/NEON inference without Vulkan GPU acceleration and without streaming token output. The Whisper AAR documents file-based transcription without streaming or VAD. Performance, memory, battery and thermal behaviour must be measured on physical devices before broader release claims.

## Licence and redistribution gate

Model pages can change. Verify the model card and exact file revision at the time of download. Do not redistribute model weights from the app without a separate licence and distribution review. Keep the runtime licence/NOTICE texts available in the project and review transitive native components before a public production release.
