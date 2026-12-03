# Sources and Verification Register

Research snapshot: **2026-12-02**. Official specifications can change; re-check every linked FEI document before a release.

## Official exam sources

1. France Éducation international, **TCF Canada**: https://www.france-education-international.fr/test/tcf-canada
   - Four compulsory tests: listening 39/35 min; reading 39/60 min; writing 3 tasks/60 min; speaking 3 tasks/12 min.
2. France Éducation international, **TCF tout public**: https://www.france-education-international.fr/test/tcf-tout-public
   - Compulsory: listening 29/25 min; language structures 18/15 min; reading 29/45 min.
   - Optional: writing 3 tasks/60 min; speaking 3 tasks/12 min.
   - Computer mode note: 91 displayed QCM items, including 15 unscored experimental items.
3. France Éducation international, **TCF candidate handbook**: https://www.france-education-international.fr/document/manuel-candidat-tcf-en
4. France Éducation international, **TCF sample examinations**: https://www.france-education-international.fr/test/exemples-epreuves-tcf

## Technical sources used for the starter version pins

1. Android Gradle Plugin release notes / compatibility: https://developer.android.com/build/releases/agp-9-4-0-release-notes
2. Android Gradle Plugin and required Gradle versions: https://developer.android.com/build/releases/about-agp
3. Compose BOM: https://developer.android.com/develop/ui/compose/bom
4. Compose compiler plugin setup: https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler
5. Gradle on GitHub Actions: https://docs.gradle.org/current/userguide/github-actions.html
6. AGP built-in Kotlin migration guide: https://developer.android.com/build/migrate-to-built-in-kotlin
7. Android API / AGP compatibility and minor compile SDK levels: https://developer.android.com/build/releases/about-agp
8. Kotlin 2.5.0 release and Gradle compatibility: https://kotlinlang.org/docs/whatsnew25.html
9. Android SDK setup action: https://github.com/android-actions/setup-android
10. GitHub Actions Java setup: https://github.com/actions/setup-java
11. GitHub checkout action: https://github.com/actions/checkout

## Planned model/audio sources (licence review required before distribution)

1. llama.cpp: https://github.com/ggml-org/llama.cpp
2. Qwen model family: https://huggingface.co/Qwen
3. whisper.cpp: https://github.com/ggml-org/whisper.cpp
4. sherpa-onnx: https://github.com/k2-fsa/sherpa-onnx
5. Mozilla Common Voice: https://commonvoice.mozilla.org/en/datasets

The app must keep a per-asset model card/licence register. The presence of a public repository or downloadable weight file does not itself establish that a specific model, tokenizer, voice or dataset can be redistributed in the application.
