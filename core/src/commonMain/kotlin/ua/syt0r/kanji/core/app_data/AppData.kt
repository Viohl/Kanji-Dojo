package ua.syt0r.kanji.core.app_data

import ua.syt0r.kanji.core.japanese.ReadingOrigin
import ua.syt0r.kanji.core.japanese.classifyReadingParts
import kotlinx.coroutines.Deferred
import kotlinx.serialization.Serializable
import ua.syt0r.kanji.BuildConfig
import ua.syt0r.kanji.core.app_data.data.CharacterRadical
import ua.syt0r.kanji.core.app_data.data.DetailedJapaneseWord
import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.app_data.data.JapaneseWord
import ua.syt0r.kanji.core.app_data.data.KanjiData
import ua.syt0r.kanji.core.app_data.data.RadicalData
import ua.syt0r.kanji.core.app_data.data.ReadingType
import ua.syt0r.kanji.core.app_data.db.AppDataDatabase
import ua.syt0r.kanji.core.japanese.WordSearchQuery

const val AppDataDatabaseVersion: Long = BuildConfig.appDataDatabaseVersion.toLong()
const val AppDataDatabaseResourceName: String = BuildConfig.appDataAssetName

interface AppDataDatabaseProvider {
    fun provideAsync(): Deferred<AppDataDatabase>
}

interface AppDataRepository {

    suspend fun getStrokes(character: String): List<String>
    suspend fun getRadicalsInCharacter(character: String): List<CharacterRadical>

    suspend fun getMeanings(kanji: String): List<String>
    suspend fun getReadings(kanji: String): Map<String, ReadingType>
    suspend fun getClassificationsForKanji(kanji: String): List<String>
    suspend fun getKanjiForClassification(classification: String): List<String>
    suspend fun getCharacterReadingsOfLength(length: Int, limit: Int): List<String>
    suspend fun getData(kanji: String): KanjiData?

    suspend fun getRadicals(): List<RadicalData>
    suspend fun getCharactersWithRadicals(radicals: List<String>): List<String>

    /** Other kanji with any radical in common with [kanji], most common kanji first. */
    suspend fun getKanjiSharingRadicals(kanji: String, limit: Int): List<String>

    /** Kanji with at least two components in common with [kanji], with their stroke counts. */
    suspend fun getLookalikeCandidates(kanji: String): List<LookalikeCandidate>
    suspend fun getStrokeCount(character: String): Int

    /** Kanji read exactly [kana] (hiragana), on or kun, most common first. */
    suspend fun searchKanjiByReading(kana: String, limit: Int): List<String>

    /** Kanji with the English [meaning], or with it as a word of a meaning, the closest and most common first. */
    suspend fun searchKanjiByMeaning(meaning: String, limit: Int): List<String>

    suspend fun getAllRadicalsInCharactersWithSelectedRadicals(radicals: Set<String>): List<String>

    suspend fun getWordsWithTextCount(text: String): Int
    suspend fun getWordsWithText(
        text: String,
        offset: Int = 0,
        limit: Int = Int.MAX_VALUE
    ): List<JapaneseWord>

    /** Words for the search field's text, best match first; see [WordSearchQuery]. */
    suspend fun searchWords(query: WordSearchQuery, offset: Int, limit: Int): List<JapaneseWord>
    suspend fun getSearchWordsCount(query: WordSearchQuery): Int

    suspend fun getWordExamples(letter: String): List<JapaneseWord>

    suspend fun getWord(id: Long, kanjiReading: String?, kanaReading: String): JapaneseWord?

    /** Every kana reading the dictionary has for this written form, across all its entries. */
    suspend fun getWordReadings(kanjiReading: String): List<String>

    /** Words read exactly [kana] (one per dictionary entry), most common first. */
    suspend fun getWordsReadAs(kana: String, limit: Int): List<JapaneseWord>

    /**
     * Common words with a sense of one of [partOfSpeech] (as in [JapaneseWord.partOfSpeechList]),
     * in random order.
     */
    suspend fun getRandomWordsWithPartOfSpeech(partOfSpeech: List<String>, limit: Int): List<JapaneseWord>

