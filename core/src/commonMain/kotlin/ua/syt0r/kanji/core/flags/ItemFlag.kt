package ua.syt0r.kanji.core.flags

import kotlinx.datetime.Instant
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import ua.syt0r.kanji.core.notes.NoteTarget
import ua.syt0r.kanji.core.notes.NotesFileFormat

/** An "ask Claude" flag. Open until Claude's `claude-flags-done.json` resolves it. */
data class ItemFlag(
    val id: String,
    val target: NoteTarget,
    /** Null when flagged from an info screen rather than a card. */
    val practiceType: Long?,
    val text: String?,
    val createdAt: Instant,
    val resolvedAt: Instant? = null,
    val reply: String? = null
)

data class ItemFlagResolution(
    val id: String,
    val resolvedAt: Instant,
    val reply: String?
)

object ItemFlagFiles {
    const val CURRENT_VERSION = 1
    const val MY_FLAGS_FILE_NAME = "my-flags.json"
    const val FLAGS_DONE_FILE_NAME = "claude-flags-done.json"
}

@Serializable
data class MyFlagsFile(
    val version: Int,
    @SerialName("generated_at") val generatedAt: String,
    val flags: List<MyFlagsFileEntry>
)

// Optional values are written as null rather than left out, so that a reader finds every field
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class MyFlagsFileEntry(
    val id: String,
    val type: String,
    val key: String,
    val written: String,
    @SerialName("practice_type") @EncodeDefault val practiceType: Long? = null,
    @EncodeDefault val text: String? = null,
    @SerialName("created_at") val createdAt: String
)

@Serializable
data class FlagsDoneFile(
    val version: Int,
    val done: List<FlagsDoneEntry>
)

@Serializable
data class FlagsDoneEntry(
    val id: String,
    @SerialName("resolved_at") val resolvedAt: String? = null,
    val reply: String? = null
)

object ItemFlagFileFormat {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    fun encode(file: MyFlagsFile): String = json.encodeToString(MyFlagsFile.serializer(), file)

    /** Fails on malformed JSON or an unknown version. */
    fun parseDone(content: String): Result<FlagsDoneFile> = runCatching {
        val file = json.decodeFromString(FlagsDoneFile.serializer(), content)
        require(file.version == ItemFlagFiles.CURRENT_VERSION) {
            "Unsupported flags file version ${file.version}"
        }
        file
    }

}

/** Builds `my-flags.json`: open flags only, oldest first. */
fun buildMyFlagsFile(
    flags: List<ItemFlag>,
    writtenProvider: (NoteTarget) -> String,
    generatedAt: String
): MyFlagsFile = MyFlagsFile(
    version = ItemFlagFiles.CURRENT_VERSION,
    generatedAt = generatedAt,
    flags = flags.filter { it.resolvedAt == null }
        .sortedBy { it.createdAt }
        .map {
            MyFlagsFileEntry(
                id = it.id,
                type = it.target.type.value,
                key = it.target.key,
                written = writtenProvider(it.target),
                practiceType = it.practiceType,
                text = it.text,
                createdAt = NotesFileFormat.formatTimestamp(it.createdAt)
            )
        }
)

/**
 * What `claude-flags-done.json` changes: flags it names that are open, or whose reply is different.
 * Entries for flags I've since removed match nothing. A bad or missing time doesn't lose the reply.
 */
fun computeFlagResolutions(
    file: FlagsDoneFile,
    flags: List<ItemFlag>,
    now: Instant
): List<ItemFlagResolution> {
    val flagsById = flags.associateBy { it.id }
    return file.done.mapNotNull { entry ->
        val flag = flagsById[entry.id] ?: return@mapNotNull null
        val reply = entry.reply?.takeIf { it.isNotBlank() }
        if (flag.resolvedAt != null && flag.reply == reply) return@mapNotNull null
        ItemFlagResolution(
            id = flag.id,
            resolvedAt = flag.resolvedAt
                ?: entry.resolvedAt?.let { runCatching { Instant.parse(it) }.getOrNull() }
                ?: now,
            reply = reply
        )
    }
}
