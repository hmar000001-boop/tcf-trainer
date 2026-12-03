# TCF Canada — Exam Profile Rules

**Profile ID:** `tcf-canada`  
**Official source:** [France Éducation international — TCF Canada](https://www.france-education-international.fr/test/tcf-canada)  
**Checked:** 2026-12-02

## Structure

TCF Canada is an indivisible format with four compulsory tests.

| Section | Format | Items/tasks | Duration | Required |
|---|---|---:|---:|---|
| Compréhension orale | Multiple choice | 39 questions | 35 min | Yes |
| Compréhension écrite | Multiple choice | 39 questions | 60 min | Yes |
| Expression écrite | Written production | 3 tasks | 60 min | Yes |
| Expression orale | Oral interview | 3 tasks | 12 min | Yes |

**Total:** 167 minutes (2 h 47 min).

The oral section includes a two-minute preparation component in the official format. The app must model this preparation as part of the section's task/session timing, not add another two minutes to the stated 12-minute section duration.

## Writing tasks

The task-level word ranges below are shown in the FEI TCF candidate handbook (Version P, April 2026). They are practice guardrails; the app's whitespace-based counter is not an official assessment or scoring rule.

| Task | Word range |
|---|---:|
| Task 1 | 60–120 |
| Task 2 | 120–150 |
| Task 3 | 120–180 |

Implementation must make word limits profile/task configuration, not global hardcoded constants. A future correction to the official handbook must be reflected in the profile data and tests.

## Speaking tasks

The exam has three distinct tasks: a guided interview, an interaction based on a situation and an expression of an opinion/argument. Store task-specific preparation/interaction timing in task configuration when that detailed timing is implemented; the profile-level section duration remains 12 minutes.

## Implementation rules

- All four sections are mandatory in a TCF Canada mock.
- Exam mode uses official section durations; learning mode may add replay, hints and explanations.
- A raw practice percentage must not be labelled as an official TCF score.
- Listening questions should not be replayable in strict mock mode unless the official rules for the selected delivery format permit it.
- Skill estimates must remain separate (listening, reading, writing and speaking).

## Notes

This profile describes the exam format only. Citizenship target-level requirements and personal target scores are handled as candidate study-plan settings; they are not institution/programme acceptance records.
