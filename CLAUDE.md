# Kanji Dojo (personal fork)

Kotlin Multiplatform + Compose. Upstream (syt0r/Kanji-Dojo) is archived, so there is nothing to
stay compatible with. Only the Android F-Droid debug build is used; desktop and iOS don't need to
run, but don't break `commonMain` for them needlessly.

## Build

```
./gradlew :app:assembleFdroidDebug
```

- Flavour `fdroid`, build type `debug`.
- Package ID `ua.syt0r.kanji.fdroid.dev` (`applicationId` plus the `.fdroid` and `.dev` suffixes).
- APK: `app/build/outputs/apk/fdroid/debug/app-fdroid-debug.apk`.
- JDK 17 toolchain. Kotlin and plugin versions are in `settings.gradle.kts`.

## Layout

Modules (`settings.gradle.kts`): `:app` (Android shell), `:core` (nearly all code), `:desktopApp`,
`:iosApp`, `:mediaGenerator`. `buildSrc` holds the app version and asset tasks.

`core/src/` source sets: `commonMain`, `androidMain`, `jvmMain`, `iosMain`, `commonTest`, `jvmTest`.
Android-only code goes in `androidMain`, shared code in `commonMain`.

Under `core/src/commonMain/kotlin/ua/syt0r/kanji/`:

| What | Where |
|---|---|
| Screens | `presentation/screen/main/screen/<name>/` (contract, view model, UI, `use_case/`) |
| Practice | `practice_common/PracticeQueue.kt` (`BasePracticeQueue`), `practice_letter/`, `practice_vocab/` |
| Settings items | `presentation/screen/main/screen/home/screen/settings/` |
| UI strings | `presentation/common/resources/string/` (`Strings.kt`, `EnglishStrings.kt`, `JapaneseStrings.kt`) |
| SRS | `core/srs/` (`SrsManager`, `DailyLimitManager`, `fsrs/FsrsScheduler.kt`, `fsrs/FsrsAlgorithm.kt`) |
| Repositories | `core/user_data/database/` (interfaces in `UserDataDatabaseRepository.kt`, implementations in `sqldelight/`) |
| Preferences | `core/user_data/preferences/` (`AppPreferences.kt`, `PracticePreferences`) |
| Backup | `core/backup/` (zip handlers per platform in `androidMain` and `jvmMain`) |
| Notes | `core/notes/` (`NotesFile.kt`, `NotesManager.kt`), folder access in `androidMain` |
| DI (Koin) | `di/AppModule.kt`, `core/CoreModule.kt`, `core/srs/SrsDI.kt`, `core/user_data/database/UserDataDatatabaseDI.kt`, one `*Module.kt` per screen, `di/PlatformComponentsModule.<platform>.kt` |

Schema: `core/src/commonMain/sqldelight_user_data/ua/syt0r/kanji/core/user_data/db/UserData.sq`.

## User-data migrations

- `core/src/commonMain/sqldelight_user_data/migrations/N.sqm` upgrades version N to N + 1 and sets
  `PRAGMA user_version = N + 1`. `UserDataDatabase.Schema.version` is the highest N plus 1.
- `UserData.sq` starts with its own `PRAGMA user_version`, used on fresh installs. It must be bumped
  with every new migration, or fresh installs get the wrong version and re-run the migration.
- Anything SQL can't do goes in a Kotlin hook,
  `core/user_data/database/migration/UserDataDatabaseMigrationAfterN.kt`, registered in
  `UserDataDatabaseMigrationProvider`. `AfterVersion(N)` runs straight after `N.sqm`.
- Each hook runs through `SqlDriver.migrationScope` (`expect`/`actual`): on Android it is already
  inside the open helper's transaction; on JVM it opens and commits its own.
- Backup restore: `DefaultBackupManager.restoreFrom` imports preferences, then
  `replaceDatabase` overwrites the database file and reconnects. The new connection upgrades the
  old file through the same migrations and hooks (`AndroidSqliteDriver.Callback` on Android,
  `Schema.migrate` in `JvmUserDataDatabasePlatformHandler`). Backups are the whole database file,
  so new tables are included automatically.

## Notes folder contract

The user picks a folder (Settings, "Notes folder"; Android only). Both files share one format,
`NotesFile` in `core/notes/NotesFile.kt`; the author is implied by the file name.

```json
{
  "version": 1,
  "generated_at": "2026-11-04T12:00:00+13:00",
  "notes": [
    { "type": "letter", "key": "味", "text": "..." },
    { "type": "word", "key": "1588120", "text": "...", "label": "御飯 ごはん" }
  ]
}
```

- `my-notes.json` is written by the app, batched, after any change to the user's notes.
- `claude-notes.json` is imported by the app at start-up and on returning to the foreground, if it
  has changed. Claude's notes are replaced to match the file; the user's notes are never touched.
  A missing or malformed file changes nothing.
- `type` is `letter` (key is the character) or `word` (key is `word_id` as text, or
  `kanji_reading|kana_reading` when there is no `word_id`). `label` is ignored on import.

