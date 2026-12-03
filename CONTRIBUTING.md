# Contributing

1. Read `docs/IMPLEMENTATION_PLAN.md` and `docs/DECISIONS.md` before changing architecture.
2. Keep exam format details in `ExamProfile` providers, not scattered across UI screens.
3. Do not add institution/programme acceptance data.
4. Add unit tests for every rule change and update `docs/rules/` source references.
5. Use only original or explicitly licensed practice material. Record provenance and licence.
6. Never add cloud AI, a paid inference API, analytics or advertising SDKs.
7. Run `gradle --no-daemon testDebugUnitTest lintDebug assembleDebug` before opening a pull request.
8. Update `docs/PROGRESS.md` when a delivery step is completed or its status changes.

All pull requests must pass the Android CI workflow.