    /** Furigana worked out from the kanji's readings, for a word the dictionary has none for. */
    suspend fun getAlignedFurigana(kanjiReading: String, kanaReading: String): FuriganaString

    /** Whether each part of [furigana] is an on or kun reading, as in [classifyReadingParts]. */
    suspend fun getReadingOrigins(furigana: FuriganaString): List<ReadingOrigin?>

    suspend fun findWords(
        id: Long?,
        kanjiReading: String?,
        kanaReading: String?
    ): List<JapaneseWord>

    suspend fun getKanaWordsWithTextCount(text: String): Int
    suspend fun getKanaWords(char: String, limit: Int, offset: Int): List<JapaneseWord>
    suspend fun getDetailedWord(id: Long): DetailedJapaneseWord?

    suspend fun getImportDeckWordsCount(classification: String): Int
    suspend fun getImportDeckWords(classification: String): List<ImportDeckWord>

    suspend fun getSentencesWithTextCount(text: String): Int
    suspend fun getSentencesWithText(
        text: String,
        offset: Int = 0,
        limit: Int = Int.MAX_VALUE
    ): List<Sentence>

    /**
     * Sentences the dictionary links to this word, best score first. Unlike
     * [getSentencesWithText] these really use the word, not just contain the same characters.
     */
    suspend fun getExampleSentences(
        text: String,
        entryId: Long?,
        limit: Int
    ): List<Sentence>

    suspend fun getWordSenses(idList: Set<Long>): List<VocabSenseGroup>

    /** Every bundled sentence, as stored (furigana still encoded). */
    suspend fun getAllSentences(): List<StoredSentence>

    suspend fun getSentence(tatoebaId: Long): SentenceWithId?

    /**
     * Dictionary entries with a written form or a kana reading from the given sets, by that form;
     * one query for many forms, which the per-word lookups can't match for speed.
     */
    suspend fun findEntryIdsByForms(kanji: Set<String>, kana: Set<String>): EntryIdsByForm

}

data class LookalikeCandidate(
    val kanji: String,
    val sharedComponents: Int,
    val strokes: Int,
    val frequency: Int?
)

data class ImportDeckWord(
    val id: Long,
    val kanji: String?,
    val kana: String,
    val meaning: String?
)

class VocabSenseGroup(
    val wordId: Long,
    val senseList: List<Sense>
) {

    data class Sense(
        val glossary: List<String>,
        val kanjiRestrictions: List<String>,
        val kanaRestrictions: List<String>
    )

    private fun getMatchingSense(kanjiReading: String?, kanaReading: String): Sense {
        return senseList.first {
            val kanjiCheck = kanjiReading == null ||
                    it.kanjiRestrictions.isEmpty() ||
                    it.kanjiRestrictions.contains(kanjiReading)
            val kanaCheck = it.kanaRestrictions.isEmpty() ||
                    it.kanaRestrictions.contains(kanaReading)
            kanjiCheck && kanaCheck
        }
    }

    fun getMatchingMeaning(kanjiReading: String?, kanaReading: String): String {
        return getMatchingSense(kanjiReading, kanaReading).glossary.joinToString()
    }

}

class EntryIdsByForm(
    val byKanji: Map<String, List<Long>>,
    val byKana: Map<String, List<Long>>
)

class SentenceWithId(val tatoebaId: Long, val sentence: Sentence)

/** A sentence row of the dictionary; [furigana] is in its stored encoding. */
data class StoredSentence(
    val tatoebaId: Long,
    val text: String,
    val translation: String,
    val score: Double,
    val furigana: String
)

data class Sentence(
    val value: String,
    val translation: String,
    val furigana: FuriganaString
)

@Serializable
sealed interface WordClassification {

    val dbValue: String

    @Serializable
    data class JLPT(
        val level: Int
    ) : WordClassification {

        override val dbValue: String = "n$level"

        companion object {
            val all: List<JLPT> = (5 downTo 1).map { JLPT(it) }
        }
    }

    @Serializable
    data class Other(
        val index: Int
    ) : WordClassification {

        override val dbValue: String = "o$index"

        companion object {
            val all: List<Other> = (1..12).map { Other(it) }
        }
    }

}