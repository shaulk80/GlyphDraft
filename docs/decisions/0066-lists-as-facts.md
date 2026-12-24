# 0066: Names in the lists and what is said about a service are facts; the screens have the words

Date: 2026-12-24. Status: proposed (accepted by merging its pull request). M12 task 4. It carries decision 0065 on from failures to lists.

## Decision

1. **A model pack has a `PackName`** (`core`), a sealed type, in place of an English name: `Translation(direction)`, `OneLanguage(language)`, `LatinChineseJapanese` and the two speech models.
2. **What is said about an online service or its model is a `ServiceFact`** (`core`), an enum with one entry per text: what happens to the data, the price, how the Claude models compare, the conditions. `engine` still says which facts belong to which service and step (`OnlineReaderList`, `OnlineTranslatorList`, `OnlineRecognizerList`).
3. **`ui` has the words:** `Names.kt` for languages and packs, `ServiceTexts.kt` for the facts. Both `when`s over the types are complete, so a new pack name or fact without a text does not compile.
4. **`Language.displayName` stays English,** for the prompts, the logs and the test reports. The screens use `nameOf(language)`; a language without a text shows the English name, and a test checks that every offered language has one.
5. **Prices, limits and dates are part of the text,** not values in it. How a number, a currency and a date are written differs per language, and the sentences around them are reviewed as a whole.
6. **Names of services and of their models** (`Claude (Anthropic)`, `Opus 5.5`) are product names and stay in `engine`.

## Consequences

- A changed price or term is changed in every string file and in the README. The completeness test of M12 task 5 has to compare the numbers in these texts between the languages, not only the values.
- A sentence with the name of a language in it (`German speech is experimental`) gets the name in its basic form. A Russian or Hebrew text has to be worded so that this form fits.
- The free-key condition of Gemini is three sentences now (image, audio, text), not one with a piece put in.

## Considered

- Texts found by the id of the service and the step: a missing one would show only at run time.
- An open entry with a free English text, as `Problem.Other`: only tests would use it.
