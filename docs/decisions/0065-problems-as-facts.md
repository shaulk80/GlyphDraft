# 0065: Failures and notices are facts with values; the screens have the words

Date: 2026-12-24. Status: proposed (accepted by merging its pull request). M12 task 3.

## Decision

1. **A failure carries a `Problem`** (`core`), a sealed type with one class per cause and the values that belong in its text (`FileProblem.TooLarge(name, sizeBytes)`), in place of an English sentence.
2. **A notice carries a `Message`** (`ui/state`), sealed in the same way; `Message.Failed` holds a problem, and only that one shows as an error.
3. **`ui` has the words,** in `MessageTexts.kt`, over the string resources of decision 0064. Its `when` names every class, so a new problem without a text does not compile.
4. **The log says the name and the values** (`TooLarge(name=scan.png, sizeBytes=...)`) through `Outcome.Failure.message`, next to the exception. Therefore no value may hold an API key or the user's text.
5. **`Problem.Other` keeps an English sentence** for what has no words of its own. The user sees it as it is. `Outcome.Failure("...")` makes one.
6. **What the system says stays as it is** (`detail`, "access denied"): it is a value in a translated text.

## Consequences

- A problem that shows while the language is changed changes with it.
- The work goes in two pull requests: part 1 has the types, `core`, `ui/state` and the apps; part 2 the engine, whose failures are `Problem.Other` until then.
- The three "not part of this version" texts for the online services are one now, and so are the two for a file dialog that does not open.

## Considered

- A string key with a list of values: a wrong key or a missing value would show only at run time.
- An English sentence for the log beside the problem: every text would exist twice.
