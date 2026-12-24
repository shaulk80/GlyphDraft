# 0064: The app's own language: string resources, switched by the process's locale

Date: 2026-12-23. Status: proposed (accepted by merging its pull request). M12 task 1.

## Decision

1. **Texts are Compose Multiplatform string resources,** `ui/src/commonMain/composeResources/values/strings.xml` in English and `values-<code>` for each other language.
2. **The setting is `appLanguage`,** a code, `en` until the user chooses. It is chosen on Settings, General, under each language's own name. An unknown code shows English.
3. **Switching sets the locale of the process** (`Locale.setDefault`) and builds the screen anew (`AppLocale`). The resource library has no public way to be told the language.
4. **The list of languages is made by the build** from the string files and their `language_name`, so a new language is one new file.
5. **The Hebrew file is packaged as `values-he` and `values-iw`.** Android reports `iw` for Hebrew on older versions and the library matches the code exactly. The build copies it (`PrepareStrings` in `ui/build.gradle.kts`).

6. **A text is a whole sentence with its values** (`%1$s`), never glued from pieces, so that Russian and Hebrew can order and inflect it. `ui/state` gives facts (`needsDownload`, `RouteInfo`), the screens word them. Tests find the English words through the same resources (`EnglishTexts.kt`). (Added with task 2.)
7. **The resources of `ui` are public** (`publicResClass`), because the camera screen in `androidApp` takes its texts from them, too. Android string resources of its own would make a second file for each language. (Added with task 2.)

## Consequences

- What the system draws (file dialogs, the permission question) keeps the system's language.
- The layout stays left to right in Hebrew until M12 task 6.
- Building the screen anew forgets what only the screen remembers, such as a scroll position. It happens on the change of language, and once at start when the stored one is not English.
- Number formats that follow the default locale now follow the app's language.

## Considered

- `LocalComposeEnvironment` of the resource library: internal.
- "System language" entry: not wanted (agreed 2026-12-23).
