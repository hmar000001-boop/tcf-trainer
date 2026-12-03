# AI model catalogue — V3.1

TCF Trainer runs inference entirely on the Android device. Model weights are not bundled in the APK or source ZIP. The app offers a curated download list from Hugging Face and retains the Android Storage Access Framework import option for files obtained elsewhere.

## Curated, pinned model files

| Role | Catalogue entry | Hugging Face repository | Revision | Approximate size | Licence | SHA-256 |
|---|---|---|---|---:|---|---|
| Local chat / teacher | Qwen3 1.7B Q4_K_M | [ggml-org/Qwen3-1.7B-GGUF](https://huggingface.co/ggml-org/Qwen3-1.7B-GGUF) | `daeb8e2d528a760970442092f6bf1e55c3b659eb` | 1.28 GB | Apache-2.0 | `d2387ca2dbfee2ffabce7120d3770dadca0b293052bc2f0e138fdc940d9bc7b5` |
| French speech transcription | Whisper Tiny (multilingual) | [ggerganov/whisper.cpp](https://huggingface.co/ggerganov/whisper.cpp) | `fb5ed9369c26eaf08392504d8446da431e0fffb9` | 77.7 MB | MIT | `be07e048e1e599ad46341c8d2a135645097a538221678b7acdd1b1919c6e1b21` |
| French speech transcription | Whisper Base (multilingual, recommended starting point) | [ggerganov/whisper.cpp](https://huggingface.co/ggerganov/whisper.cpp) | `fb5ed9369c26eaf08392504d8446da431e0fffb9` | 148 MB | MIT | `60ed5bc3dd14eea856493d334349b405782ddcaf0028d4b5df4088345fba2efe` |
| French speech transcription | Whisper Small (multilingual) | [ggerganov/whisper.cpp](https://huggingface.co/ggerganov/whisper.cpp) | `fb5ed9369c26eaf08392504d8446da431e0fffb9` | 488 MB | MIT | `1be3a9b2063867b937e64e2ec7483364a79917e157fa98c5d94b5c1fffea987b` |

The revisions above are immutable 40-character Hugging Face commit IDs. The download URLs are generated from these in-app constants. The catalogue does not accept arbitrary repository names, branches, URLs or user-supplied model manifests. Whisper `.en` files are deliberately excluded because they are English-only.

The SHA-256 values and published sizes were checked against the exact Hugging Face file pages for the pinned revisions. The Qwen GGUF file is the `ggml-org` conversion, not an arbitrary third-party quantization. Model and repository maintainers can change their pages or terms; review licences and exact file metadata again before changing the catalogue or redistributing weights.

## Download and installation policy

- No model weights are bundled in the APK or source ZIP.
- The app declares `INTERNET` and `ACCESS_NETWORK_STATE` to support the candidate's explicit tap on a curated model's **Télécharger** action and the metered-network confirmation. Android's `INTERNET` permission itself is a normal app-wide permission, not a user prompt or per-feature sandbox; the restriction is enforced architecturally (HTTP transport is confined to `ModelDownloader`) and by CI source/merged-manifest checks.
- All model requests use HTTPS and a fixed Hugging Face repository, immutable revision and filename. Redirects are followed manually (maximum five hops); every destination must remain HTTPS on `huggingface.co`, a `*.huggingface.co` host, `hf.co` or a `*.hf.co` file-delivery host, with no URL user-info and no nonstandard port. These suffix rules include Hugging Face's documented Xet transfer and regional CDN hosts.
- Candidate content, prompts, transcripts, recordings, progress and personal data are never included in model-download requests.
- A model downloads directly into an app-private staging file under `noBackupFilesDir/models`. The file resumes with an HTTP `Range` request after an interruption while the partial file remains.
- The app verifies the complete SHA-256 hash and file-format magic before atomically promoting the download into the installed model slot. A checksum or format failure cannot replace an existing installed model.
- The original local document-picker import remains available. Manually imported files receive the existing filename, size and magic checks; the app cannot independently attest the publisher of a manually imported file.
- Downloads are foreground UI operations. Keep TCF Trainer open while a download runs. If Android stops the process, a later attempt resumes from the retained partial file; no background service continues networking after the process stops.
- Downloads use an unmetered connection by default. When Android classifies the active connection as metered, the app asks for confirmation and displays the approximate model size before starting.
- The app contains no account requirement, token, tracking, analytics, cloud inference, upload endpoint or arbitrary model search. The Android networking permission does not itself technically prevent a future developer from adding other network code, so any future network use must go through the approved architecture and CI checks.

## Runtime and device limits

Qwen3 1.7B Q4_K_M is about 1.28 GB on disk. llama.cpp needs additional RAM for model weights, context and working buffers. The app retains its existing device-memory estimate as a warning, not a compatibility guarantee. Whisper Tiny is the smallest option; Base is the recommended starting point; Small is more demanding and should be tried only on capable devices. Native AARs currently target arm64-v8a.

## Licence and provenance

- Qwen3 1.7B model repository: Apache-2.0 as shown on the Hugging Face model card.
- whisper.cpp converted model repository: MIT as shown on the Hugging Face model card.
- The runtime Android AAR licences and notices are tracked separately in the repository's dependency/licence review.
- A public download page does not grant TCF Trainer the right to redistribute model weights. The app downloads the upstream files on the candidate's request; it does not package or mirror them.
