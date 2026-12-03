#!/usr/bin/env python3
"""Static release-policy and repository-consistency checks for TCF Trainer V3.1."""

from __future__ import annotations

import hashlib
import re
import sys
import tomllib
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ANDROID_NS = "{http://schemas.android.com/apk/res/android}"
EXPECTED_PROFILE_IDS = {"tcf-canada", "tcf-tout-public"}
GRADLE_VERSION = "9.9.3"
GRADLE_SHA256 = "4f2135b741f272acc88c168a52202a0a63fceee0cd61ee753da79694cd2b1e4b"
REQUIRED_DOCS = [
    "README.md",
    "CHANGELOG.md",
    "CONTRIBUTING.md",
    "docs/IMPLEMENTATION_PLAN.md",
    "docs/V1_ACCEPTANCE.md",
    "docs/V2_ACCEPTANCE.md",
    "docs/V3_ACCEPTANCE.md",
    "docs/MODEL_SETUP.md",
    "docs/AI_MODEL_CATALOG.md",
    "docs/V3_1_ACCEPTANCE.md",
    "docs/OFFLINE_AI.md",
    "docs/PROGRESS.md",
    "docs/ARCHITECTURE.md",
    "docs/DECISIONS.md",
    "docs/rules/README.md",
    "docs/rules/SOURCES.md",
    "docs/rules/profile-contract.md",
    "docs/rules/tcf-canada.md",
    "docs/rules/tcf-tout-public.md",
]


def fail(message: str) -> None:
    print(f"FAIL: {message}", file=sys.stderr)
    raise SystemExit(1)


def read(relative_path: str) -> str:
    try:
        return (ROOT / relative_path).read_text(encoding="utf-8")
    except OSError as error:
        fail(f"Cannot read {relative_path}: {error}")


