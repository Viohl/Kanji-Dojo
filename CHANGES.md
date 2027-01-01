# Changes from upstream

This fork is a modified version of [Kanji Dojo](https://github.com/syt0r/Kanji-Dojo) by Yaroslav Shuliak, distributed under the same licence (GPL-3.0-or-later).

| | |
| --- | --- |
| Based on | Upstream `develop` at [`f9a4aca`](https://github.com/syt0r/Kanji-Dojo/commit/f9a4aca42bf57439feccfc663662bcb4bed4e7c2): v2.2.1 plus the AMOLED theme commit |
| Upstream status | Archived by its owner on 27 August 2026 |
| Modified | 26 September to 24 December 2026 |
| Extent | 119 commits: 249 files added, 168 changed, 6 removed |
| Built and tested on | Android, F-Droid flavour, debug build |
| Name and version | Unchanged for now: Kanji Dojo 2.2.1 (version code from 2211), debug package ID `ua.syt0r.kanji.fdroid.dev` |
| User data | Schema version 19 (upstream: 12) |

A number such as #291 is an issue on the upstream repository.

## Reading practice

The vocab reading picker carries most reviews, so it changed the most.

- **Every part of a word is tested.** Upstream asked about one randomly chosen part, so 質問 could pass on 問 alone. Each part is now asked in turn, then the card is revealed and graded.
- **Believable wrong answers.** Upstream's were random kana of the same length from the whole dictionary. They now come, in order of preference, from readings you have picked wrongly for that part before, sound variants of the right reading (voicing, long vowels, っ, small kana), the kanji's other readings, and readings of kanji that share a component or look alike.
- **Readings worked out where the dictionary has no furigana** (#252). An aligner splits the reading across the kanji, using their known readings and common sound changes. A word with no annotated part no longer crashes the picker.
- **Answer by typing** (#236), a per-deck option, off by default. Romaji turns into hiragana as you type, and a Japanese keyboard works as normal.
- **"Don't know"** in both the typed field and the multiple-choice picker.
- **Kana-only words** are recalled by meaning, instead of quizzing one random kana.
- **On or kun, said while asking.** Under the word, "On reading" or "Kun reading" says which kind the part being asked takes, for words like 四 where both し and よん are right somewhere. It is left out when the dictionary can't tell, and goes once you answer. On by default, with a switch in Settings.
- **Undo** (#198) on practice screens, several times in a row, back to the start of the session. On a part-answered card it steps back one part.
- **A card that returns after Again** starts with nothing answered.

**Practice follows how well you know a card.** One measure, built from the card's FSRS stability, is used throughout: new, learning and relearning cards count as not known at all. Two settings, both off by default, use it in the reading picker:

- **Type readings I know well.** In a deck without "Answer by typing", a well-known word is sometimes asked by typing instead of choosing, for the whole card. The chance rises from none at 21 days' stability to one in two at 120 days. The card is labelled "Typed: you know this one well" and otherwise behaves, and is logged, like any typed card. Decks with typing on are typed every time, as before.
- **Narrow the options after a pause** (6, 10, 15 or 20 seconds). If a part isn't answered in time, half its wrong options, the least believable ones, fade in place and can't be tapped; nothing moves. The correct reading and "Don't know" stay. The timer pauses while the app is in the background or an info screen is open, and starts again for each part and after an undo. Answers after narrowing are logged, marked in the session details and exported.

The grade buttons are unchanged, and nothing chooses a grade for you or restricts them. The one addition: when every part was right but at least one only after narrowing, Hard is outlined as a suggestion, with a line saying so.

### After answering

All of this appears only once a card is answered, so it can't give the answer away.

- **An example sentence** with the word highlighted, its translation and a furigana toggle, which flashcards get too (#256). Sentences now come from the dictionary's linked examples, in a stable order (#272, #259).
- **Audio** through Android text-to-speech, for words and sentences (#280, #221, #266) and for each reading on a kanji's info screen (#308), with an option to play word audio automatically, in Settings and on the Configuration page before each word practice that can use it. Kana decks have their own switch there, the same as the "A" on a kana card. Speech follows the readings shown as furigana. Settings choose the speech engine and voice for this app alone, so the system default can stay on another language.
- **The kanji inside a word** (#234, #264, #207). Each one opens its info screen, and coming back leaves the card answered. Its main parts, each with a name, the part that gives its sound, and its notes are shown under the word.
- **Pitch accent**, in the usual overline notation.
- **Notes**, described below.

### Before answering

- **Your note as a hint.** A card whose kanji or word has a note of yours offers "Hint: my note", in every kind of kanji and word practice except graded sentences. Afterwards the card says it was answered with your note, and Hard is outlined as a suggestion, as it is after narrowing. Claude's note is never offered as a hint, as it often spells the answer out.
- **Choose what each side of a word card shows**, before a practice: the word, its reading in kana, its reading in romaji and its meaning.
  - Flashcards have a front and a back. Revealing adds the back to the front.
  - The meaning quiz, the reverse quiz and writing have a question side. The answer brings the rest.
  - Each kind of practice remembers its own choice, which mixed review uses too. The old "Translation in front" and "Show kana readings" switches carry over into it.
  - The reading picker keeps its own "Always show meanings", as anything else there would answer the question.

A word with several readings can be set to test a particular one, when adding it or later in deck editing (#182, #261).

## New practice modes

- **Meaning quiz:** see a word and pick its English meaning.
- **Reverse quiz:** see a meaning and reading, and pick the written form. Another valid spelling of the same word is never offered as a wrong answer.
- Both quizzes are switched on per deck, are off by default, and have their own daily limits.
- **Graded sentences:** sentences from the bundled Tatoeba set whose kanji you already know, with at most one new content word. Read, reveal, grade. They have their own FSRS cards and a new-per-day setting. "Don't show this sentence again" hides one for good; hidden sentences can be listed and restored from the stats screen.
- **Recently learnt** (#115): practise cards whose first review was recent, whether or not they're due.
- **Words unlocked by kanji** (#271, #154): a per-deck option that introduces a new word only once its kanji are known. The deck screen shows which words are waiting and on which kanji.

## Mixed review

**Mixed review**, on the home screen above the study targets, reviews due kanji and words in one session, in several practice types: kanji writing and reading, and word flashcards, reading and writing.

- It shows how many items are due, counting each kanji or word once, however many of its practice types are due. When nothing is due it says so and doesn't start.
- Each item comes up once, in one practice type: the one most overdue relative to its interval. Ties go to the card you're more likely to have forgotten. The item's other due cards are left alone, neither reviewed nor rescheduled, and come up as usual.
- Tapping it opens a start sheet. It has a tick box for each of the five practice types, with how many items are due in each; a size of 10, 20, 30 or 50; and **Start**, which shows how many items the session will take: the smaller of the size and the items due in the ticked types. Start is disabled, with a reason, when no type is ticked or nothing ticked is due.
- The sheet opens with your last choice of types and size, which are kept (and backed up). The home count uses the remembered types.
- Only ticked types are reviewed. An item whose most overdue card is in an unticked type comes up in its most overdue ticked type if it has one, and is left out otherwise. Unticked cards are never reviewed or rescheduled.
- A session takes the most overdue items, up to the size (20 by default). Only cards due under the daily limits are taken, and no new cards.
- Practice types alternate where the mix allows. Lookalike kanji, and words containing a pair of lookalike kanji, are kept within two cards of each other, next to each other where possible and in different practice types. Otherwise the order is random.
- Each card is the same as in single-type practice: stroke input, the reading picker, typing, narrowing, typefaces, deck options such as "Answer by typing", info screens, undo and the grade buttons. A small label on each card names its practice type, such as "Kanji: write" or "Word: reading".
- A card answered Again comes back in the same practice type. Undo works across a change of type. Each grade updates only the card answered.
- Leaving part-way keeps the reviews already graded. Mixed sessions count toward the daily limits and the streak.
- The summary gives a count per practice type and labels each card with its type. Reviews are recorded with `session_kind` `'mixed'` and exported with it.

Single-type practice is unchanged.

## Scheduling and data

The scheduler is still upstream's FSRS-5 with its stock weights. What changed is the data around it.

- **Lapse counter.** Upstream added a lapse for every review of a card in review, whatever the grade. Only Again counts now, and a migration recounts existing cards from their review history without changing anything else about them.
- **Answer log.** A new table, `review_answer`, records each part answered: the part tested, the answer chosen, the right answer, the time taken, whether it was picked or typed, and whether its options had narrowed.
- **The day starts when you say** (#57), between 00:00 and 06:00, default 04:00, replacing upstream's reset-time setting. One rule (`core/time/StudyDay.kt`) now decides which day a review belongs to, for streaks, limits, the dashboard and stats.
- **Practice queue.** Two learning cards no longer loop between themselves while new cards wait.
- **Daily limits** (#206). The combined limit is shared across practice types, and the separate due count is right.
- **Due cards reload** when the app returns to the foreground on a new study day (#114).

## Notes and the notes folder

- **Notes** on any kanji, kana or word (#46): one of yours and one from Claude, kept separate. A word's notes follow it across decks. On practice screens they appear only after answering. Long notes collapse to two lines, with a setting to expand them by default.
- **Links in notes.** Kanji open their info screen, and `[[word]]` links to a word.

Everything else in this section needs a folder chosen in Settings (Android only). The app only reads and writes files there, and contains no AI service or API key. What sits on the other side of the folder is up to you: the author's copy syncs it to a home server with Syncthing, where Claude, Anthropic's AI assistant, reads and writes the files. The formats are in [docs/NOTES-FOLDER.md](docs/NOTES-FOLDER.md).

- **Notes exchange:** your notes are written to `my-notes.json`, and Claude's are imported from `claude-notes.json`. Your own notes are never touched by an import.
- **"Ask Claude" flags** on answered cards and info screens, with optional text. Replies appear in the item's flag history.
- **Unread markers** on Claude's new or changed notes, with a "New from Claude" row on the dashboard.
- **Practice sets** from Claude, which practise cards you already have and never create any.
- **Word suggestions** from Claude. Nothing is added until you tick words and choose a deck.
- **Session export:** each finished session is written to `sessions/`.
- **Daily backup** (#181) into `backups/`, keeping the newest seven.

## Looking things up

- **Text analysis runs on the device** with Kuromoji. Upstream sent the text to the developer's server and needed an account there. The screen is rebuilt, with furigana that can be hidden for words you know, tappable words, a word list marked known, in a deck or new, adding new words to a deck, and pasting from the clipboard. The clipboard is read only when you tap Paste.
- **Look up from any app** (#305, #223). "Kanji Dojo" appears in Android's text-selection menu and share sheet. One word opens its entry, one kanji its info screen, and longer text the analysis screen. It runs in its own task, so a practice session is left alone, and it never replaces the selected text.
- **One search field** for kanji, kana, romaji and English (#157), with exact matches first (#262).
  - Words that mean just what you typed come next to words read that way, so "eat" finds 食べる and "take" finds both 竹 and 取る. Then come words that start with it, words with it inside, and longer meanings with it as a word. In each group the most common words are first.
  - A word is shown with the meaning it was found by, and what matched is highlighted.
  - English finds kanji as well: "sun" finds 日.
  - Recent searches are listed while the field is empty. They stay on the device and aren't backed up.
  - Results are read from the dictionary together instead of one by one, several times faster than before.
- **Every part of a kanji has a name.** Upstream left many blank, or gave a label such as "kettle lid radical (no. 8)". The info screen also shows which part gives the kanji its on reading, and what the part itself is read as: 時 has 寺, じ. The names are in `component-names.txt` and the sound parts in `component-sounds.txt`.
- **Info screens** gain words grouped by reading (#228), your history with the item (#212), the decks holding it (#216) and lookalike kanji. Lookalikes are the kanji drawn most alike, compared stroke by stroke, plus a list you can edit in `lookalike-kanji.txt`. The ones you have confused come first.

## Decks

- **Word and letter lists** import from pasted text or a text or CSV file, and export through the share sheet or a file (#205, #210).
- **A word is kept once per deck**, including when it's added twice or decks are merged (#250). Existing duplicates are left alone.
- **Predefined decks** import usually-kana words without their kanji form (#263). Existing entries are left alone.
- **Long deck titles** are truncated in the toolbar (#174).

## Dashboard, widget and stats

- **Daily review target**, shown as progress on the dashboard. It's informational and never limits reviews.
- **Home-screen widget** (#132, #50): cards due per practice type, today's reviews against the target, and the streak.
- **App shortcuts** on the launcher icon, and deck shortcuts you can pin to the home screen.
- **The stats screen is reworked** (#63, #99, #213, #241, #275): any past day, pass rate per practice type, a 14-day forecast, answer times, a leech list, kana and kanji counted separately, and per-card details from the session summary. Pass rates count Hard, Good and Easy as passes.

## Display

- **Vary the typeface on cards** (#204): prompts are drawn in the system Gothic, Noto Serif JP or Klee One. "Every card" picks any of the three each time; "More as I learn them" keeps new and shaky cards in the system Gothic and uses the other two more often as a card becomes well known, up to three times in four. Those who had it on before get "Every card".
- **Stroke animations** play at normal speed when Android's animations are removed (#64).

## Other fixes

- Mixed review did nothing when **Start** was tapped: closing the start sheet cancelled the start.
- Phase 9B: ordinary vocab practice (every word practice type) crashed on starting in the Phase 9 build, because the mixed review's queue replaced the vocab queue in dependency injection. Fixed, with a test that no two modules bind the same key.

- A stray second tap in the reading picker, landing after the next card had loaded, no longer crashes the app.
- Double-tapping back while moving into practice no longer skips the finish-practice dialog (#291).
- A due sentence missing from the bundled data is skipped and hidden instead of crashing the session.

## Examined and left alone

No change was made for #44, #202, #258, #277 or #298. They were examined, but not fixed in this fork.

## Not changed

- The scheduler algorithm and its weights.
- Upstream's sync and account code.
- The desktop and iOS code. It's still in the tree, but isn't built or tested here.
- The app's name, icon, version number and package ID. These will change later.

## Database migrations

| File | Version after | Change |
| --- | --- | --- |
| `12.sqm` | 13 | `item_note` table |
| `13.sqm` | 14 | `review_answer` table, and a Kotlin hook that recounts lapses |
| `14.sqm` | 15 | `review_answer` rebuilt with one row per part and an answer mode |
| `15.sqm` | 16 | `item_flag` and `claude_note_seen` tables |
| `16.sqm` | 17 | `suspended_sentence` table |
| `17.sqm` | 18 | `narrowed` column on `review_answer`; older rows are 0 |
| `18.sqm` | 19 | `session_kind` column on `review_history` (`'single'` or `'mixed'`); older rows are `'single'` |

Migrations run on install and when an older backup is restored, so backups from upstream's app can be brought across. Older builds can't open an upgraded database, so export a backup before installing a new build.

## Practice types

Existing values are unchanged. The fork adds 13 (vocab meaning quiz), 14 (vocab reverse quiz) and 20 (sentence reading).

## Settings added

| Setting | Notes |
| --- | --- |
| Day starts at | Replaces upstream's reset time |
| Daily review target | Informational |
| New sentences per day | Graded sentences |
| Play word audio after answering | Also on the Configuration page of word practice |
| Speech engine, Voice | Android only |
| Notes folder | Android only |
| Expand notes by default | |
| Show pitch accent | On by default |
| Vary the typeface on cards | Off, Every card, or More as I learn them. Was on or off: on became Every card |
| Type readings I know well | Off by default. Well-known words in decks without typing are sometimes asked by typing |
| Narrow the options after a pause | Off by default; 6, 10, 15 or 20 s. Multiple-choice reading picker only |
| Mixed review size (`mixed_review_size`) | 10, 20, 30 or 50 items, 20 by default. Set on the mixed review start sheet, not in Settings |
| Mixed review types (`mixed_review_types`) | Which of the five practice types a mixed review covers, all five by default. Set on the start sheet |
| On readings in katakana | Practice cards show on'yomi in katakana and kun'yomi in hiragana, as dictionaries do: ジュギョウ for 授業, てがみ for 手紙. Display only; answers, exports and speech stay in hiragana |

| Say which kind of reading is asked | On by default. "On reading" or "Kun reading" under the word in the reading picker |
| Card sides (`vocab_flashcard_front`, `vocab_flashcard_back`, `vocab_meaning_quiz_question`, `vocab_reverse_quiz_question`, `vocab_writing_question`) | What each side of a word card shows. Set before a practice, not in Settings |

Per deck: Answer by typing, the two quizzes, and Introduce new words only when I know their kanji.

## Android

No new permissions. The fork adds a `queries` entry so it can find text-to-speech engines, an exported activity for the text-selection menu and share sheet, and the widget receiver.

## Dependencies and bundled data

| What | Used for | Licence |
| --- | --- | --- |
| [Kuromoji](https://github.com/atilika/kuromoji) 0.9.0 with IPADIC | Text analysis and sentence selection | Apache-2.0 |
| [Jetpack Glance](https://developer.android.com/jetpack/compose/glance) 1.1.1 | Home-screen widget | Apache-2.0 |
| [Noto Serif JP](https://fonts.google.com/noto/specimen/Noto+Serif+JP) and [Klee One](https://fonts.google.com/specimen/Klee+One), subset | Card typefaces | SIL OFL 1.1, texts included |
| [Kanjium](https://github.com/mifunetoshiro/kanjium) `accents.txt`, compressed | Pitch accent | CC BY-SA 4.0 |
| Lookalike kanji, worked out from [KanjiVG](https://kanjivg.tagaini.net)'s strokes | `lookalike-shapes.txt` | CC BY-SA 3.0 |
| [KanjiKodama](https://github.com/luksgrin/KanjiKodama) sound parts, from KANJIDIC2 and KanjiVG | `component-sounds.txt` | CC BY-SA |

Ideas, and in one case an approach, also came from other projects based on Kanji Dojo:

| Project | What came from it | Licence |
| --- | --- | --- |
| [KanjiKodama](https://github.com/luksgrin/KanjiKodama) | Showing the sound part, and saying which kind of reading is asked | Data as above |
| [Kanji Jojo](https://github.com/RudrakshKashyap/Kanji-Jojo) | Your note as a hint | GPL-3.0 |
| [Benkyou Shiro](https://github.com/re-saishun/benkyou-shiro2) | Choosing what a question shows | GPL-3.0 |
| [Eiji](https://github.com/auren0/Eiji) | How searches by meaning are ranked, kanji by meaning, highlighting and recent searches | GPL-3.0 |

Nothing was copied from their code; the search ranking follows Eiji's rules in a query of its own.

## Tests

```
./gradlew :core:jvmTest
```

The fork adds more than 60 test files, including a migration test that runs every migration and compares the result with a fresh install. To run the migration test against a copy of a real database or backup, set `KD_TEST_DB` to its path.

## History by branch

Each branch contains all the earlier ones. There is no `phase-3`: that phase, a new scheduler, hasn't been built.

| Branch | Date (2026) | Commits | Covers |
| --- | --- | --- | --- |
| `notes` | 4 Nov | 7 | Stray-tap crash, notes, practice queue |
| `phase-1` | 5 Nov | 17 | Tests, correct data, upstream bugs |
| `phase-2` | 5 Nov | 20 | Reading practice, audio |
| `phase-4` | 5 to 6 Nov | 11 | Notes folder, flags, sets, word lists |
| `phase-5` | 6 Nov | 10 | Text analysis, lookup, info screens, typefaces, search |
| `phase-6` | 6 Nov | 9 | Dashboard, widget, stats, pitch accent |
| `phase-7` | 6 to 7 Nov | 17 | Quizzes, graded sentences, recently learnt |
| `phase-8` | 24 Nov | 6 | Difficulty by familiarity: typefaces, typed recall, narrowing |
| `phase-9` | 9 Dec | 10 | Mixed review; 9B: vocab practice crash fix, choosing the types and size on a start sheet |
| `other-forks-ideas` | 24 Dec | 9 | Mixed review start fix, part names and sound parts, on or kun label, note as a hint, card sides, search |
| `better-lookalikes` | 25 to 26 Dec | 5 | Lookalike kanji picked by how they are drawn, the public README, builds on GitHub |
| `audio-on-configuration` | 1 Jan 2027 | 3 | The audio switches on the Configuration page, downloads |

The code was written with Claude Code, working from briefs by the author.
