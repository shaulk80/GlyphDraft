# 0052: OpenAI and Gemini for reading and translating: models

Date: 2026-12-13. Status: **accepted** by the owner on 2026-12-13 at the M10 task 1 gate, as proposed. Evidence: `docs/spikes/m10-online-services.md`.

## Decision

1. **Go** for both services and both steps.
2. **Reading:** OpenAI `gpt-6.2-sol`, Google `gemini-4-hydrogen`, both at effort `low`.
3. **Translating:** OpenAI `gpt-6.1-terra`, Google `gemini-4-hydrogen`, both at effort `low`.
4. **The prompts and line markers are Claude's**, unchanged.
5. **Every OpenAI request says `store: false`**; without it the Responses API keeps the request and the answer for 30 days.
6. **The app states Gemini's conditions** where the user chooses it for reading or translating, as for speech (decision 0050), and that Google logs requests.

## Consequences

- One model per service and step, so Settings shows no model choice for these two (decided by the owner before the spike).
- A reading costs about 0.5 US cents a page with either service; translating a part of 9,000 characters about 1.7 (OpenAI) and 4 (Gemini).
- `gemini-4-hydrogen` is a month old and its pages do not call it stable; its price or name may change before a release.
