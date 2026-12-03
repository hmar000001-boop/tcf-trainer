# V1 — Acceptance checklist

V1 is the core, non-AI learning delivery. It must provide a coherent, usable offline study loop before local LLM and ASR work begins.

## 1. First launch and learner setup

- [ ] Fresh install opens an understandable, French-first onboarding flow.
- [ ] Candidate can select citizenship, Québec education or a personal learning objective.
- [ ] Citizenship selects TCF Canada; Québec education selects TCF tout public; personal goal can select either profile.
- [ ] Candidate can set an optional name, personal target CEFR level, daily minutes and TCF tout public optional-module preference.
- [ ] When editing preferences, candidate can save changes or cancel without losing the previous profile.
- [ ] Continuing saves the profile locally without account or network access.
- [ ] Relaunch restores the saved profile and opens the dashboard.
- [ ] Changing exam profile invalidates stale diagnostic estimates without deleting unrelated practice history.

## 2. Exam profiles

- [ ] Exactly two profile IDs are registered: `tcf-canada` and `tcf-tout-public`.
- [ ] TCF Canada presents four mandatory sections and 167 total mandatory minutes.
- [ ] TCF Canada grammar/language-structure practice is labelled supplementary and is not treated as an exam section or diagnostic skill.
- [ ] TCF tout public presents three mandatory sections and two optional sections; 85 mandatory and 72 optional minutes.
- [ ] TCF tout public optional speaking/writing can be included or excluded from the learner's daily plan.
- [ ] Unknown IDs are not silently mapped to another exam.
- [ ] No institution/programme acceptance catalogue exists in app code or data.

## 3. Diagnostic

- [ ] TCF Canada diagnostic provides eight original multiple-choice items: four listening and four reading.
- [ ] TCF tout public diagnostic provides twelve original multiple-choice items: four listening, four language-structure and four reading items, following the profile section order.
- [ ] Writing and speaking have separate CEFR self-assessments with learner-friendly descriptors when those skills are included in the selected profile path.
- [ ] Candidate answers all diagnostic questions before seeing results.
- [ ] TCF tout public candidates who disable optional expressive modules can complete the QCM diagnostic without being forced through writing/speaking self-assessment.
- [ ] Candidate can restart the diagnostic from the result screen.
- [ ] Each result is reported per skill, not collapsed into one overall level.
- [ ] Multiple-choice estimates display a low-confidence or indicative label; writing/speaking display self-reported labels.
- [ ] Diagnostic output is not called an official TCF score or a certified CEFR result.
- [ ] Listening item can play only through a device-installed French voice marked as not requiring network; if unavailable, a transcript fallback is offered.
- [ ] Diagnostic and result state survive ordinary app configuration changes; restarting the diagnostic is always possible.

## 4. Daily plan and practice

- [ ] Daily plan is generated locally from the selected exam profile and daily study-time preference.
- [ ] Planned activity minutes never exceed the candidate's daily time budget; the dashboard shows the planned total and selected budget.
- [ ] Diagnosed target-level gaps have priority over stronger skills.
- [ ] The TCF Canada plan can include grammar as supplementary learning without counting it as an official exam section.
- [ ] Low practice accuracy can increase a skill's priority.
- [ ] Remaining skills rotate so writing/speaking do not remain hidden behind the same first activities.
- [ ] Every activity explains why it was recommended.
- [ ] Candidate can open exercises from dashboard or exercise library.
- [ ] Exercise filters show only skills included in the selected profile and optional-module setting (plus supplemental grammar for TCF Canada).
- [ ] Exercise library provides original listening, reading, language-structure, writing and speaking activities.
- [ ] Quiz answers are checked locally and show a reasoned explanation after submission.
- [ ] Writing draft auto-saves locally; word count and configured min/max are visible; completion is enabled only inside the configured word range.
- [ ] Speaking prompt provides a practical checklist and explicit indication that recording/AI feedback are V2.
- [ ] Completed activity IDs, quiz attempts, correct answers and writing drafts persist locally.

## 5. Offline, privacy and device support

- [ ] Merged manifest contains no `android.permission.INTERNET`.
- [ ] Source contains no remote AI, analytics or advertising dependency.
- [ ] All learning data is stored in app-private DataStore preferences.
- [ ] Settings can erase profile, diagnostic, exercise progress and drafts.
- [ ] App uses a bottom navigation bar on compact phones and a navigation rail on wide layouts.
- [ ] Main flows have no intended fixed-width layout that causes horizontal overflow on a compact phone.
- [ ] Keyboard resizes writing content rather than hiding the active field.
- [ ] Manual device validation is recorded for at least one compact phone and one tablet before public release.

## 6. Build and quality gates

- [ ] `scripts/verify_project.py` passes.
- [ ] `testDebugUnitTest` passes.
- [ ] `lintDebug` passes with no fatal lint issues.
- [ ] `assembleDebug` succeeds on GitHub Actions.
- [ ] APK artifact is uploaded and install-tested on an Android device.
- [ ] `docs/PROGRESS.md` includes commit, CI run URL/result and manual device test notes.

## Current implementation note

The V1 source for sections 1–5 is implemented in this delivery. This checklist is intentionally not marked complete for GitHub build and real-device validation until CI and manual device checks have actually run.
