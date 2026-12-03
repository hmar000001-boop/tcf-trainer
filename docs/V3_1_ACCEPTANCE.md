# V3.1 acceptance — system insets and curated model acquisition

## Approved scope

- Correct Android edge-to-edge spacing at status bars, display cutouts and safe drawing areas on phones and tablets.
- Preserve the Android Storage Access Framework manual model-import path.
- Add a curated Hugging Face download catalogue: Qwen3 1.7B Q4_K_M and multilingual Whisper Tiny/Base/Small only.
- Permit Internet access only for explicit pinned model-file downloads; no cloud inference, account, arbitrary repository search, model upload or learner-data transfer.

## System insets

- [x] `MainActivity` enables edge-to-edge compatibly.
- [x] The custom application top bar uses top and horizontal `WindowInsets.safeDrawing` insets rather than a hardcoded status-bar height; its surface paints behind the status bar.
- [x] First-run and settings onboarding screens use safe drawing insets on all edges.
- [x] The loading screen avoids system bars and cutouts.
- [ ] Physical test with a centered/punch-hole camera, a display cutout, gesture navigation and three-button navigation.
- [ ] Landscape phone and tablet, split screen and large text visual review.

## Hugging Face catalogue and download

- [x] Four reviewed catalogue entries only; each entry pins a 40-character repository commit, source filename, licence and 64-character SHA-256.
- [x] Download URLs are generated from catalogue constants; arbitrary repository names, branches or URLs are not accepted.
- [x] HTTPS only; redirects are manually followed (maximum five) and every hop is validated against Hugging Face or `hf.co` file-delivery host families.
- [x] Requests contain no candidate content, credentials, tokens or cookies.
- [x] Downloads start only from the candidate's explicit action.
- [x] Unmetered connections are accepted by default; metered connections require a confirmation dialog.
- [x] Downloads write directly to private `noBackupFilesDir/models` staging files.
- [x] HTTP Range resume preserves partial data after cancellation/network loss/process interruption; a coroutine-cancellation hook disconnects an in-flight socket to release the staging file promptly.
- [x] A 64 MiB free-space reserve and per-model maximum sizes are enforced while streaming.
- [x] Full SHA-256 and GGUF/GGML file-format checks complete before the staged download can replace an installed model.
- [x] The previous model remains installed if download, checksum or promotion fails.
- [x] The original manual SAF import option remains available.
- [x] Removing a model removes its partial catalogue downloads too.
- [ ] Real network test for each catalogue entry on Wi-Fi and mobile data, including pause/cancel/resume and checksum failure.
- [ ] Verify Hugging Face redirect hosts and byte-range behaviour on supported Android versions and networks.
- [ ] Confirm a metered-network confirmation is displayed and can be cancelled.

## Offline/privacy checks

- [x] Manifest declares only `RECORD_AUDIO`, `INTERNET` and `ACCESS_NETWORK_STATE`.
- [x] Static policy checks confine HTTP transport to `ModelDownloader`, URL validation to `ModelDownloadPolicy`, and metering inspection to `ModelDownloadNetworkStatus`.
- [x] Cleartext HTTP remains disabled.
- [x] No cloud AI service, login, token, analytics, advertising, upload or synchronization endpoint added.
- [ ] Airplane-mode end-to-end test after installing Qwen and Whisper models.
- [ ] Verify local inference, transcription and French TTS produce no network requests on a physical device.

## Build and device release gates

- [x] Unit tests added for the curated catalogue, immutable revision format, SHA-256 metadata, local SHA-256 calculation and allowed/rejected redirect URL policies. Eighteen focused model/catalogue/validator test methods passed in a host JUnit-compatible runner; the full Gradle suite remains pending.
- [x] Repository verifier updated for scoped network permissions and new source contracts.
- [ ] `./gradlew clean testDebugUnitTest lintDebug lintRelease assembleDebug assembleRelease` passes on GitHub Actions.
- [ ] APK installs and runs on a 4 GB arm64 phone, a 6–8 GB arm64 phone and a tablet.
- [ ] Model download/import/replacement/removal passes real-device tests.
- [ ] Memory, storage and slow-network behaviour measured and recorded.

## Known limitations

- Downloads run in the foreground model-manager screen. The app does not use a foreground service or WorkManager; if Android kills the process, the next foreground download attempt resumes the partial file if Android has retained it.
- SHA-256 protects curated downloads against corruption or an unexpected file revision. Manually imported files receive format checks only.
- Curated source licence statements reflect the reviewed Hugging Face model cards; recheck them before any redistribution or catalogue change.
- Static tests and repository verification do not replace GitHub Android build evidence or physical-device network testing.
