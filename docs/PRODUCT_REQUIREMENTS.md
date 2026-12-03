# Product requirements — TCF Trainer

**Current delivery:** V3 final preparation product  
**Initial profiles:** TCF Canada and TCF tout public  
**Platform:** Android phones and tablets

## Product promise

A completely free, offline French-learning app that evaluates a candidate's starting point and guides their preparation with an adaptive programme for one supported TCF exam profile.

## Non-negotiable product rules

1. Free: no subscription, ads, paid model API or mandatory account.
2. Offline-first: V1 originally had no `INTERNET` permission. V3.1 declares it for explicitly requested, pinned model-file downloads; Android's permission is app-wide, so the restriction is architectural and CI-enforced rather than an OS per-feature sandbox. Model inference, speech processing and learner-data features stay on-device.
3. Privacy: candidate profile, writing drafts and progress remain in app-private storage.
4. Exam scope: exactly TCF Canada and TCF tout public in the initial release.
5. Extensibility: new exam versions implement the common exam-profile contract.
6. No institution/programme acceptance catalogue or admissions data model.
7. No claim that a learning estimate is an official TCF score, certified CEFR level or pass guarantee.
8. Content: official material is referenced for exam rules; distributed practice items are original or separately licensed.

## Candidate experience

### Onboarding

- Choose citizenship preparation (TCF Canada), Québec education preparation (TCF tout public) or personal French learning.
- Select a personal CEFR target (A1–C2) and daily study duration.
- Optionally enter a first name.
- For TCF tout public, decide whether optional writing and speaking modules should be included together in the personal study plan.

The target is a personal learning objective. The app does not convert it into an institutional admission rule or official TCF score.

### Diagnostic

| Profile | Objective questions | Self-assessed skills |
|---|---|---|
| TCF Canada | 4 listening + 4 reading | Writing + speaking |
| TCF tout public | 4 listening + 4 reading + 4 language structures | Writing + speaking, only when optional modules are selected |

The result is skill-specific and confidence-labelled. Four multiple-choice questions per skill are only a short preliminary baseline. Writing and speaking are self-reported in V1; later AI coaching is practice guidance, not an official assessment.

### V1 practice

- Listening: short original announcements/dialogues, local French TTS when a device voice is marked offline, transcript fallback otherwise.
- Reading: original short messages and argumentative texts with comprehension QCM.
- Language structures: grammar and connector QCM. This is a TCF tout public examination component; it can also be supplementary learning in the TCF Canada exercise library.
- Writing: original prompts, local draft saving, word counter, task range and self-review list.
- Speaking: guided oral prompts, duration target and self-review list; no recording or automated feedback yet.

### Study plan

The planner is deterministic and explainable. It prioritizes the greatest gap to the learner's target and low practice accuracy, rotates the remaining skills across days, and selects activities to fit the candidate's daily minute budget (maximum 10 activities). Each recommendation has a reason; the dashboard shows planned minutes versus the available budget.

### V2 local AI and voice

- Candidate can manually import local GGUF and multilingual Whisper files or explicitly download a reviewed, SHA-256-pinned entry from the curated Hugging Face catalogue.
- llama.cpp runs the local examiner and teacher prompts. Examiner mode does not provide in-task coaching; teacher mode provides pedagogical explanations after a task.
- Whisper performs turn-based French audio transcription. The candidate can review/edit text before using it in the conversation.
- Speech output is limited to an installed French Android TTS voice that declares it does not require a network connection. Text remains available without such a voice.
- AI output is indicative practice feedback, not an official score. Audio-level pronunciation claims are not made from transcript-only evaluation.

### V3 timed mocks and readiness

- Both exam profiles have full profile-driven mock plans, section timers, active-section navigation, review flags, section-submit confirmation and local checkpoints.
- TCF tout public writing and speaking are optional modules; required QCM sections cannot be omitted.
- Results include per-skill raw QCM accuracy, writing word counts, candidate productions and prompts, listening playback evidence and optional local teacher feedback.
- Readiness summarizes up to three distinct recent mock attempts with a conservative consistency rule. It is not an official TCF score, CEFR/NCLC conversion or pass guarantee.
- Mock questions are original practice content, not official FEI test items or recordings. Listening uses device TTS, not official audio.

## Functional requirements and delivery

| ID | Requirement | Delivery | Current status |
|---|---|---|---|
| FR-01 | Select TCF Canada or TCF tout public | V1 | Implemented |
| FR-02 | Inspect sections, counts, durations and optional status | V1 | Implemented |
| FR-03 | Store learner goal, personal target and daily minutes locally | V1 | Implemented |
| FR-04 | Run short profile-aware listening/reading/structures diagnostic | V1 | Implemented |
| FR-05 | Capture writing/speaking self-assessment independently | V1 | Implemented; AI practice feedback added in V2 |
| FR-06 | Generate a skill-prioritized daily plan | V1 | Implemented |
| FR-07 | Track quizzes, completion, practice accuracy and writing drafts | V1 | Implemented |
| FR-08 | Guided writing workspace, word range and auto-saved draft | V1 | Implemented |
| FR-09 | Guided speaking prompts without cloud | V1 | Implemented |
| FR-10 | Local AI writing corrections and teacher feedback | V2 | Implemented in source |
| FR-11 | Offline French speech recognition | V2 | Implemented in source; device verification pending |
| FR-12 | Multi-turn local AI examiner conversation | V2 | Implemented in source; device verification pending |
| FR-13 | Offline French speech output through installed Android TTS | V2 | Implemented in source; device verification pending |
| FR-14 | Full timed mock examination for both profiles | V3 | Implemented in source; Android CI/device verification pending |
| FR-15 | Conservative multi-mock readiness evidence without official-score conversion | V3 | Implemented in source; teacher/device validation pending |
| FR-16 | Delete candidate learning data locally | V1 | Implemented |

## Non-functional requirements

| ID | Requirement | Acceptance evidence |
|---|---|---|
| NFR-01 | Android phones and tablets | Responsive Compose navigation; manual device matrix required before release |
| NFR-02 | Minimum Android API 26 | Gradle configuration |
| NFR-03 | Core learning and all AI inference work without network after model setup | The only network capability is user-initiated download of pinned model files; complete airplane-mode smoke test required |
| NFR-04 | No cloud inference or paid API | Manifest/dependency/CI policy check |
| NFR-05 | Local progress persists | DataStore repository implementation and device relaunch test |
| NFR-06 | UI remains responsive | Non-blocking Flow/Coroutine data operations; real-device profiling pending |
| NFR-07 | Model/voice licensing verified | V2 model-pack review and `AI_MODEL_CATALOG.md` |
| NFR-08 | Accessible typography and controls | Manual accessibility audit in V3 |
| NFR-09 | Exam rules are deterministic and tested | Pure Kotlin profile/diagnostic/planner tests |
| NFR-10 | CI builds, tests and uploads APK | GitHub Actions workflow; first run pending |

## Quality principles

- Strong skills are maintained; weak skills receive more practice.
- Each recommendation explains why it was selected.
- Transcription and language errors must be separated in V2.
- Examiner mode must not teach or correct before an exam task is complete.
- AI feedback is an estimate, never an official result.
- Public access does not imply redistribution rights; no protected TCF booklets/audio are bundled without permission.
