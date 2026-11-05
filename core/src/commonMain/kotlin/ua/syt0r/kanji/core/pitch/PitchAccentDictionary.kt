package ua.syt0r.kanji.core.pitch

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async

/**
 * Pitch accents from the Kanjium project's `accents.txt` (CC BY-SA 4.0): one line per entry,
 * `written form <tab> reading <tab> accent numbers`. Entries of kana words have no reading column
 * filled, and are found by their reading alone. Loaded on first use.
 */
class PitchAccentDictionary(
    private val loadText: suspend () -> String,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
) {

    private class Data(
        val byWrittenAndReading: Map<Pair<String, String>, List<Int>>,
        val byReading: Map<String, List<Int>>
    )

    private val data: Deferred<Data> = scope.async(start = kotlinx.coroutines.CoroutineStart.LAZY) {
        runCatching { parse(loadText()) }.getOrElse { Data(emptyMap(), emptyMap()) }
    }

    /**
     * The accents of a word; empty when unknown. A word with a written form is looked up by it and
     * its reading, a kana word (no written form, or the same as the reading) by reading only.
     */
    suspend fun lookup(writtenForm: String?, reading: String): List<Int> {
        val d = data.await()
        val kana = PitchAccent.toHiragana(reading)
        val written = writtenForm?.takeIf { it.isNotBlank() }
        if (written != null && PitchAccent.toHiragana(written) != kana) {
            return d.byWrittenAndReading[written to kana].orEmpty()
        }
        return d.byReading[kana].orEmpty()
    }

    companion object {


        private fun parse(text: String): Data {
            val byBoth = HashMap<Pair<String, String>, List<Int>>(150_000)
            val byReading = HashMap<String, List<Int>>(30_000)
            text.lineSequence().forEach { line ->
                val columns = line.split('\t')
                if (columns.size < 3) return@forEach
                val written = columns[0]
                val reading = PitchAccent.toHiragana(columns[1].ifEmpty { written })
                val accents = parseAccents(columns[2])
                if (accents.isEmpty()) return@forEach
                byBoth[written to reading] = accents
                if (columns[1].isEmpty() || PitchAccent.toHiragana(written) == reading) {
                    byReading.putIfAbsent(reading, accents)
                }
            }
            return Data(byBoth, byReading)
        }

        /** `0`, `1,3`, or with part-of-speech tags such as `(名)2,(代)2,0`; tags are ignored. */
        fun parseAccents(field: String): List<Int> {
            return field.split(',')
                .mapNotNull { it.substringAfterLast(')').trim().toIntOrNull() }
                .distinct()
        }

    }

}
