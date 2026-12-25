# 0067: The Russian and Hebrew texts, and the test that holds the string files together

Date: 2026-12-25. Status: proposed (accepted by merging its pull request). M12 task 5. It fills the files of decision 0064.

## Decision

1. **`StringFilesTest` compares every string file with the English one:** each text is there once and not empty, with the same values, the same numbers and the plural forms of its language. A new language only has to be added to the test if it has more plural forms than `other`.
2. **Numbers are compared in the notation of the language:** `9,000` and `0.5` in English are `9 000` and `0,5` in Russian. This covers every text, so also the prices, limits and dates of decision 0066.
3. **A text that quotes another one** (`Choose a language under "Translate into"`) is checked to have it as it shows. A new quotation goes into the list in the test.
4. **The names of languages and models are written as inside a sentence,** in Russian in lower case. Where a name is an entry of a list or a tag, the screen gives it a capital (`asEntry`).
5. **Names and services get no case endings or prefixes.** Russian is worded around the basic form (`Язык речи — иврит`). Hebrew joins a prefix only to the name of a language, which is always Hebrew; before a Latin name stands a whole word (`אל`, `באמצעות`).
6. **`from_to` is the pair of languages with its arrow,** a text of its own, because the arrow points the other way in Hebrew.

## Consequences

- A changed English text does not make the test fail unless a value or a number changed: whoever changes one has to look at the other files.
- Until task 6 the Hebrew texts stand in a left-to-right layout, and their full stops are on the wrong side. A text takes its direction from the layout, not from its first letter. Rendered in a right-to-left layout, the texts with Latin names and numbers read correctly.
- A language detected in a text but not in `Language.Supported` has its English name, also after a Hebrew prefix.

## Considered

- Names with a capital in the Russian file: wrong in the middle of a sentence, where most of them stand.
- A test that no text is equal to the English one: `%1$s → %2$s` is, and rightly so; this was looked at once by hand.
