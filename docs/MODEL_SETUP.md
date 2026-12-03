# Local AI model setup

TCF Trainer does not download model weights. The Android application has no `INTERNET` permission. Download the following files separately in a browser, then import them through **Profil → Modèles locaux** or **Coach IA → Gérer les modèles**.

## 1. Conversation model (required for AI tutor)

**Recommended first model:** `ggml-org/Qwen3-1.7B-GGUF`, quantization `Q4_K_M`.

- Model page: <https://huggingface.co/ggml-org/Qwen3-1.7B-GGUF>
- File choice: `Q4_K_M` GGUF (approximately 1.28 GB according to the model page).
- Model licence: Apache-2.0 (verify the model card at download time).
- Runtime: `llama.cpp` through `dev.ffmpegkit-maintained:llama-android:0.1.1`.
- Import: select the downloaded `.gguf` file. The app copies it into private storage as `tcf-chat-model.gguf`.

This is a compact starting point, not a guarantee of teacher-level accuracy. Larger models may give better feedback but require more RAM and storage. The current free Android AAR runs CPU/NEON inference on `arm64-v8a`, with no token streaming or Vulkan GPU acceleration.

## 2. French speech-recognition model (required for voice dictation)

**Recommended first model:** Whisper multilingual `ggml-base.bin`.

- Model page: <https://huggingface.co/ggerganov/whisper.cpp>
- File choice: `ggml-base.bin` (approximately 142 MiB; multilingual).
- Do not choose `ggml-base.en.bin`, `ggml-small.en.bin` or another `.en` file; those are English-only.
- Smaller multilingual option: `ggml-tiny.bin`.
- Larger multilingual option: `ggml-small.bin` (slower and uses more memory, but can improve recognition quality).
- Runtime: `dev.ffmpegkit-maintained:whisper-android:1.0.0`.
- Import: retain the exact multilingual filename (`ggml-base.bin`, `ggml-small.bin` or `ggml-tiny.bin`). The app validates the filename before copying it to private storage as `whisper-fr.bin`.

The app uses French recognition (`language = "fr"`) and transcribes a completed recording; it does not stream partial words while the candidate speaks.

## 3. Speech output

No separate TTS model is bundled. TCF Trainer queries Android's installed TTS voices and selects a French voice only when Android reports `isNetworkConnectionRequired == false`.

To enable spoken examiner responses, install an offline French voice through the Android system's Text-to-speech settings. The exact settings path and available French voices depend on the Android version and device manufacturer. If no suitable offline voice exists, all AI responses remain readable on screen.

## 4. Import steps

1. Download the model files from their model pages in a web browser. Check the publisher and licence on the page.
2. Keep the expected original file names, especially the Whisper model name.
3. Open TCF Trainer → **Profil** → **Modèles locaux**.
4. Tap **Importer** for the conversation model and select the `.gguf` file.
5. Tap **Importer** for speech recognition and select `ggml-base.bin` (or another supported multilingual file).
6. Wait for the import copy and validation to complete. Files are copied into app-private storage; the original Downloads copy can be removed later if desired.
7. Open **Coach IA**, tap **Charger le coach**, and start an oral or written session.

Allow additional free storage while importing because the app copies the downloaded model into its private directory. As a starting point, reserve several GB for the 1.28 GB Qwen GGUF plus its imported copy and Android's runtime working memory. Model import streams in 1 MiB blocks, enforces the configured per-model maximum and retains at least 64 MiB free during copy. Before loading the GGUF, the app estimates the model's working set as approximately 1.25 times the file size plus 512 MiB and compares it with Android's currently available memory. This is advisory only: it cannot predict every native allocation or device-specific memory limit, and it still lets the candidate attempt a load.

## 5. Model integrity and security

Current import validation checks the expected source filename for Whisper, extension, configured minimum/maximum file size and first four format bytes. GGUF starts with the ASCII bytes `GGUF`. Whisper GGML uses the little-endian integer magic `0x67676d6c`, whose first four file bytes are `lmgg` (not the text string `ggml`). This is format-level validation only: it does not cryptographically authenticate a publisher or validate every tensor. Only import models from the referenced upstream publishers. Checksum verification and signed model manifests remain future hardening requirements.

Model files and temporary audio remain in app-private directories. Removing a model from the app deletes its private copy. The app does not scan shared storage or fetch models automatically.
