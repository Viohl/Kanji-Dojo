import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.FixedOffsetTimeZone
import ua.syt0r.kanji.core.notes.ClaudeNotesImportPlan
import ua.syt0r.kanji.core.notes.ItemNote
import ua.syt0r.kanji.core.notes.NoteAuthor
import ua.syt0r.kanji.core.notes.NoteItemType
import ua.syt0r.kanji.core.notes.NoteTarget
import ua.syt0r.kanji.core.notes.NotesFile
import ua.syt0r.kanji.core.notes.NotesFileEntry
import ua.syt0r.kanji.core.notes.NotesFileFormat
import ua.syt0r.kanji.core.notes.buildMyNotesFile
import ua.syt0r.kanji.core.notes.claudeNoteTextHash
import ua.syt0r.kanji.core.notes.computeClaudeNotesImport
import ua.syt0r.kanji.core.notes.findUnreadClaudeNotes
import ua.syt0r.kanji.core.notes.planClaudeNotesImport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ClaudeNotesImportTest {

    private val earlier = Instant.fromEpochMilliseconds(1_000)
    private val now = Instant.fromEpochMilliseconds(2_000)

    private val aji = NoteTarget.letter("味")
    private val gohan = NoteTarget(NoteItemType.Word, "1588120")
    private val ka = NoteTarget.letter("か")

    private fun claude(target: NoteTarget, text: String) =
        ItemNote(target, NoteAuthor.Claude, text, earlier)

    private fun mine(target: NoteTarget, text: String) =
        ItemNote(target, NoteAuthor.Me, text, earlier)

    private fun file(vararg entries: NotesFileEntry) = NotesFile(
        version = 1,
        generatedAt = "2026-11-04T12:00:00+13:00",
        notes = entries.toList()
    )

    private fun entry(target: NoteTarget, text: String, label: String? = null) =
        NotesFileEntry(target.type.value, target.key, text, label)

    private fun assertNoMyNotesTouched(
        current: List<ItemNote>,
        upserts: List<ItemNote>,
        deletes: List<NoteTarget>
    ) {
        assertTrue(upserts.all { it.author == NoteAuthor.Claude })
        // Deletes are applied with author = claude only; check none targets a note of mine alone
        val claudeTargets = current.filter { it.author == NoteAuthor.Claude }.map { it.target }
        assertTrue(deletes.all { it in claudeTargets })
    }

    @Test
    fun newNotesAreAdded() {
        val current = listOf(mine(aji, "my mnemonic"))
        val changes = computeClaudeNotesImport(
            file(entry(aji, "mouth + not yet"), entry(gohan, "rice", label = "御飯 ごはん")),
            current,
            now
        )
        assertEquals(
            listOf(
                ItemNote(aji, NoteAuthor.Claude, "mouth + not yet", now),
                ItemNote(gohan, NoteAuthor.Claude, "rice", now)
            ),
            changes.upserts
        )
        assertEquals(emptyList(), changes.deletes)
        assertNoMyNotesTouched(current, changes.upserts, changes.deletes)
    }

    @Test
    fun changedNotesAreUpdatedAndUnchangedOnesLeftAlone() {
        val current = listOf(claude(aji, "old"), claude(gohan, "same"), mine(aji, "mine"))
        val changes = computeClaudeNotesImport(
            file(entry(aji, "new"), entry(gohan, "same")),
            current,
            now
        )
        assertEquals(listOf(ItemNote(aji, NoteAuthor.Claude, "new", now)), changes.upserts)
        assertEquals(emptyList(), changes.deletes)
        assertNoMyNotesTouched(current, changes.upserts, changes.deletes)
    }

    @Test
    fun notesMissingFromFileAreDeleted() {
        val current = listOf(
            claude(aji, "keep"),
            claude(gohan, "gone"),
            mine(gohan, "my note on a word Claude dropped"),
            mine(ka, "my note on an item Claude never covered")
        )
        val changes = computeClaudeNotesImport(file(entry(aji, "keep")), current, now)
        assertEquals(emptyList(), changes.upserts)
        assertEquals(listOf(gohan), changes.deletes)
        assertNoMyNotesTouched(current, changes.upserts, changes.deletes)
    }

    @Test
    fun emptyFileDeletesAllOfClaudesNotesButNoneOfMine() {
        val current = listOf(claude(aji, "a"), claude(gohan, "b"), mine(aji, "c"), mine(ka, "d"))
        val changes = computeClaudeNotesImport(file(), current, now)
        assertEquals(emptyList(), changes.upserts)
        assertEquals(setOf(aji, gohan), changes.deletes.toSet())
        assertNoMyNotesTouched(current, changes.upserts, changes.deletes)
    }

    @Test
    fun myNoteWithSameTextAsFileDoesNotCountAsClaudes() {
        val current = listOf(mine(aji, "same text"))
        val changes = computeClaudeNotesImport(file(entry(aji, "same text")), current, now)
        assertEquals(listOf(ItemNote(aji, NoteAuthor.Claude, "same text", now)), changes.upserts)
        assertNoMyNotesTouched(current, changes.upserts, changes.deletes)
    }

    @Test
    fun blankEntriesCountAsNoNoteAndLastDuplicateWins() {
        val current = listOf(claude(aji, "old"))
        val changes = computeClaudeNotesImport(
            file(entry(aji, "   "), entry(gohan, "first"), entry(gohan, "second")),
            current,
            now
        )
        assertEquals(listOf(ItemNote(gohan, NoteAuthor.Claude, "second", now)), changes.upserts)
        assertEquals(listOf(aji), changes.deletes)
    }

    @Test
    fun validFileIsParsedAndLabelIgnored() {
        val raw = """
            {
              "version": 1,
              "generated_at": "2026-11-04T12:00:00+13:00",
              "notes": [
                { "type": "letter", "key": "味", "text": "taste" },
                { "type": "word", "key": "1588120", "text": "rice", "label": "御飯 ごはん", "extra": 1 }
              ]
            }
        """.trimIndent()
        val plan = planClaudeNotesImport(raw, listOf(mine(aji, "mine")), now)
        assertIs<ClaudeNotesImportPlan.Apply>(plan)
        assertEquals(2, plan.changes.upserts.size)
        assertTrue(plan.changes.upserts.all { it.author == NoteAuthor.Claude })
    }

    @Test
    fun malformedFilesChangeNothing() {
        val current = listOf(claude(aji, "a"), mine(aji, "b"))
        val malformed = listOf(
            "",
            "not json",
            "{ \"version\": 1, \"notes\": [ { \"type\": \"letter\", \"key\": \"味\" ",
            "{ \"version\": 1 }",
            "{ \"version\": 2, \"notes\": [] }",
            "{ \"version\": 1, \"notes\": [ { \"type\": \"sentence\", \"key\": \"x\", \"text\": \"y\" } ] }",
            "{ \"version\": 1, \"notes\": [ { \"type\": \"letter\", \"key\": \"\", \"text\": \"y\" } ] }",
            "{ \"version\": 1, \"notes\": [ { \"type\": \"letter\", \"key\": \"味\" } ] }",
            "[]"
        )
        malformed.forEach { raw ->
            val plan = planClaudeNotesImport(raw, current, now)
            assertIs<ClaudeNotesImportPlan.Invalid>(plan, "Expected invalid for: $raw")
        }
    }

    @Test
    fun fingerprintChangesWithContent() {
        val a = planClaudeNotesImport(
            NotesFileFormat.encode(file(entry(aji, "a"))), emptyList(), now
        ) as ClaudeNotesImportPlan.Apply
        val b = planClaudeNotesImport(
            NotesFileFormat.encode(file(entry(aji, "b"))), emptyList(), now
        ) as ClaudeNotesImportPlan.Apply
        val aAgain = planClaudeNotesImport(
            NotesFileFormat.encode(file(entry(aji, "a"))), emptyList(), now
        ) as ClaudeNotesImportPlan.Apply
        assertTrue(a.fingerprint != b.fingerprint)
        assertEquals(a.fingerprint, aAgain.fingerprint)
    }

    @Test
    fun exportContainsOnlyMyNotesWithWordLabels() {
        val notes = listOf(
            mine(gohan, "rice"),
            mine(aji, "taste"),
            claude(ka, "not mine"),
            mine(NoteTarget.word(null, null, "する"), "do")
        )
        val file = buildMyNotesFile(
            myNotes = notes,
            labelProvider = { if (it == gohan) "御飯 ごはん" else "する" },
            generatedAt = "2026-11-04T12:00:00+13:00"
        )
        assertEquals(
            listOf(
                NotesFileEntry("letter", "味", "taste", null),
                NotesFileEntry("word", "1588120", "rice", "御飯 ごはん"),
                NotesFileEntry("word", "|する", "do", "する")
            ),
            file.notes
        )
        // Round trip, and no "label" key for letters
        val encoded = NotesFileFormat.encode(file)
        assertEquals(file, NotesFileFormat.parse(encoded).getOrThrow())
        assertEquals(2, Regex("\"label\"").findAll(encoded).count(), encoded)
    }

    @Test
    fun timestampHasLocalOffset() {
        val instant = Instant.parse("2026-11-03T23:00:00Z")
        val zone: TimeZone = FixedOffsetTimeZone(UtcOffset(hours = 13))
        assertEquals("2026-11-04T12:00:00+13:00", NotesFileFormat.formatTimestamp(instant, zone))
    }

    @Test
    fun wordKeyUsesDictionaryIdElseReadings() {
        assertEquals("1588120", NoteTarget.word(1588120, "御飯", "ごはん").key)
        assertEquals("御飯|ごはん", NoteTarget.word(null, "御飯", "ごはん").key)
        assertEquals("|ごはん", NoteTarget.word(null, null, "ごはん").key)
    }

}

class UnreadClaudeNotesTest {

    private val note = ItemNote(NoteTarget.letter("味"), NoteAuthor.Claude, "text", Instant.fromEpochMilliseconds(1))

    @Test
    fun aNewNoteIsUnreadUntilSeen() {
        assertEquals(listOf(note), findUnreadClaudeNotes(listOf(note), emptyMap()))
        assertEquals(
            emptyList(),
            findUnreadClaudeNotes(listOf(note), mapOf(note.target to claudeNoteTextHash("text")))
        )
    }

    @Test
    fun aChangedNoteIsUnreadAgainAndAChangeBackIsNot() {
        val seen = mapOf(note.target to claudeNoteTextHash("text"))
        val changed = note.copy(text = "text!")
        assertEquals(listOf(changed), findUnreadClaudeNotes(listOf(changed), seen))
        assertEquals(emptyList(), findUnreadClaudeNotes(listOf(note), seen))
    }

    @Test
    fun theHashIsStableAndTellsTextsApart() {
        assertEquals("af63dc4c8601ec8c", claudeNoteTextHash("a"))
        assertEquals("cbf29ce484222325", claudeNoteTextHash(""))
        assertTrue(claudeNoteTextHash("味") != claudeNoteTextHash("未"))
    }

}
