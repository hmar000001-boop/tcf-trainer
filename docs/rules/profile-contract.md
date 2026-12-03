# Exam Profile Contract

Future profiles must be defined through the same exam-neutral model as the initial profiles.

## Required fields

- Stable profile ID.
- User-facing title and subtitle.
- Brief description.
- Official source URL and date last verified.
- Ordered sections with stable IDs.
- Skill assessed.
- Assessment format (multiple choice, writing tasks or oral tasks; extend through an enum/interface when needed).
- Required or optional status.
- Official section duration.
- Question count and/or task count.
- Preparation time, if relevant.

## Invariants

- IDs are unique and stable after release.
- Durations are positive integers.
- Question/task counts, when present, are positive.
- Official source uses HTTPS.
- The profile must distinguish required from optional modules.
- Timing totals are derived from sections and tested.
- The learning planner uses profile metadata instead of `when (profileId)` branches.

## Adding a future profile

1. Add a provider implementing `ExamProfileProvider`.
2. Add its immutable `ExamProfile` configuration.
3. Register the provider in `ExamProfileCatalog`.
4. Add official source/verification documentation under `docs/rules/`.
5. Add tests for section order, counts, durations, mandatory/optional status and unique IDs.
6. Add a diagnostic mapping and original/licensed content pack for the profile.
7. Verify shared UI, planner and mock engine work without profile-specific branching.

No institution, programme or external admission policy fields belong in this contract.
