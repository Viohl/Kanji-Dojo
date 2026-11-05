import kotlinx.datetime.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import ua.syt0r.kanji.core.flags.FlagsDoneEntry
import ua.syt0r.kanji.core.flags.FlagsDoneFile
import ua.syt0r.kanji.core.flags.ItemFlag
import ua.syt0r.kanji.core.flags.ItemFlagFileFormat
import ua.syt0r.kanji.core.flags.ItemFlagResolution
import ua.syt0r.kanji.core.flags.buildMyFlagsFile
import ua.syt0r.kanji.core.flags.computeFlagResolutions
import ua.syt0r.kanji.core.notes.NoteItemType
import ua.syt0r.kanji.core.notes.NoteTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ItemFlagFilesTest {

    private val now = Instant.fromEpochMilliseconds(9_000)
    private val word = NoteTarget(NoteItemType.Word, "1169870")

    private fun flag(id: String, createdMs: Long = 1_000, resolvedMs: Long? = null, reply: String? = null) = ItemFlag(
        id = id,
        target = word,
        practiceType = 11,
        text = "why?",
        createdAt = Instant.fromEpochMilliseconds(createdMs),
        resolvedAt = resolvedMs?.let { Instant.fromEpochMilliseconds(it) },
        reply = reply
    )

    @Test
    fun myFlagsHasContractFieldsAndLeavesOutResolvedFlags() {
        val file = buildMyFlagsFile(
            flags = listOf(
                flag("b", createdMs = 2_000),
                flag("done", resolvedMs = 3_000),
                flag("a").copy(practiceType = null, text = null, target = NoteTarget.letter("後"))
            ),
            writtenProvider = { if (it == word) "飲む" else it.key },
            generatedAt = "2026-11-05T22:52:00+13:00"
        )
        val root = Json.parseToJsonElement(ItemFlagFileFormat.encode(file)).jsonObject
        assertEquals(setOf("version", "generated_at", "flags"), root.keys)
        assertEquals("1", root.getValue("version").jsonPrimitive.content)

        val flags = root.getValue("flags").jsonArray.map { it.jsonObject }
        assertEquals(listOf("a", "b"), flags.map { it.getValue("id").jsonPrimitive.content })

        val fields = setOf("id", "type", "key", "written", "practice_type", "text", "created_at")
        assertEquals(fields, flags[0].keys)
        assertEquals(fields, flags[1].keys)
        assertEquals(JsonNull, flags[0]["practice_type"])
        assertEquals(JsonNull, flags[0]["text"])
        assertEquals("letter", flags[0].getValue("type").jsonPrimitive.content)
        assertEquals("後", flags[0].getValue("written").jsonPrimitive.content)

        assertEquals("word", flags[1].getValue("type").jsonPrimitive.content)
        assertEquals("1169870", flags[1].getValue("key").jsonPrimitive.content)
        assertEquals("飲む", flags[1].getValue("written").jsonPrimitive.content)
        assertEquals("11", flags[1].getValue("practice_type").jsonPrimitive.content)
        assertTrue(flags[1].getValue("created_at").jsonPrimitive.content.contains('T'))
    }

    @Test
    fun doneFileParsesAndIgnoresUnknownFields() {
        val file = ItemFlagFileFormat.parseDone(
            """{"version": 1, "generated_at": "x", "extra": 1, "done": [
                {"id": "a", "resolved_at": "2026-11-05T22:52:00+13:00", "reply": "ok", "other": true},
                {"id": "b"}
            ]}"""
        ).getOrThrow()
        assertEquals(
            listOf(
                FlagsDoneEntry("a", "2026-11-05T22:52:00+13:00", "ok"),
                FlagsDoneEntry("b", null, null)
            ),
            file.done
        )
    }

    @Test
    fun malformedOrUnknownVersionDoneFileFails() {
        assertTrue(ItemFlagFileFormat.parseDone("{oops").isFailure)
        assertTrue(ItemFlagFileFormat.parseDone("""{"version": 2, "done": []}""").isFailure)
    }

    @Test
    fun matchingFlagsAreResolvedKeepingTheReply() {
        val resolutions = computeFlagResolutions(
            file = FlagsDoneFile(
                1,
                listOf(
                    FlagsDoneEntry("a", "2026-11-05T22:52:00+13:00", "because"),
                    FlagsDoneEntry("unknown", null, "nothing to match"),
                    FlagsDoneEntry("noTime", "not a time", " ")
                )
            ),
            flags = listOf(flag("a"), flag("noTime"), flag("untouched")),
            now = now
        )
        assertEquals(
            listOf(
                ItemFlagResolution("a", Instant.parse("2026-11-05T09:52:00Z"), "because"),
                ItemFlagResolution("noTime", now, null)
            ),
            resolutions
        )
    }

    @Test
    fun alreadyImportedEntryChangesNothingButANewReplyIsKept() {
        val done = flag("a", resolvedMs = 3_000, reply = "because")
        assertEquals(
            emptyList(),
            computeFlagResolutions(FlagsDoneFile(1, listOf(FlagsDoneEntry("a", null, "because"))), listOf(done), now)
        )
        assertEquals(
            listOf(ItemFlagResolution("a", done.resolvedAt!!, "better answer")),
            computeFlagResolutions(FlagsDoneFile(1, listOf(FlagsDoneEntry("a", null, "better answer"))), listOf(done), now)
        )
    }

}
