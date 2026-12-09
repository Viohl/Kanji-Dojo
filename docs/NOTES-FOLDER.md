# The notes folder

On Android, the app can be pointed at a folder (Settings, "Notes folder"). It uses that folder to exchange notes, flags, practice sets, session logs and backups with something outside the app. The app doesn't care what that is. This file describes the formats, so anything can sit on the other side.

## Rules

- Every file has exactly one writer. Neither side writes, renames or deletes a file the other side owns.
- Every write goes to a temporary name and is renamed into place, so a sync tool never sends half a file. The app writes `<name>.tmp` in the same folder.
- JSON is UTF-8. Times are ISO 8601 with an offset, for example `2026-11-05T22:52:00+13:00`.
- Readers ignore fields they don't know, so either side can add fields later.

## Item identity

- `type` is `"letter"` (a kanji or kana) or `"word"`.
- `key` is the character for a letter. For a word it's the dictionary `word_id` as text, or `"<kanji_reading>|<kana_reading>"` when there is no `word_id` (the kanji part may be empty).

## Practice types

| Value | Practice |
| --- | --- |
| 0 | Letter writing |
| 1 | Letter reading |
| 10 | Vocab flashcard |
| 11 | Vocab reading |
| 12 | Vocab writing |
| 13 | Vocab meaning quiz |
| 14 | Vocab reverse quiz |
| 20 | Sentence reading |

## Files the app writes

### `my-notes.json`

Your notes, rewritten in batches after any change. The format is shown under `claude-notes.json`. On export, `label` holds the kanji and kana of a word, for people reading the file.

### `my-flags.json`

Open "ask Claude" flags, rewritten whenever one is added, edited or resolved. Resolved flags are left out.

```json
{"version": 1, "generated_at": "…", "flags": [
  {"id": "<uuid>", "type": "word", "key": "1169870", "written": "飲む",
   "practice_type": 11, "text": "optional question", "created_at": "…"}
]}
```

### `sessions/<YYYYMMDD-HHMMSS>-<4 random hex>.jsonl`

One file per finished practice session with at least one review. One JSON object per line:

- First line: `{"kind": "session", "started_at": "…", "ended_at": "…", "app_version": "…", "db_version": 19, "session_kind": "single"}`
- `{"kind": "review", "timestamp": <epoch ms>, "key": "…", "practice_type": 11, "grade": 2, "duration": <ms>, "mistakes": 1, "deck_id": 3, "session_kind": "single"}`, one per review that still exists. Undone reviews are left out.
- `{"kind": "answer", …}`, each matching `review_answer` row with all its columns: `timestamp`, `key`, `practice_type`, `tested_part`, `chosen_answer` (null for "Don't know"), `correct_answer`, `answer_ms`, `part_index`, `answer_mode` (`"pick"` or `"typed"`; a card asked by typing because it is well known is `"typed"` too) and `narrowed`.
  - `narrowed` (`true` or `false`): with "Narrow the options after a pause" on, whether half the wrong options of that part had faded before it was answered. Always `false` for typed answers, and for answers logged before the setting existed (schema version 18).
- `session_kind` (`"single"` or `"mixed"`), on the session line and on each review: `"mixed"` for a mixed review, which takes due cards from several practice types in one session, `"single"` for any other practice. The session line is `"mixed"` if any of its reviews is. Reviews logged before mixed review existed (schema version 18 and older) are `"single"`.
- `{"kind": "card", "key": "…", "practice_type": 11, "status": 2, "stability": …, "difficulty": …, "lapses": …, "repeats": …, "last_review": <epoch ms>, "interval": <ms>}`, the final state of every card reviewed.

For word cards, `review` and `card` lines also carry `word_id`, `kanji`, `kana` and `meaning`. For sentence cards, `key` is the Tatoeba id and `review` lines carry `sentence`.

The app deletes its own session files after 60 days. If you undo on the summary screen, the file already written is withdrawn, and another is written when the session ends again.

### `backups/kanji-dojo-<YYYY-MM-DD>.zip`

The app's normal backup format, written once per study day, the first time the app comes to the foreground. The newest seven are kept.

## Files the app reads

### `claude-notes.json`

Imported when the app starts and when it returns to the foreground, if the file has changed. Claude's notes are replaced to match the file. Your own notes are never touched, and a missing or malformed file changes nothing.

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

`label` is ignored on import.

### `claude-flags-done.json`

Flags that have been dealt with. The app marks them resolved, keeps the reply for the flag's history, and leaves them out of the next `my-flags.json`.

```json
{"version": 1, "generated_at": "…", "done": [
  {"id": "<flag uuid>", "resolved_at": "…", "reply": "optional short reply"}
]}
```

### `claude-sets.json`

Practice sets and word suggestions. The whole file is replaced on each write, and the app replaces all sets and suggestions from it, keeping only which suggestions you have dismissed.

```json
{"version": 1, "generated_at": "…",
 "practice_sets": [
   {"id": "leeches", "title": "Leeches", "description": "Cards with 3+ lapses",
    "items": [{"type": "word", "key": "1169870", "practice_type": 11},
              {"type": "letter", "key": "後", "practice_type": 1}]}
 ],
 "suggestions": [
   {"id": "reading-ch1", "title": "From chapter 1", "description": "…",
    "words": [{"key": "1259290", "written": "見る", "kana": "みる", "meaning": "to see"}]}
 ]}
```

- A practice set refers to cards you already have and never creates any. A word item matches every vocab card of that practice type whose deck entry has that word. Items with no matching card are skipped. Practice type 20 can't be part of a set.
- A suggestion is a list of words you may choose to add to one of your decks. Nothing is added without you.
