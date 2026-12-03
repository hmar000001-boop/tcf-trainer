# TCF Trainer V3 — Android

**TCF Trainer** is a completely free, offline-first Android application for French learners preparing for two configurable exam profiles:

- **TCF Canada** — including preparation for the Canadian citizenship language requirement.
- **TCF tout public** — for French proficiency and Québec education pathways that specifically request this examination version.

The application is independent and is not affiliated with France Éducation international, IRCC, a CEGEP or a university. It does not issue an official TCF result, guarantee admission or predict a pass.

## V3 — Final preparation product

V3 completes the three-delivery implementation with:

- A friendly, responsive Jetpack Compose experience for phones and tablets.
- Exactly two exam profiles, with no institution/programme acceptance catalogue.
- A diagnostic, adaptive study plan, original exercises, local progress and writing drafts.
- A local GGUF language model through llama.cpp for examiner conversations and teacher feedback.
- Three speaking-practice task patterns with separate examiner and teacher roles.
- Offline French speech transcription through multilingual Whisper and optional offline Android French TTS.
- A full timed mock-exam flow generated from the selected exam profile.
- Per-section countdowns, answer navigation, mark-for-review flags and a confirmation before submitting each section.
- TCF tout public required-only and all-module mock configurations.
- Local persistence and recovery of an in-progress mock, including timer deadlines, answers, audio-playback evidence and flags.
- Per-skill raw practice accuracy, writing word counts, retained written/oral responses and optional local teacher review.
- A conservative readiness indicator based on multiple recent mock attempts. It is not an official score or pass prediction.
- Versioned mock checkpoint/result storage with backwards decoding and bounded input sizes.
- A checksum-verified Gradle bootstrap launcher for Unix and Windows.
- GitHub Actions for repository checks, Android unit tests, lint, debug/release APK assembly and offline merged-manifest verification.

## Scope and assessment integrity

Supported profiles:

1. `tcf-canada`
2. `tcf-tout-public`

There is deliberately no institution/programme catalogue. The app does not store admission acceptance requirements, minimum admission scores, exemptions or external result-validity rules. Future TCF variants can be added through the common exam-profile contract.

Mock questions, reading passages, writing prompts and listening scripts are original learning content. Listening passages are spoken by an installed Android French voice that reports no network requirement; they are not official TCF recordings. AI feedback and mock percentages are practice aids, not official TCF scoring or certified CEFR/NCLC results.

## Free and offline by design

- No app `INTERNET` permission.
- No cloud inference, paid API, subscription, account, advertisement, analytics or backend.
- Candidate profile, progress, drafts, mock records, model files and recordings remain on the device.
- Model files are not bundled in the APK. Download them separately and import them through **Profil → Modèles locaux**.
- Once model files and an offline French TTS voice are installed, learning, mock exams, ASR, local AI feedback and speech playback operate without an internet connection.

See [`docs/MODEL_SETUP.md`](docs/MODEL_SETUP.md) before importing model files. The app validates file identity by extension, size and basic format signature; it does not cryptographically authenticate the publisher or all tensor data.

## Build

Requirements:

- JDK 17.
- Android SDK Platform 37.1 and Build Tools 36.0.0.
- Android Studio compatible with AGP 9.4.1.

Install the matching SDK packages with `sdkmanager --install "platforms;android-37.1" "build-tools;36.0.0" "platform-tools"`. Android 37 platform package IDs include the minor version; `platforms;android-37` is not a valid package.
- An arm64-v8a Android device running API 26 or later for the current native AI runtime.

The repository includes `./gradlew` and `gradlew.bat`. These are small self-bootstrapping launchers, not the standard Gradle Wrapper JAR: they download the pinned Gradle 9.9.3 binary distribution, verify the official SHA-256 published by Gradle, cache it under `GRADLE_USER_HOME`, then execute it. First use requires network access to obtain Gradle. Subsequent builds use the cached distribution. The Android app itself still has no internet permission.

Unix/macOS:

```bash
./gradlew --version
python3 scripts/verify_project.py
./gradlew clean testDebugUnitTest lintDebug lintRelease assembleDebug assembleRelease
```

Windows PowerShell / Command Prompt:

```bat
gradlew.bat --version
python scripts\verify_project.py
gradlew.bat clean testDebugUnitTest lintDebug lintRelease assembleDebug assembleRelease
```

Debug APK:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Unsigned release APK:

```text
app/build/outputs/apk/release/app-release-unsigned.apk
```

The unsigned release APK is for CI validation only. Create a signed production APK/AAB from a tagged commit using a user-managed keystore. Never commit signing credentials.

## CI

GitHub Actions runs the static repository policy verifier, provisions JDK and Android SDK, invokes the checksum-verified Gradle launcher, runs unit tests and lint, assembles debug and unsigned release APKs, inspects merged APK permissions for `INTERNET`, and uploads APK/report artifacts.

A green workflow is required before claiming the APK is build-verified. Physical-device testing remains required before claiming it is device-verified.

## Verification status

V3 source, documentation, static checks and platform-independent domain tests are included in this delivery. This authoring environment has no Android SDK/Gradle install and no network resolution for downloading build dependencies; therefore the full Gradle Android build and physical-device tests could not be executed here. The first GitHub Actions run is the authoritative Android build gate. See [`docs/PROGRESS.md`](docs/PROGRESS.md) and [`docs/V3_ACCEPTANCE.md`](docs/V3_ACCEPTANCE.md).

## Project documentation

| Document | Purpose |
|---|---|
| [`docs/PRODUCT_REQUIREMENTS.md`](docs/PRODUCT_REQUIREMENTS.md) | Product scope and requirements |
| [`docs/IMPLEMENTATION_PLAN.md`](docs/IMPLEMENTATION_PLAN.md) | Three deliveries and their acceptance gates |
| [`docs/PROGRESS.md`](docs/PROGRESS.md) | Implemented work, validation evidence and remaining release gates |
| [`docs/PROJECT_MANIFEST.txt`](docs/PROJECT_MANIFEST.txt) | SHA-256 inventory of source and documentation files |
| [`docs/V1_ACCEPTANCE.md`](docs/V1_ACCEPTANCE.md) | Core learning acceptance |
| [`docs/V2_ACCEPTANCE.md`](docs/V2_ACCEPTANCE.md) | Local AI and voice acceptance |
| [`docs/V3_ACCEPTANCE.md`](docs/V3_ACCEPTANCE.md) | Mock exam and release-hardening acceptance |
| [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) | Source layout and data flow |
| [`docs/OFFLINE_AI.md`](docs/OFFLINE_AI.md) | Local inference/audio/privacy constraints |
| [`docs/MODEL_SETUP.md`](docs/MODEL_SETUP.md) | Model import and compatibility |
| [`docs/AI_MODEL_CATALOG.md`](docs/AI_MODEL_CATALOG.md) | Runtime/model licence catalogue |
| [`docs/DECISIONS.md`](docs/DECISIONS.md) | Architecture decisions and pinned toolchain |
| [`docs/rules/`](docs/rules/) | TCF Canada and TCF tout public profile rules and official references |
| [`CHANGELOG.md`](CHANGELOG.md) | Version history |

## Contributing

See [`CONTRIBUTING.md`](CONTRIBUTING.md). Preserve the no-network app policy, keep exam details in profile configuration, test deterministic domain rules, and do not add an institution/programme acceptance catalogue.
