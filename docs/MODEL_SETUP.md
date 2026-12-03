# Local AI model setup — V3.1

TCF Trainer keeps AI inference offline. Model files are not included in the APK. You can either download the curated, SHA-256-pinned files directly from Hugging Face inside the app, or continue importing files through Android's document picker.

## 1. Recommended chat model

- Model: Qwen3 1.7B Instruct, GGUF Q4_K_M.
- Catalogue repository: <https://huggingface.co/ggml-org/Qwen3-1.7B-GGUF>
- Exact file: `Qwen3-1.7B-Q4_K_M.gguf`.
- Pinned revision: `daeb8e2d528a760970442092f6bf1e55c3b659eb`.
- Approximate file size: 1.28 GB.
- Licence: Apache-2.0.
- Runtime: `dev.ffmpegkit-maintained:llama-android:0.1.1`.
- Installation slot: `tcf-chat-model.gguf`.

This is a small local model, not an authoritative TCF assessor. The app's feedback remains indicative practice guidance.

## 2. Multilingual French speech recognition

All in-app Whisper catalogue choices come from `ggerganov/whisper.cpp` and are multilingual:

| Variant | File name | Approximate size | Recommended use |
|---|---|---:|---|
| Tiny | `ggml-tiny.bin` | 77.7 MB | Lower-memory devices; lower accuracy expected |
| Base | `ggml-base.bin` | 148 MB | Recommended starting point |
| Small | `ggml-small.bin` | 488 MB | More demanding option for capable devices |

- Repository: <https://huggingface.co/ggerganov/whisper.cpp>
- Pinned revision: `fb5ed9369c26eaf08392504d8446da431e0fffb9`.
- Licence: MIT.
- Runtime: `dev.ffmpegkit-maintained:whisper-android:1.0.0`.
- Installed slot name: `whisper-fr.bin`.

Do not use `.en` files: they are English-only and are not accepted by the local import path.

## 3. Download inside TCF Trainer

1. Open **Profil → Modèles locaux** or use **Coach IA → Gérer les modèles**.
2. Under **Coach IA**, choose **Télécharger** for Qwen3 1.7B Q4_K_M.
3. Under **Reconnaissance vocale**, choose Tiny, Base or Small and tap **Télécharger**.
4. Use an unmetered connection for large files. When Android reports a metered connection, review the displayed size and explicitly confirm before proceeding.
5. Keep the app open during the download. Progress is displayed in the model manager; **Annuler** preserves the partial file so a later attempt can resume.
6. The app checks the pinned file's SHA-256 and format before it replaces an installed model. A failure leaves the previously installed model untouched.
7. Open **Coach IA**, tap **Charger le coach**, and start an oral or written session.

Downloads use HTTPS and are user initiated. Only the public, immutable model file URL is requested. Candidate data, recordings, prompts and transcripts are not uploaded. Once the models are installed, enable airplane mode to use learning, mock exams, local AI, Whisper and offline French TTS.

A download is a foreground screen operation; keep the application open. If Android terminates the process or the device restarts, the next download attempt resumes the staged file when it is still present. The application does not run a background network service.

## 4. Import from the device

The previous manual import workflow remains available:

1. Download a compatible model outside the app or copy it to the device.
2. Open **Profil → Modèles locaux**.
3. Tap **Importer un fichier** for the target model slot.
4. Select a `.gguf` file for the chat model, or exactly `ggml-base.bin`, `ggml-small.bin` or `ggml-tiny.bin` for Whisper.
5. Wait for the copy and file-format validation to finish.

Manually imported files are copied into `noBackupFilesDir/models`. The app validates their name where applicable, extension, minimum/maximum size and format magic. Unlike curated downloads, arbitrary manually imported files do not have a catalogue SHA-256 publisher check.

## 5. Storage and memory

Allow free space for the model itself plus a 64 MiB safety margin. Curated downloads are staged directly in the private model directory and atomically promoted without making a second full-sized copy. Replacing a model temporarily retains the previous valid file until the new model passes integrity checks.

Before loading Qwen, the app estimates working RAM as approximately 1.25 times the file size plus 512 MiB. This is advisory only and cannot predict every native allocation, device-specific memory limit, or performance characteristic. Whisper Small is also significantly more demanding than Tiny or Base. Test the desired variant on the target phone before relying on it for longer study sessions.

## 6. Network and privacy boundary

The manifest contains `INTERNET` and `ACCESS_NETWORK_STATE` for the explicit model-download flow. Android's INTERNET permission is app-wide; the application limits its use through architecture and CI checks. The downloader accepts only built-in catalogue entries, pins full Hugging Face commit IDs, uses HTTPS and manually validates every redirect hop (including CDN/Xet destinations), and sends no candidate content. No runtime inference, speech recognition, TTS, examination or learning feature uses network services. The entire learning app remains usable offline after model/content installation.