The whole folder, which Syncthing shares with Io, is described in
`briefs/PHASE-4-FOLDER-CONTRACT.md`. Every write goes to `<name>.tmp` and is renamed into place
(`NotesFolderAccess`). Besides the notes files, the app handles:

- `sessions/*.jsonl`: `core/folder_sync/PracticeSessionExporter.kt`, told about sessions by
  `BasePracticeQueue`. Reviews are read back from the database, so undone ones are left out. Undo on
  the summary withdraws the file already written; another is written when the session ends again.
- `backups/kanji-dojo-<date>.zip`: `core/folder_sync/DailyFolderBackup.kt`, once per study day. A
  backup closes the database connection; `DefaultUserDataDatabaseManager` makes it wait for
  transactions in progress, and new ones wait for the connection to come back.
- `my-flags.json` and `claude-flags-done.json`: `core/flags/ItemFlagManager.kt`.

Which of Claude's notes have been on screen is kept in `claude_note_seen` as a hash of the text. Note
text goes through `NoteText` (`presentation/common/ui/NoteText.kt`), which makes kanji and `[[word]]`
tappable through `LocalNoteLinkHandler`.

## Lookalikes, typefaces, search

- Lookalike kanji (`core/japanese/Lookalikes.kt`): the pairs in
  `composeResources/files/lookalike-kanji.txt` (one `a/b/c` group per line, edit it freely), then the
  kanji drawn most alike (`lookalike-shapes.txt`, made by `tools/make_lookalikes.py`; run it again if the
  dictionary changes). Ones confused in `review_answer` move to the front, but a wrong reading the kanji
  has in another word isn't a confusion. Shared components only stand in for kanji missing from the file. It is the reading picker's `LookalikeKanjiSource` and is shown on kanji info screens.
- "Vary the typeface on cards" (`vary_card_typeface`) uses the subset fonts in `composeResources/font`
  (OFL texts in `composeResources/files`, listed on the credits screen). `rememberCardPromptFontFamily`
  is for prompts only. To regenerate a subset: instantiate Noto Serif JP at wght=400 with
  `fonttools varLib.instancer`, then `pyftsubset` to kana, ASCII, Japanese punctuation and every kanji
  in `kanji_data`/`character_stroke`.
- Home search is one field: `parseWordSearchQuery` (romaji goes through `romajiToHiragana`), the
  `searchVocabEntries` query (its ranks are listed above it), `searchKanjiByReading` and
  `searchKanjiByMeaning`. `searchHighlight` marks what matched. The dictionary's entry tables have no
  index on `entry_id`, so load many words with one query (`getDetailedWordsInternal`), never in a loop.

## Kanji parts

`core/kanji_parts/KanjiParts.kt` puts together KanjiVG's parts (from the dictionary), their names
(`composeResources/files/component-names.txt`) and the part that gives the sound
(`component-sounds.txt`). `KanjiPartsDictionaryTest` fails if any part of any kanji has no name. Both
files are listed as `forkFiles` in `buildSrc/.../AppAssets.kt`, or the build would delete them.

## Word cards

- What a side of a card shows is a `Set<VocabCardPart>`; `VocabCardSide` holds the choices and defaults
  for each practice type, and reads the saved names. The old switches are only read until a first choice.
- Anything chosen or drawn for one showing of a card, such as whether my note was opened as a hint, lives
  in `CardShowing`, so undo and info screens keep it and a card coming back after Again starts clean.
- Only my own note is offered before the answer (`NoteHintSection`); everything else about notes, and
  all of Claude's, waits for it.

## Which day a review belongs to

`core/time/StudyDay.kt` is the only rule: a study day runs from "Day starts at" (Settings, hours
0-6, default 04:00, preference key `daily_reset_time`) until the same time next morning. Use
`toStudyDate` and `studyDayStartInstant` rather than `.date` of a local time. The one exception is
`getReviewStreaks` in `UserData.sq`, which applies the same rule in SQL. `TimeUtils.getCurrentTime()`
is plain wall-clock time, for things like scheduling reminders.

## Conventions

- British English in user-facing strings, following the `Strings.kt` pattern, with a Japanese
  translation in `JapaneseStrings.kt`.
- One branch per phase (`phase-1`, ...), each numbered step in its own commit. Don't push.
- Briefs live in `briefs/`.
- Never commit keystores, keys or machine-specific paths.

## Tests

```
./gradlew :core:jvmTest
```

Runs `core/src/commonTest` and `core/src/jvmTest` on the JVM.

`UserDataMigrationTest` starts from the pre-`1.sqm` schema (`V1_SCHEMA` in
`MigrationTestSupport.kt`), runs every migration and the real hooks, and compares the result with a
fresh install. New migrations are covered automatically; add data assertions for new hooks.

Real-data check: point `KD_TEST_DB` at a user database file or a backup `.zip`. The test copies it
to a temporary directory, upgrades the copy and runs the data assertions. The original is never
modified (the test checks its hash). If the variable is unset, or the database is older than v11
(the hook after v10 needs the dictionary), the check is skipped with a message.

```
KD_TEST_DB=/path/to/kanji-dojo-backup.zip ./gradlew :core:jvmTest
```

Gradle prints the outcome as a line starting `[KD_TEST_DB]`.
