# 0055: Settings in pages, consent that can be withdrawn

Date: 2026-12-18. Status: proposed (M11 task 4; accepted by merging its pull request). Follows the owner's agreement of 2026-12-18 in `docs/plan.md` and the mock-up (`docs/mockups/m11/`). Changes 0025, 0031, 0050 and 0052 in where a key is entered, and adds the way back that the consents of 0025, 0046, 0050, 0051 and 0054 did not have. Point 4 is replaced by 0060.

## Decision

1. **Six pages:** General, Reading, Speech, Translation, API keys, About. On a computer they are tabs beside the open page; on a phone a list, with what is set under each name, and each page on a screen of its own. The host says which it is (`AppLayout`), not the width of the window, so a phone turned sideways keeps its list.
2. **The three steps have the same page:** where it is done, whether the key is there, the model, the terms, what the user agreed to send, and the models on the device for that step.
3. **All keys are on one page,** one field for each service, with the steps that use it now, also for a service that is not chosen. Before, the field moved to the first step that chose the service. The card of a doubted reading opens this page when the key is missing, and Back leads to the result.
4. **Each consent shows on the page of its step and can be withdrawn,** one kind of data and one service at a time, also for a service that is not chosen now. After that the app asks again before the next upload. What was sent stays sent, and the page says so.
5. **The terms are folded,** except for a service with conditions (Gemini), which starts unfolded: 0050 wants the conditions to be seen where the service is chosen. The mock-up folds both. The question before the first upload shows everything, as before.
6. **Back on a phone goes to the page before,** so from "Enter a key" it returns to the step. The mock-up goes to the list.

## Accepted

- The buttons and colours are still those of the current screens; the look of the mock-up (icons, pale teal) comes with the PC screen in task 5.
- The handwriting note of Reading is kept, though the mock-up does not show it.
