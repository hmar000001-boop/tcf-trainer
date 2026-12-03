# Architecture and product decisions

| ID | Decision | Rationale | Revisit when |
|---|---|---|---|
| D-001 | Initial exam scope is TCF Canada + TCF tout public | These are the two agreed preparation profiles | Product owner explicitly approves a future profile |
| D-002 | No institution/programme acceptance catalogue | App prepares candidates; admissions acceptance remains outside the product | Only if product owner explicitly changes scope |
| D-003 | Native Android with Kotlin + Jetpack Compose | Audio, device AI and adaptive phone/tablet layouts are core | Separate iOS product is approved |
| D-004 | Single Gradle app module with package boundaries | Maintain clean domain/data/UI separation without needless build complexity | Split modules gives measurable benefit |
| D-005 | Local-only AI; no paid/cloud inference | User requirement: completely free and offline | Do not change without explicit product decision |
| D-006 | llama.cpp is the first local LLM runtime | GGUF support and an Android AAR enable an app-owned adapter | Benchmark selects a better maintained runtime |
| D-007 | whisper.cpp is the first local ASR runtime | Multilingual French recognition with an Android AAR | Benchmark selects a better maintained runtime |
| D-008 | V1/V2 speech output uses Android TTS only when voice is French and non-network | Avoid an unreviewed bundled voice and preserve offline behaviour | Voice quality/licence benchmark identifies a justified alternative |
| D-009 | Preferences DataStore for learner state | Current settings, estimates, completion sets and drafts remain small | V3 data volume justifies Room/database migration |
| D-010 | No official score prediction until calibrated | Prevent unsupported score estimates and pass guarantees | Expert-reviewed calibration evidence exists |
| D-011 | Content must be original or explicitly licensed | Public availability is not redistribution permission | Never waived without written rights clearance |
| D-012 | Candidate target is personal study data, not admissions-rule data | Keep product focused on learning | No planned change |
| D-013 | LLM/ASR adapters are app-owned and swappable | UI and learning flows must not couple directly to native libraries | Keep boundary when runtime changes |
| D-014 | Preserve manual model import and add only a curated, user-initiated Hugging Face downloader | Keep both installation paths, pin immutable source revisions and SHA-256, and limit Internet permission to model-file GET requests | Revisit only with explicit product approval and a new privacy/security review |
| D-015 | Free AAR builds target arm64-v8a only | Current free llama/Whisper AARs package arm64; no unsupported x86 claim | Replace or build multi-ABI native libraries |
| D-016 | V2 uses turn-based push-to-talk, not streaming/full-duplex | Current free Whisper API is file-based and free LLM API is non-streaming | A properly licensed and maintained streaming runtime is available and benchmarked |
| D-017 | Whisper model import accepts multilingual model filenames only | English-only `.en` models must not be mistaken for French recognition | If import validation can inspect a trusted signed model manifest |
| D-018 | V2 examiner and teacher use distinct system prompts | Examination practice must not leak correction hints; teaching mode is separate | Keep this separation in future models |
| D-019 | Commit self-bootstrapping Gradle scripts rather than a wrapper JAR | Avoid committing a binary JAR while keeping a pinned, checksum-verified build entrypoint | Replace with the standard Gradle Wrapper if the wrapper JAR can be bootstrapped/verified in project setup |
| D-020 | V3 mock scores are raw practice evidence only | No validated mapping to official TCF scales or CEFR exists in the project | Revisit only after expert review and a sufficiently large licensed calibration set |
| D-021 | Mock task timers are section-level epoch deadlines | Survive process death without a server; rollback is detected, but a forward clock change can expire early | Consider trusted monotonic/time-source strategy if a robust offline implementation is validated |

## Pinned build baseline (reviewed 2026-12-03)

- Android Gradle Plugin 9.4.1; Gradle 9.9.3; JDK 17.
- AGP built-in Kotlin with Kotlin 2.5.0 aligned through the Kotlin Compose compiler plugin 2.5.0; the legacy `kotlin-android` plugin is not applied.
- Compose BOM 2026.11.01; Preferences DataStore 1.3.0.
- llama-android 0.1.1 and whisper-android 1.0.0 pinned, not dynamically resolved.
- Android minSdk 26; compileSdk API 37.1; targetSdk 36; native ABI filter arm64-v8a.

AGP 9.4 requires at least Gradle 9.6.0 and JDK 17; the project pins Gradle 9.9.3. Unix/macOS and Windows launchers download the official binary distribution and validate its published SHA-256 before use. The launchers are self-bootstrapping scripts, not the standard Gradle Wrapper JAR. API 37.1 is configured with the AGP `minorApiLevel` DSL; CI installs the exact Android SDK Platform 37.1 package (`platforms;android-37.1`) and Build Tools 36.0.0. API 37 platform package IDs include a minor version; the unsuffixed `platforms;android-37` package does not exist. Review upstream release notes before upgrading. 【Android AGP compatibility】(https://developer.android.com/build/releases/about-agp)

### Compose API imports in feature screens

Compose APIs must be imported from their owning package: use `androidx.compose.runtime.saveable.rememberSaveable` for saveable state and `androidx.compose.foundation.horizontalScroll` for horizontal scrolling. A missing saveable-state import can also produce misleading follow-on delegate/operator diagnostics, so fix the originating import before changing the state logic.


### Runtime microphone permission boundary

The UI requests `RECORD_AUDIO` only after a candidate starts dictation or an oral mock task. `LocalWavRecorder` independently checks `Context.checkSelfPermission` immediately before constructing `AudioRecord`, because Android permissions and microphone privacy access can change between the UI request and native capture. Security exceptions from recorder initialization/start are returned as a recoverable French error; permission suppression is not an acceptable lint workaround.

### V3.1 — System insets and curated model downloads

- Android 15+ enforces edge-to-edge for apps targeting API 35 or above. `MainActivity` calls `enableEdgeToEdge()` and custom entry screens/top bars consume `WindowInsets.safeDrawing`, including top and horizontal cutout-safe areas; the top-bar surface paints behind the status bar and no fixed status-bar-height constants are used.
- The approved network exception is limited to explicit downloads of four in-app catalogue entries: Qwen3 1.7B Q4_K_M and multilingual Whisper Tiny/Base/Small. Each entry pins a full repository commit and SHA-256.
- `HttpURLConnection` is used only in `ModelDownloader`. Downloads stream to private staging files and resume with HTTP Range. The complete file hash and format are verified before the staging file is atomically promoted. The prior installed model is preserved on failure.
- No background service is used. An interrupted transfer can resume on a later foreground attempt while its staging file remains. An unmetered network is preferred; metered connections require explicit confirmation.
- `INTERNET` and `ACCESS_NETWORK_STATE` are the only networking permissions. No model search, account, token, telemetry, content upload, or cloud inference is implemented.
