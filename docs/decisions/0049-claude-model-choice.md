# 0049: Claude model choice: notes, Sonnet's effort, fallback

Date: 2026-12-11. Status: accepted (the owner, 2026-12-11, at the M8 task 2 gate, all as proposed). Evidence: `docs/spikes/m8-model-choice.md`. Follows the owner's decisions of 2026-12-11 in `docs/plan.md` (all three models for reading and for translating; Settings shows a name and a short note, prices only in the README).

## Decision

1. **Notes in Settings:**

   | Model | Reading | Translating |
   |---|---|---|
   | Opus 5.5 | "Reads handwriting best. Costs the most." (default) | "About as good as Sonnet. Costs the most." |
   | Sonnet 5.5 | "Weaker than Opus on handwritten Hebrew and on corrections. Costs less." | "A little better than Haiku in some languages. Costs much more." |
   | Haiku 5.5 | "Costs the least. Poor on handwritten Hebrew." | "Good for everyday text. Costs the least." (default) |

   The plan said Haiku's note should say it is poor on handwriting, worst in Hebrew. Measured now through the API, its English (CER 0.1 %) and Russian (2.7 %) are good, so the note names Hebrew only.

2. **Sonnet reads at effort `medium`**, Opus and Haiku stay at `low`, translating stays at `low` for all. At `low` Sonnet wrote its reasoning into a corrected reading in 3 of 6 tries on one page; at `medium` in none of 7 tries on that page, nor on the other 15, at the same cost. For both reading prompts, so that Sonnet has one setting.
3. **A translation asks for a fallback with Sonnet and Opus**, as a reading does, never with Haiku. No refusal was seen, so this only matters for a text that is declined: it is then translated instead of failing. The translator's data-use text then has to say that another Claude model may translate. The Result screen should name the model that answered (the answer's `model` field), not only the one asked.

## Consequences

- Task 3 makes the changes for 2 and 3 with the screens.
- Already done in task 2: the correction mark counts with other spaces in it.