def main() -> None:
    manifest_path = ROOT / "app/src/main/AndroidManifest.xml"
    try:
        manifest = ET.parse(manifest_path).getroot()
    except (ET.ParseError, OSError) as error:
        fail(f"Android manifest cannot be parsed: {error}")

    permissions = {
        item.attrib.get(ANDROID_NS + "name", "")
        for item in manifest.findall("uses-permission")
    }
    expected_permissions = {
        "android.permission.RECORD_AUDIO",
        "android.permission.INTERNET",
        "android.permission.ACCESS_NETWORK_STATE",
    }
    if permissions != expected_permissions:
        fail(
            "The app manifest must declare exactly RECORD_AUDIO plus the two scoped "
            f"model-download permissions; found {sorted(permissions)}"
        )

    for resource_path in (ROOT / "app/src/main/res").rglob("*.xml"):
        try:
            ET.parse(resource_path)
        except ET.ParseError as error:
            fail(f"Android resource XML is invalid ({resource_path.relative_to(ROOT)}): {error}")

    tts_query = manifest.find("queries/intent/action")
    if tts_query is None or tts_query.attrib.get(ANDROID_NS + "name") != "android.intent.action.TTS_SERVICE":
        fail("Manifest must declare the Android TTS service query")

    exam_source = ROOT / "app/src/main/java/org/tcftrainer/app/exam"
    profile_sources = "\n".join(
        path.read_text(encoding="utf-8")
        for path in exam_source.glob("*Profile.kt")
    )
    actual_ids = set(re.findall(r'id\s*=\s*"(tcf-[a-z-]+)"', profile_sources))
    if actual_ids != EXPECTED_PROFILE_IDS:
        fail(f"Exam profile registry mismatch: expected {EXPECTED_PROFILE_IDS}, found {actual_ids}")

    app_sources = "\n".join(
        path.read_text(encoding="utf-8")
        for path in (ROOT / "app/src/main/java").rglob("*.kt")
    )
    for field in (
        "acceptedExamVersion",
        "minimumAdmissionScore",
        "institutionAcceptance",
        "programmeAcceptance",
    ):
        if field in app_sources:
            fail(f"Out-of-scope admissions field found in app source: {field}")

    for package_name in (
        "okhttp3.",
        "retrofit2.",
        "io.ktor.client.",
        "com.google.firebase.",
        "com.amplitude.",
        "com.mixpanel.",
    ):
        if package_name in app_sources:
            fail(f"Offline/no-analytics policy violation: {package_name}")

    version_catalog_path = ROOT / "gradle/libs.versions.toml"
    try:
        with version_catalog_path.open("rb") as stream:
            versions = tomllib.load(stream)
    except (OSError, tomllib.TOMLDecodeError) as error:
        fail(f"Version catalog is invalid: {error}")
    version_values = versions.get("versions", {})
    expected_versions = {
        "agp": "9.4.1",
        "gradle": GRADLE_VERSION,
        "kotlin": "2.5.0",
        "composeBom": "2026.11.01",
        "datastore": "1.3.0",
        "activityCompose": "1.13.0",
        "llamaAndroid": "0.1.1",
        "whisperAndroid": "1.0.0",
    }
    for name, expected in expected_versions.items():
        if version_values.get(name) != expected:
            fail(f"Expected pinned {name} version {expected}, found {version_values.get(name)!r}")
    if "+" in " ".join(str(value) for value in version_values.values()):
        fail("Dynamic '+' dependency versions are not allowed")
    plugins = versions.get("plugins", {})
    if "kotlin-android" in plugins or "org.jetbrains.kotlin.android" in str(plugins):
        fail("AGP built-in Kotlin is used; the legacy kotlin-android plugin must not be applied")

    app_build = read("app/build.gradle.kts")
    if not re.search(r"compileSdk\s*\{\s*version\s*=\s*release\(37\)\s*\{\s*minorApiLevel\s*=\s*1", app_build, re.S):
        fail("Compose 1.13 requires compileSdk 37.1")
    if not re.search(r"minSdk\s*=\s*26", app_build) or not re.search(r"targetSdk\s*=\s*36", app_build):
        fail("Expected minSdk 26 and targetSdk 36")
    if "kotlinOptions" in app_build:
        fail("AGP built-in Kotlin must not use the legacy android.kotlinOptions DSL")
    if not re.search(r"versionCode\s*=\s*4", app_build) or 'versionName = "3.1.0"' not in app_build:
        fail("V3.1 must use Android versionCode 4 and versionName 3.1.0")
    if 'abiFilters += setOf("arm64-v8a")' not in app_build:
        fail("The V2 native inference artifacts require an explicit arm64-v8a ABI filter")
    if "libs.llama.android" not in app_build or "libs.whisper.android" not in app_build:
        fail("Both pinned offline native inference libraries must be included")

    # The repository launcher downloads a pinned Gradle release and checks its independently
    # published SHA-256 before extraction. It does not commit the binary Gradle Wrapper JAR.
    launcher = read("gradlew")
    windows_launcher = read("gradlew.bat")
    for label, content in (("gradlew", launcher), ("gradlew.bat", windows_launcher)):
        if GRADLE_VERSION not in content or GRADLE_SHA256 not in content:
            fail(f"{label} is missing the pinned Gradle version/checksum")
    if "sha256sum" not in launcher or "shasum -a 256" not in launcher:
        fail("Unix Gradle launcher must verify the downloaded archive with SHA-256")
    if "Get-FileHash -Algorithm SHA256" not in windows_launcher:
        fail("Windows Gradle launcher must verify the downloaded archive with SHA-256")
    if 'exec "$GRADLE_BIN"' in launcher or '"$GRADLE_BIN" --no-daemon "$@"' not in launcher:
        fail("Unix Gradle launcher must return from Gradle so its bootstrap-lock cleanup trap executes")
    if not (ROOT / "gradlew").stat().st_mode & 0o111:
        fail("gradlew must be executable")

    ci_workflow = read(".github/workflows/android-ci.yml")
    for required_ci_value in (
        "platforms;android-37.1",
        "build-tools;36.0.0",
        "./gradlew clean testDebugUnitTest lintDebug lintRelease assembleDebug assembleRelease",
        "Verify merged APK networking permissions are narrowly scoped",
        "android.permission.INTERNET",
        "android.permission.ACCESS_NETWORK_STATE",
        "android.permission.RECORD_AUDIO",
        "EXPECTED_PERMISSIONS",
    ):
        if required_ci_value not in ci_workflow:
            fail(f"GitHub Actions workflow is missing required build configuration: {required_ci_value}")

    for relative_path in REQUIRED_DOCS:
        if not (ROOT / relative_path).is_file():
            fail(f"Required documentation is missing: {relative_path}")

    required_sources = [
        "app/src/main/java/org/tcftrainer/app/ai/LocalTutorEngine.kt",
        "app/src/main/java/org/tcftrainer/app/ai/LocalWhisperTranscriber.kt",
        "app/src/main/java/org/tcftrainer/app/audio/LocalWavRecorder.kt",
        "app/src/main/java/org/tcftrainer/app/ui/screens/CoachScreen.kt",
        "app/src/main/java/org/tcftrainer/app/ui/screens/ModelManagerScreen.kt",
        "app/src/main/java/org/tcftrainer/app/model/ModelCatalog.kt",
        "app/src/main/java/org/tcftrainer/app/model/ModelDownloader.kt",
        "app/src/main/java/org/tcftrainer/app/model/ModelDownloadPolicy.kt",
        "app/src/main/java/org/tcftrainer/app/model/ModelDownloadNetwork.kt",
        "app/src/main/java/org/tcftrainer/app/mock/MockExamDomain.kt",
        "app/src/main/java/org/tcftrainer/app/mock/MockExamQuestionBank.kt",
        "app/src/main/java/org/tcftrainer/app/mock/MockExamPersistenceCodec.kt",
        "app/src/main/java/org/tcftrainer/app/mock/MockExamFeedbackBuilder.kt",
        "app/src/main/java/org/tcftrainer/app/ui/screens/MockExamScreen.kt",
    ]
    for relative_path in required_sources:
        if not (ROOT / relative_path).is_file():
            fail(f"Required V2/V3 implementation source is missing: {relative_path}")

    # Network access is deliberately confined to the curated model downloader and
    # the connectivity classifier. Do not introduce general-purpose HTTP clients.
    downloader_path = "app/src/main/java/org/tcftrainer/app/model/ModelDownloader.kt"
    network_status_path = "app/src/main/java/org/tcftrainer/app/model/ModelDownloadNetwork.kt"
    policy_path = "app/src/main/java/org/tcftrainer/app/model/ModelDownloadPolicy.kt"
    for path in (ROOT / "app/src/main/java").rglob("*.kt"):
        source = path.read_text(encoding="utf-8")
        relative = path.relative_to(ROOT).as_posix()
        if relative not in (downloader_path, policy_path) and any(
            token in source for token in ("HttpURLConnection", "java.net.", "openConnection()", "Socket(")
        ):
            fail(f"Network transport is only allowed in {downloader_path} and URL policy in {policy_path}: {relative}")
        if relative != network_status_path and any(
            token in source for token in ("ConnectivityManager", "NetworkCapabilities")
        ):
            fail(f"Network-state inspection is only allowed in {network_status_path}: {relative}")

    catalog = read("app/src/main/java/org/tcftrainer/app/model/ModelCatalog.kt")
    downloader = read(downloader_path)
    download_policy = read(policy_path)
    download_network = read(network_status_path)
    model_store = read("app/src/main/java/org/tcftrainer/app/model/ModelStore.kt")
    expected_catalogue = {
        "qwen3-1-7b-q4-k-m",
        "whisper-tiny",
        "whisper-base",
        "whisper-small",
    }
    catalogue_ids = set(re.findall(r'id = "([a-z0-9-]+)"', catalog))
    if not expected_catalogue.issubset(catalogue_ids) or len(catalogue_ids & expected_catalogue) != 4:
        fail("V3.1 catalogue must contain exactly the four approved Qwen/Whisper model IDs")
    for required_token in (
        "QWEN_REVISION",
        "WHISPER_REVISION",
        "daeb8e2d528a760970442092f6bf1e55c3b659eb",
        "fb5ed9369c26eaf08392504d8446da431e0fffb9",
        "d2387ca2dbfee2ffabce7120d3770dadca0b293052bc2f0e138fdc940d9bc7b5",
        "be07e048e1e599ad46341c8d2a135645097a538221678b7acdd1b1919c6e1b21",
        "60ed5bc3dd14eea856493d334349b405782ddcaf0028d4b5df4088345fba2efe",
        "1be3a9b2063867b937e64e2ec7483364a79917e157fa98c5d94b5c1fffea987b",
        "https://huggingface.co/$repository/resolve/$revision/$fileName?download=true",
        "fun isCurated(entry: ModelCatalogEntry)",
    ):
        if required_token not in catalog:
            fail(f"Curated model catalogue metadata/allow-list is incomplete: {required_token}")
    if re.search(r"ggml-[a-z]+\.en\.bin", catalog, re.IGNORECASE):
        fail("English-only Whisper models must not appear in the curated French catalogue")

    for required_token in (
        "instanceFollowRedirects = false",
        "openFollowingAllowedRedirects",
        "MAX_REDIRECTS = 5",
        "connection.getHeaderField(\"Location\")",
        "Range",
        "currentCoroutineContext().ensureActive()",
        "invokeOnCompletion(",
        "onCancelling = true",
        "connection.disconnect()",
        "ModelDownloadPolicy.isAllowedUrl(target)",
        "Accept-Encoding",
    ):
        if required_token not in downloader:
            fail(f"Curated downloader security/resume contract is missing: {required_token}")
    for required_token in (
        'url.protocol.equals("https", ignoreCase = true)',
        'host == "huggingface.co"',
        'host.endsWith(".huggingface.co")',
        'host == "hf.co"',
        'host.endsWith(".hf.co")',
        'url.userInfo == null',
        'url.port == -1 || url.port == 443',
    ):
        if required_token not in download_policy:
            fail(f"Hugging Face redirect host policy is incomplete: {required_token}")
    for required_token in ("ConnectivityManager", "isActiveNetworkMetered", "NET_CAPABILITY_INTERNET"):
        if required_token not in download_network:
            fail(f"Metered/offline download gating is incomplete: {required_token}")
    for required_token in ("noBackupFilesDir", "downloadStagingFile", "ModelFileValidator.sha256", "promoteValidatedFile"):
        if required_token not in model_store:
            fail(f"Private model download installation contract is incomplete: {required_token}")
    if "INTERNET" not in read("app/src/main/AndroidManifest.xml"):
        fail("The manifest must include INTERNET for explicit model downloads")
    if "ACCESS_NETWORK_STATE" not in read("app/src/main/AndroidManifest.xml"):
        fail("The manifest must include ACCESS_NETWORK_STATE for mobile-data confirmation")

    activity = read("app/src/main/java/org/tcftrainer/app/MainActivity.kt")
    app_ui = read("app/src/main/java/org/tcftrainer/app/ui/TcfTrainerApp.kt")
    if "enableEdgeToEdge()" not in activity:
        fail("MainActivity must enable Android edge-to-edge rendering")
    top_bar = app_ui.split("private fun AppTopBar()", 1)[-1].split("@Composable", 1)[0]
    if not re.search(
        r"Row\(\s*modifier = Modifier\.fillMaxWidth\(\)\s*\.windowInsetsPadding\(WindowInsets\.safeDrawing\.only\(WindowInsetsSides\.Top\s*\+\s*WindowInsetsSides\.Horizontal\)\)",
        top_bar,
        re.S,
    ):
        fail("The top-bar content must consume safeDrawing top insets inside its background surface")
    if "windowInsetsPadding(WindowInsets.safeDrawing)" not in app_ui:
        fail("Onboarding and loading screens must respect safe drawing insets")

    for token in (
        "Llama.loadModel",
        "Llama.complete",
        "Whisper.loadModel",
        "Whisper.transcribe",
        "Whisper.releaseModel",
    ):
        if token not in app_sources:
            fail(f"V2 local AI integration is incomplete: {token}")

    validator = read("app/src/main/java/org/tcftrainer/app/model/ModelFileValidator.kt")
    if "'l'.code.toByte(), 'm'.code.toByte(), 'g'.code.toByte(), 'g'.code.toByte()" not in validator:
        fail("Whisper GGML magic must be validated in little-endian file order (lmgg)")

    model_store = read("app/src/main/java/org/tcftrainer/app/model/ModelStore.kt")
    model_kind = read("app/src/main/java/org/tcftrainer/app/model/ModelKind.kt")
    if "backupFileName" not in model_kind or "temporaryFileName" not in model_kind:
        fail("ModelKind must define extension-preserving import and backup filenames")
    if "kind.backupFileName" not in model_store or "kind.temporaryFileName" not in model_store:
        fail("ModelStore must use the import/backup filename contract")
    if "recoverInterruptedImports()" not in model_store or "suspend fun prepare()" not in model_store:
        fail("ModelStore must expose asynchronous recovery before presenting installed models")
    model_manager = read("app/src/main/java/org/tcftrainer/app/ui/screens/ModelManagerScreen.kt")
    if "store.prepare()" not in model_manager or "preparing" not in model_manager:
        fail("Model manager must wait for IO model-recovery before enabling import/remove actions")

    coach_screen = read("app/src/main/java/org/tcftrainer/app/ui/screens/CoachScreen.kt")
    if "LazyColumn(" in coach_screen:
        fail("CoachScreen is already vertically scrollable; do not nest a LazyColumn in it")
    if "WordCounter.count(writingText)" not in coach_screen:
        fail("AI writing review must include the app-side word count")
    prompt_source = read("app/src/main/java/org/tcftrainer/app/ai/CoachDomain.kt")
    for token in ("task.minWords", "task.maxWords", "wordCount"):
        if token not in prompt_source:
            fail(f"AI writing prompt is missing task-specific word-range information: {token}")

    coroutine_results = read("app/src/main/java/org/tcftrainer/app/util/CoroutineResults.kt")
    if "catch (cancelled: CancellationException)" not in coroutine_results:
        fail("Suspend UI operations must preserve coroutine cancellation")
    recorder = read("app/src/main/java/org/tcftrainer/app/audio/LocalWavRecorder.kt")
    if "cleanupStaleRecordings()" not in recorder or "scheduleFileCleanup" not in recorder:
        fail("Audio recorder must clean stale files and perform teardown off the UI thread")
    if "appContext.checkSelfPermission(Manifest.permission.RECORD_AUDIO)" not in recorder:
        fail("Audio recorder must independently check RECORD_AUDIO immediately before AudioRecord construction")
    if "PackageManager.PERMISSION_GRANTED" not in recorder or "MICROPHONE_PERMISSION_MESSAGE" not in recorder:
        fail("Audio recorder must reject missing microphone permission with a recoverable message")
    if "catch (error: SecurityException)" not in recorder:
        fail("Audio recorder must handle permission revocation races around AudioRecord access")
    for screen_path in (
        "app/src/main/java/org/tcftrainer/app/ui/screens/CoachScreen.kt",
        "app/src/main/java/org/tcftrainer/app/ui/screens/MockExamScreen.kt",
    ):
        if "LocalWavRecorder(context," not in read(screen_path):
            fail(f"{screen_path} must provide application context to the guarded audio recorder")

    mock_domain = read("app/src/main/java/org/tcftrainer/app/mock/MockExamDomain.kt")
    question_bank = read("app/src/main/java/org/tcftrainer/app/mock/MockExamQuestionBank.kt")
    persistence = read("app/src/main/java/org/tcftrainer/app/mock/MockExamPersistenceCodec.kt")
    feedback = read("app/src/main/java/org/tcftrainer/app/mock/MockExamFeedbackBuilder.kt")
    for token in (
        "normalizeAfterResume",
        "sectionDeadlineEpochMillis",
        "MAX_ANSWER_CHARS",
        "MockExamReadinessEngine",
        "MockExamScorer",
        "navigateToItem",
        "setFlagged",
        "flaggedItemIds",
    ):
        if token not in mock_domain:
            fail(f"V3 mock engine contract is missing: {token}")
    if "stimulus.isNotBlank()" not in mock_domain and "stimulus.isNotBlank()" not in question_bank:
        fail("Question validation must reject an empty stimulus")
    if "includeOptionalModules" not in mock_domain or "CONSISTENT_OBJECTIVE_EVIDENCE" not in mock_domain:
        fail("Mock readiness/profile handling is incomplete")
    for token in ("CHECKPOINT_VERSION_V1", "CHECKPOINT_VERSION_V2", "CHECKPOINT_VERSION_V3", "RESULT_VERSION_V1", "RESULT_VERSION_V2", "MAX_SERIALIZED_CHARS"):
        if token not in persistence:
            fail(f"V3 persistence compatibility is missing: {token}")
    for token in ("prononciation", "note officielle", "transcription"):
        if token not in feedback.lower():
            fail(f"Mock teacher feedback must declare oral/scoring limitations: {token}")
    mock_screen = read("app/src/main/java/org/tcftrainer/app/ui/screens/MockExamScreen.kt")
    for token in ("systemPrompt", "FilterChip", "showSubmitSectionDialog", "Navigation des questions", "Soumettre l'épreuve"):
        if token not in mock_screen:
            fail(f"Mock exam navigation/review workflow is missing: {token}")
    # Guard imports used by the mock-exam Compose screen. These APIs live in
    # saveable runtime and foundation respectively; wrong-package imports can
    # make the subsequent delegate/operator diagnostics look unrelated.
    if "import androidx.compose.runtime.saveable.rememberSaveable" not in mock_screen:
        fail("MockExamScreen must import rememberSaveable from androidx.compose.runtime.saveable")
    if "import androidx.compose.runtime.rememberSaveable" in mock_screen:
        fail("MockExamScreen contains an invalid rememberSaveable import")
    if "import androidx.compose.foundation.horizontalScroll" not in mock_screen:
        fail("MockExamScreen must import horizontalScroll from androidx.compose.foundation")

    # Reject stale V1/V2 copy in the current V3 UI and validate the embedded source manifest.
    ui_sources = "\n".join(
        path.read_text(encoding="utf-8")
        for path in (ROOT / "app/src/main/java/org/tcftrainer/app/ui").rglob("*.kt")
    )
    for stale_copy in ("sera disponible en V2", "seront ajoutés en V2", "Version 2 ·"):
        if stale_copy in ui_sources:
            fail(f"Stale V1/V2 user-facing copy remains in V3 UI: {stale_copy}")

    manifest_lines = read("docs/PROJECT_MANIFEST.txt").splitlines()
    if len(manifest_lines) < 4 or not manifest_lines[0].startswith("TCF Trainer — V3"):
        fail("Project manifest is missing or has the wrong delivery version")
    manifest_entries = {}
    for line in manifest_lines[4:]:
        match = re.fullmatch(r"([0-9a-f]{64})  (.+)", line)
        if not match:
            fail(f"Invalid source manifest entry: {line}")
        manifest_entries[match.group(2)] = match.group(1)
    actual_files = {}
    excluded_dirs = {".git", ".gradle", ".idea", "build"}
    excluded_suffixes = {".apk", ".aab", ".jks", ".keystore"}
    for path in ROOT.rglob("*"):
        if not path.is_file() or path.relative_to(ROOT).as_posix() == "docs/PROJECT_MANIFEST.txt":
            continue
        relative = path.relative_to(ROOT)
        if path.name == "local.properties" or path.suffix in excluded_suffixes:
            continue
        if any(part in excluded_dirs for part in relative.parts):
            continue
        actual_files[relative.as_posix()] = hashlib.sha256(path.read_bytes()).hexdigest()
    if actual_files != manifest_entries:
        missing = sorted(set(actual_files) - set(manifest_entries))
        extra = sorted(set(manifest_entries) - set(actual_files))
        mismatched = sorted(path for path in set(actual_files) & set(manifest_entries) if actual_files[path] != manifest_entries[path])
        fail(f"Project manifest mismatch; missing={missing[:5]}, extra={extra[:5]}, changed={mismatched[:5]}")

    test_count = sum(path.read_text(encoding="utf-8").count("@Test") for path in (ROOT / "app/src/test").rglob("*.kt"))
    if test_count < 75:
        fail(f"Expected at least 75 unit tests, found {test_count}")

    readme = read("README.md")
    if "TCF Trainer V3" not in readme or "./gradlew" not in readme:
        fail("README must describe V3 and the self-bootstrapping Gradle launcher")
    changelog = read("CHANGELOG.md")
    if "## 3.0.0" not in changelog or "## 3.1.0" not in changelog:
        fail("Changelog must retain the V3 release and include V3.1.0")

    print("PASS: exactly scoped permissions, TTS discovery and valid Android resources")
    print("PASS: exactly two exam profiles; no institution/programme acceptance catalogue or network SDK")
    print("PASS: pinned AGP/Kotlin/Gradle/Compose/AI dependencies and arm64 native runtime")
    print("PASS: SHA-256 verified Gradle bootstrap for Unix and Windows")
    print("PASS: V2 local AI/ASR/audio lifecycle and V3 mock/timer/scoring/readiness/persistence contracts")
    print("PASS: V3.1 safe-area, curated Hugging Face download and offline inference contracts")
    print("PASS: V3.1 user-facing copy is current and source manifest SHA-256 entries match")
    print(f"PASS: {test_count} JUnit test methods discovered; V3.1 repository metadata is consistent")


if __name__ == "__main__":
    main()
