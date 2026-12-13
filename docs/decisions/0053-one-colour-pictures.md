# 0053: A picture of nearly one colour is not sent to an online reader

Date: 2026-12-13. Status: **accepted** by the owner on 2026-12-13.

## Context

For a solid black image, `gpt-6.2-sol` made up a page of text in 5 of 5 calls; `gemini-4-hydrogen` answered nothing (`docs/spikes/m10-online-services.md`).

## Decision

1. Before an image goes to any online reader, Claude included, the app checks how far it is from one colour: the largest difference in red, green or blue between the means of its blocks of 4x4 pixels, on the image as it would be sent.
2. At 16 of 255 or less, nothing is sent and the answer is "No text was found in the image".

## Consequences

- Such a picture costs nothing.
- It catches black, white and flat pictures, and camera noise of a few levels. A dark photo with more noise, a light leak or any other content is sent as before, so a model can still make up text for it. No real dark photo was tried.
- The faintest fixture is far above the limit (`ColourSpreadTest`).
