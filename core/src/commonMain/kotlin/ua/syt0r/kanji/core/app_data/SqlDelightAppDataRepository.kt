package ua.syt0r.kanji.core.app_data

import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import ua.syt0r.kanji.core.app_data.data.CharacterRadical
import ua.syt0r.kanji.core.japanese.WordSearchQuery
import ua.syt0r.kanji.core.japanese.hiraganaToKatakanaText
import ua.syt0r.kanji.core.app_data.data.DetailedJapaneseWord
import ua.syt0r.kanji.core.app_data.data.DetailedVocabReading
import ua.syt0r.kanji.core.app_data.data.DetailedVocabSense
import ua.syt0r.kanji.core.app_data.data.FuriganaDBEntityCreator
import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.app_data.data.FuriganaStringCompound
import ua.syt0r.kanji.core.app_data.data.JapaneseWord
import ua.syt0r.kanji.core.app_data.data.KanjiData
import ua.syt0r.kanji.core.app_data.data.RadicalData
import ua.syt0r.kanji.core.app_data.data.ReadingType
import ua.syt0r.kanji.core.app_data.data.VocabReading
import ua.syt0r.kanji.core.app_data.data.VocabReadingInfo
import ua.syt0r.kanji.core.appdata.db.GetVocabKanaElementsWithDetails
import ua.syt0r.kanji.core.appdata.db.GetVocabKanjiElementsWithDetails
import ua.syt0r.kanji.core.appdata.db.GetVocabSensesWithDetails
import ua.syt0r.kanji.core.app_data.db.AppDataDatabase
import ua.syt0r.kanji.core.appdata.db.LettersQueries
import ua.syt0r.kanji.core.appdata.db.VocabQueries
import ua.syt0r.kanji.core.japanese.CachingReadingAligner
import ua.syt0r.kanji.core.japanese.CachingReadingClassifier
import ua.syt0r.kanji.core.japanese.ReadingOrigin
import ua.syt0r.kanji.core.japanese.hasCharactersToRead
import ua.syt0r.kanji.core.logger.Logger

class SqlDelightAppDataRepository(
    private val deferredDatabase: Deferred<AppDataDatabase>
) : AppDataRepository {

    // Only runs after the database has been awaited, by a query or getAlignedFurigana
    @OptIn(ExperimentalCoroutinesApi::class)
    private val readingAligner = CachingReadingAligner { kanji ->
        deferredDatabase.getCompleted().lettersQueries.getKanjiReadings(kanji).executeAsList()
            .map { it.reading }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val readingClassifier = CachingReadingClassifier { kanji ->
        deferredDatabase.getCompleted().lettersQueries.getKanjiReadings(kanji).executeAsList()
            .mapNotNull { row ->
                val type = ReadingType.entries.find { it.value == row.reading_type }
                    ?: return@mapNotNull null
                row.reading to type
            }
            .toMap()
    }

    private suspend fun <T> lettersQuery(
        transactionScope: LettersQueries.() -> T
    ): T {
        val queries = deferredDatabase.await().lettersQueries
        return queries.transactionWithResult { queries.transactionScope() }
    }

    private suspend fun <T> vocabQuery(
        transactionScope: VocabQueries.() -> T
    ): T {
        val queries = deferredDatabase.await().vocabQueries
        return queries.transactionWithResult { queries.transactionScope() }
    }

    override suspend fun getStrokes(character: String): List<String> = lettersQuery {
        getStrokes(character).executeAsList()
    }

    override suspend fun getRadicalsInCharacter(
        character: String
    ): List<CharacterRadical> = lettersQuery {
        getCharacterRadicals(character).executeAsList().map {
            it.run {
                CharacterRadical(
                    character = character,
                    radical = radical,
                    startPosition = start_stroke.toInt(),
                    strokesCount = strokes_count.toInt()
                )
            }
        }
    }

    override suspend fun getMeanings(kanji: String): List<String> = lettersQuery {
        getKanjiMeanings(kanji).executeAsList()
    }

    override suspend fun getReadings(
        kanji: String
    ): Map<String, ReadingType> = lettersQuery {
        getKanjiReadings(kanji).executeAsList().associate { readingData ->
            readingData.reading to ReadingType.entries
                .find { it.value == readingData.reading_type }!!
        }
    }

    override suspend fun getClassificationsForKanji(kanji: String): List<String> = lettersQuery {
        getClassificationsForKanji(kanji).executeAsList()
    }

    override suspend fun getKanjiForClassification(
        classification: String
    ): List<String> = lettersQuery {
        getKanjiWithClassification(classification).executeAsList()
    }

    override suspend fun getCharacterReadingsOfLength(
        length: Int, limit: Int
    ): List<String> = vocabQuery {
        getVocabKanaReadingsOfLength(length.toLong(), limit.toLong()).executeAsList()
    }

    override suspend fun getData(kanji: String): KanjiData? = lettersQuery {
        getKanjiData(kanji).executeAsOneOrNull()?.run {
            KanjiData(
                kanji = kanji, frequency = frequency?.toInt(), variantFamily = variantFamily
            )
        }
    }

    override suspend fun getRadicals(): List<RadicalData> = lettersQuery {
        getRadicals().executeAsList().map { RadicalData(it.radical, it.strokesCount.toInt()) }
    }

    override suspend fun getCharactersWithRadicals(
        radicals: List<String>
    ): List<String> = lettersQuery {
        getCharsWithRadicals(radicals, radicals.size.toLong()).executeAsList()
    }

    override suspend fun getKanjiSharingRadicals(
        kanji: String,
        limit: Int
    ): List<String> = lettersQuery {
        getKanjiSharingRadicals(kanji, limit.toLong()).executeAsList()
    }

    override suspend fun getLookalikeCandidates(
        kanji: String
    ): List<LookalikeCandidate> = lettersQuery {
        getLookalikeCandidates(kanji).executeAsList().map {
            LookalikeCandidate(
                kanji = it.kanji,
                sharedComponents = it.shared.toInt(),
                strokes = it.strokes.toInt(),
                frequency = it.frequency?.toInt()
            )
        }
    }

    override suspend fun searchKanjiByReading(kana: String, limit: Int): List<String> = lettersQuery {
        searchKanjiByReading(
            kana = kana,
            katakana = kana.hiraganaToKatakanaText(),
            hyphenKana = "-$kana",
            kanaStem = kana.escapedForLike() + ".%",
            hyphenKanaStem = "-" + kana.escapedForLike() + ".%",
            limit = limit.toLong()
        ).executeAsList()
    }

    override suspend fun searchKanjiByMeaning(meaning: String, limit: Int): List<String> = lettersQuery {
        searchKanjiByMeaning(
            meaning = meaning,
            wholeWord = "% " + meaning.escapedForLike() + " %",
            limit = limit.toLong()
        ).executeAsList()
    }

    override suspend fun getStrokeCount(character: String): Int = lettersQuery {
        getStrokeCount(character).executeAsOne().toInt()
    }

    override suspend fun getAllRadicalsInCharactersWithSelectedRadicals(
        radicals: Set<String>
    ): List<String> = lettersQuery {
        getAllRadicalsInCharactersWithSelectedRadicals(
            radicals,
            radicals.size.toLong()
        ).executeAsList()
    }


    override suspend fun getWordsWithTextCount(text: String): Int = vocabQuery {
        getCountOfVocabReadingsWithText(text = text, includeKanjiReadings = true).executeAsOne()
            .toInt()
    }

    override suspend fun getWordsWithText(
        text: String, offset: Int, limit: Int
    ): List<JapaneseWord> = vocabQuery {
        getVocabReadingsWithText(text, true, offset.toLong(), limit.toLong())
            .executeAsList()
            .map { element ->
                getWord(
                    id = element.entry_id,
                    kanaReading = element.reading.takeIf { element.isKana == 1L },
                    kanjiReading = element.reading.takeIf { element.isKana == 0L }
                )!!
            }
    }

    override suspend fun searchWords(
        query: WordSearchQuery,
        offset: Int,
        limit: Int
    ): List<JapaneseWord> = vocabQuery {
        if (query.isEmpty) return@vocabQuery emptyList()
        val p = query.toSqlParameters()
        val hits = searchVocabEntries(
            written = p.written, kana = p.kana, katakana = p.katakana,
            kanaPrefix = p.kanaPrefix, katakanaPrefix = p.katakanaPrefix,
            writtenPrefix = p.writtenPrefix, writtenContained = p.writtenContained,
            kanaContained = p.kanaContained, katakanaContained = p.katakanaContained,
            meaning = p.meaning, meaningPrefix = p.meaningPrefix, meaningWord = p.meaningWord,
            meaningWithNote = p.meaningWithNote, toMeaning = p.toMeaning,
            toMeaningWithNote = p.toMeaningWithNote, meaningWholeWord = p.meaningWholeWord,
            offset = offset.toLong(), limit = limit.toLong()
        ).executeAsList()
        val words = getDetailedWordsInternal(hits.map { it.entry_id })
        hits.mapNotNull { hit ->
            val word = words[hit.entry_id] ?: return@mapNotNull null
            when (hit.isKana) {
                // The first reading, which is the usual way to write the word, of the sense that means this
                2L -> word.toWord(null, null, meaning = query.meaning)
                1L -> word.toWord(kanaReading = hit.reading, kanjiReading = null)
                else -> word.toWord(kanaReading = null, kanjiReading = hit.reading)
            }
        }
    }

    override suspend fun getSearchWordsCount(query: WordSearchQuery): Int = vocabQuery {
        if (query.isEmpty) return@vocabQuery 0
        val p = query.toSqlParameters()
        countSearchVocabEntries(
            written = p.written, kana = p.kana,
            kanaPrefix = p.kanaPrefix, katakanaPrefix = p.katakanaPrefix,
            writtenPrefix = p.writtenPrefix, writtenContained = p.writtenContained,
            kanaContained = p.kanaContained, katakanaContained = p.katakanaContained,
            meaning = p.meaning, meaningPrefix = p.meaningPrefix, meaningWord = p.meaningWord
        ).executeAsOne().toInt()
    }

    override suspend fun getWordExamples(letter: String): List<JapaneseWord> {
        val entries = lettersQuery { getVocabExamplesForLetter(letter).executeAsList() }

        val wordIdList = entries.map { it.vocab_id }.toSet()
        val vocabSenses = getWordSenses(wordIdList).associateBy { it.wordId }

        return vocabQuery {
            entries.map { entry ->
                val sense = vocabSenses.getValue(entry.vocab_id)
                    .senseList.first()

                JapaneseWord(
                    id = entry.vocab_id,
                    reading = VocabReading(
                        kanjiReading = entry.kanji,
                        kanaReading = entry.kana,
                        furigana = entry.kanji?.let { resolveFurigana(it, entry.kana) }
                    ),
                    glossary = sense.glossary,
                    partOfSpeechList = emptyList()
                )
            }
        }
    }

    override suspend fun getWord(
        id: Long,
        kanjiReading: String?,
        kanaReading: String
    ): JapaneseWord? = vocabQuery {
        getWord(
            id = id,
            kanaReading = kanaReading,
            kanjiReading = kanjiReading
        )
    }

    override suspend fun findWords(
        id: Long?,
        kanjiReading: String?,
        kanaReading: String?
    ): List<JapaneseWord> = vocabQuery {
        val elements = findVocabElementsByIdOrReading(
            entryId = id ?: -1,
            kanjiReading = kanjiReading ?: "",
            kanaReading = kanaReading ?: ""
        ).executeAsList()

        elements.groupBy { it.entry_id }
            .filter { id == null || id == it.key }
            .mapNotNull { (wordId, elements) ->

                when {
                    kanjiReading != null && kanaReading != null -> {
                        getWord(
                            id = wordId,
                            kanaReading = kanaReading,
                            kanjiReading = kanjiReading
                        )
                    }

                    kanjiReading == null && kanaReading == null -> {
                        val element = elements.first()
                        getWord(
                            id = wordId,
                            kanaReading = element.reading.takeIf { element.isKana == 1L },
                            kanjiReading = element.reading.takeIf { element.isKana == 0L }
                        )
                    }

                    else -> {
                        val element = elements
                            .firstOrNull { it.reading == kanjiReading || it.reading == kanaReading }
                            ?: return@mapNotNull null
                        getWord(
                            id = wordId,
                            kanaReading = element.reading.takeIf { element.isKana == 1L },
                            kanjiReading = element.reading.takeIf { element.isKana == 0L }
                        )
                    }
                }
            }
    }

    override suspend fun getKanaWordsWithTextCount(text: String): Int = vocabQuery {
        getCountOfVocabReadingsWithText(text = text, includeKanjiReadings = false).executeAsOne()
            .toInt()
    }

    override suspend fun getKanaWords(
        char: String,
        limit: Int,
        offset: Int
    ): List<JapaneseWord> = vocabQuery {
        getVocabReadingsWithText(
            text = char,
            includeKanjiReadings = false,
            offset = offset.toLong(),
            limit = limit.toLong()
        )
            .executeAsList()
            .map { getWord(it.entry_id, it.reading, null)!! }
    }

    override suspend fun getSentencesWithTextCount(text: String): Int = vocabQuery {
        runCatching {
            getSentencesWithTextCount(text).executeAsOne().toInt()
        }.getOrElse {
            Logger.e(it.message ?: it.stackTraceToString())
            0
        }
    }

    override suspend fun getExampleSentences(
        text: String,
        entryId: Long?,
        limit: Int
    ): List<Sentence> = vocabQuery {
        val rows = when (entryId) {
            null -> getExampleSentences(text, limit.toLong())
                .executeAsList()
                .map { Triple(it.sentence, it.translation, it.furigana) }

            else -> getExampleSentencesOfEntry(text, entryId, limit.toLong())
                .executeAsList()
                .map { Triple(it.sentence, it.translation, it.furigana) }
                .ifEmpty {
                    // The example may be linked under another written form of the same word
                    getExampleSentencesOfEntryAnyReading(entryId, limit.toLong())
                        .executeAsList()
                        .map { Triple(it.sentence, it.translation, it.furigana) }
                }
        }
        rows.map { (value, translation, furigana) ->
            Sentence(value = value, translation = translation, furigana = furigana.parseAsFurigana())
        }
    }

    override suspend fun getSentencesWithText(
        text: String,
        offset: Int,
        limit: Int
    ): List<Sentence> = vocabQuery {
        val rows = runCatching {
            // TODO remove try catch after investigation
            getSentencesWithText(text = text, offset = offset.toLong(), limit = limit.toLong())
                .executeAsList()
        }.getOrElse {
            Logger.e(it.message ?: it.stackTraceToString())
            emptyList()
        }

        rows.map {
            Sentence(
                value = it.sentence,
                translation = it.translation,
                furigana = it.furigana.parseAsFurigana()
            )
        }
    }

    override suspend fun getAllSentences(): List<StoredSentence> = vocabQuery {
        getAllSentences().executeAsList().map {
            StoredSentence(it.tatoeba_id, it.sentence, it.translation, it.score, it.furigana)
        }
    }

    override suspend fun getSentence(tatoebaId: Long): SentenceWithId? = vocabQuery {
        getSentenceById(tatoebaId).executeAsOneOrNull()?.let {
            SentenceWithId(
                it.tatoeba_id,
                Sentence(it.sentence, it.translation, it.furigana.parseAsFurigana())
            )
        }
    }

    override suspend fun findEntryIdsByForms(kanji: Set<String>, kana: Set<String>): EntryIdsByForm = vocabQuery {
        fun Set<String>.lookup(query: (List<String>) -> List<Pair<Long, String>>) =
            chunked(300).flatMap(query).groupBy({ it.second }, { it.first }).mapValues { it.value.distinct().sorted() }
        EntryIdsByForm(
            byKanji = kanji.lookup { chunk ->
                getEntryIdsByKanjiReadings(chunk).executeAsList().map { it.entry_id to it.reading }
            },
            byKana = kana.lookup { chunk ->
                getEntryIdsByKanaReadings(chunk).executeAsList().map { it.entry_id to it.reading }
            }
        )
    }

    override suspend fun getWordSenses(idList: Set<Long>): List<VocabSenseGroup> = vocabQuery {
        idList.asSequence()
            .chunked(100)
            .flatMap { getVocabSensesWithDetails(it, DELIMITER).executeAsList() }
            .groupBy { it.entry_id }
            .map { (wordId, senseItems) ->
                VocabSenseGroup(
                    wordId = wordId,
                    senseList = senseItems.map {
                        VocabSenseGroup.Sense(
                            glossary = it.glosses!!.split(DELIMITER),
                            kanjiRestrictions = it.kanji_restrictions
                                ?.split(DELIMITER) ?: emptyList(),
                            kanaRestrictions = it.kana_restrictions
                                ?.split(DELIMITER) ?: emptyList()
                        )
                    }
                )
            }
    }

    override suspend fun getDetailedWord(id: Long): DetailedJapaneseWord? = vocabQuery {
        getDetailedWordInternal(id)
    }

    override suspend fun getImportDeckWordsCount(classification: String): Int = vocabQuery {
        getVocabDeckCardsCount(classification).executeAsOne().toInt()
    }

    override suspend fun getImportDeckWords(
        classification: String
    ): List<ImportDeckWord> = vocabQuery {
        getVocabDeckCards(classification)
            .executeAsList()
            .map {
                ImportDeckWord(
                    id = it.jmdict_seq,
                    kanji = it.kanji,
                    kana = it.kana,
                    meaning = it.definition
                )
            }
    }

    private fun VocabQueries.getDetailedWordInternal(id: Long): DetailedJapaneseWord? =
        getDetailedWordsInternal(listOf(id))[id]

    /**
     * Many words at once. The tables have no index on the entry, so each query reads one whole,
     * and asking word by word takes as many times longer as there are words.
     */
    private fun VocabQueries.getDetailedWordsInternal(ids: List<Long>): Map<Long, DetailedJapaneseWord> =
        ids.distinct().chunked(WORDS_PER_QUERY).flatMap { chunk ->
            val senses = getVocabSensesWithDetails(chunk, DELIMITER).executeAsList().groupBy { it.entry_id }
            val kanji = getVocabKanjiElementsWithDetails(chunk, DELIMITER).executeAsList().groupBy { it.entry_id }
            val kana = getVocabKanaElementsWithDetails(chunk, DELIMITER).executeAsList().groupBy { it.entry_id }
            chunk.mapNotNull { id ->
                toDetailedWord(id, senses[id].orEmpty(), kanji[id].orEmpty(), kana[id].orEmpty())
                    ?.let { id to it }
            }
        }.toMap()

    private fun VocabQueries.toDetailedWord(
        id: Long,
        senseElements: List<GetVocabSensesWithDetails>,
        kanjiElements: List<GetVocabKanjiElementsWithDetails>,
        kanaElements: List<GetVocabKanaElementsWithDetails>
    ): DetailedJapaneseWord? {
        if (senseElements.isEmpty() || (kanjiElements.isEmpty() && kanaElements.isEmpty())) {
            Logger.d("Not enough info about jmDictWord[$id]")
            return null
        }

        val kanaElementsWithReadings = kanaElements.associateWith {
            DetailedVocabReading(
                elementId = it.element_id,
                kanji = null,
                kana = it.reading,
                furigana = null,
                info = it.informations.parseAsVocabReadingInfoSet(),
                noKanji = it.no_kanji == 1L
            )
        }

        val kanjiReadings = kanjiElements.flatMap { kanjiElement ->
            val kanjiReadingInfo = kanjiElement.informations.parseAsVocabReadingInfoSet()

            val matchingKanaReadings = kanaElementsWithReadings.filter { (kanaElement, _) ->
                val restrictedKanji = kanaElement.restricted_kanji?.split(DELIMITER)
                    ?: emptyList()
                kanjiReadingInfo.contains(VocabReadingInfo.SearchOnlyKanjiForm) ||
                        restrictedKanji.isEmpty() ||
                        restrictedKanji.contains(kanjiElement.reading)
            }

            matchingKanaReadings.map { (kanaElement, kanaReading) ->
                val kanji = kanjiElement.reading
                val kana = kanaElement.reading
                DetailedVocabReading(
                    elementId = kanjiElement.element_id,
                    kanji = kanji,
                    kana = kana,
                    furigana = resolveFurigana(kanji, kana),
                    info = kanjiReadingInfo.plus(kanaReading.info),
                    noKanji = kanaReading.noKanji
                )
            }
        }

        val kanaReadings = kanaElementsWithReadings.values

        val allReadings = kanjiReadings.plus(kanaReadings).sortedWith(vocabReadingsComparator)

        val senseList = senseElements.map { senseElement ->
            val senseKanjiRestrictions = senseElement.kanji_restrictions?.split(DELIMITER)
                ?.toSet()
                ?: emptySet()

            val senseKanaRestrictions = senseElement.kana_restrictions?.split(DELIMITER)
                ?.toSet()
                ?: emptySet()

            val filteredReadings = allReadings.filter {
                val matchesKanjiRestrictions = senseKanjiRestrictions.isEmpty() ||
                        senseKanjiRestrictions.contains(it.kanji)

                val matchesKanaRestrictions = senseKanaRestrictions.isEmpty() ||
                        senseKanaRestrictions.contains(it.kana)

                matchesKanjiRestrictions && matchesKanaRestrictions
            }

            DetailedVocabSense(
                glossary = senseElement.glosses?.split(DELIMITER) ?: emptyList(),
                partOfSpeechList = senseElement.explanations?.split(DELIMITER) ?: emptyList(),
                readings = filteredReadings
            )
        }

        return DetailedJapaneseWord(
            id = id,
            senseList = senseList
        )
    }

    private fun VocabQueries.getWord(
        id: Long,
        kanaReading: String?,
        kanjiReading: String?,
    ): JapaneseWord? = getDetailedWordInternal(id)?.toWord(kanaReading, kanjiReading)

    private fun DetailedJapaneseWord.toWord(
        kanaReading: String?,
        kanjiReading: String?,
        /** Shows the sense closest to this English meaning rather than the first one that fits. */
        meaning: String? = null
    ): JapaneseWord? {
        val senses =
            if (meaning == null) senseList
            else senseList.sortedBy { sense -> sense.glossary.minOf { glossDistance(it, meaning) } }
        for (sense in senses) {

            for (reading in sense.readings) {

                val matchesKanjiConstraint = kanjiReading == null || reading.kanji == kanjiReading
                val matchesKanaConstraint = kanaReading == null || reading.kana == kanaReading
                val matches = matchesKanjiConstraint && matchesKanaConstraint

                if (matches) {
                    return JapaneseWord(
                        id = id,
                        reading = VocabReading(
                            kanjiReading = reading.kanji,
                            kanaReading = reading.kana,
                            furigana = reading.furigana
                        ),
                        glossary = sense.glossary,
                        partOfSpeechList = sense.partOfSpeechList
                    )
                }

            }

        }
        Logger.d("Word not found, id[$id], kanaReading[$kanaReading], kanjiReading[$kanjiReading]")
        return null
    }

    override suspend fun getWordReadings(kanjiReading: String): List<String> = vocabQuery {
        getKanaReadingsOfKanjiElement(kanjiReading).executeAsList()
    }

    override suspend fun getWordsReadAs(kana: String, limit: Int): List<JapaneseWord> = vocabQuery {
        getEntriesReadAs(kana, limit.toLong()).executeAsList()
            .mapNotNull { getWord(id = it, kanaReading = kana, kanjiReading = null) }
    }

    override suspend fun getRandomWordsWithPartOfSpeech(
        partOfSpeech: List<String>,
        limit: Int
    ): List<JapaneseWord> = vocabQuery {
        if (partOfSpeech.isEmpty()) return@vocabQuery emptyList()
        getRandomEntriesWithPartOfSpeech(partOfSpeech, limit.toLong()).executeAsList()
            .mapNotNull { id ->
                val element = findVocabElementsByIdOrReading(id, "", "").executeAsList().firstOrNull()
                    ?: return@mapNotNull null
                getWord(
                    id = id,
                    kanaReading = element.reading.takeIf { element.isKana == 1L },
                    kanjiReading = element.reading.takeIf { element.isKana == 0L }
                )
            }
    }

    override suspend fun getAlignedFurigana(
        kanjiReading: String,
        kanaReading: String
    ): FuriganaString {
        deferredDatabase.await()
        return readingAligner.align(kanjiReading, kanaReading)
    }

    override suspend fun getReadingOrigins(furigana: FuriganaString): List<ReadingOrigin?> {
        deferredDatabase.await()
        return readingClassifier.classify(furigana.compounds)
    }

    /** The dictionary's furigana, or furigana worked out if it has none with an annotated part. */
    private fun VocabQueries.resolveFurigana(kanji: String, kana: String): FuriganaString? {
        val dictionaryFurigana = searchFurigana(kanji, kana).executeAsOneOrNull()?.parseAsFurigana()
        return when {
            dictionaryFurigana?.compounds?.any { it.annotation != null } == true -> dictionaryFurigana
            kanji.hasCharactersToRead() -> readingAligner.align(kanji, kana)
            else -> dictionaryFurigana
        }
    }

    private fun String.parseAsFurigana(): FuriganaString = FuriganaDBEntityCreator
        .fromJsonString(this)
        .map { FuriganaStringCompound(it.text, it.annotation) }
        .let { FuriganaString(it) }

    private fun String?.parseAsVocabReadingInfoSet(): Set<VocabReadingInfo> {
        return this?.split(DELIMITER)
            ?.map { jmDictInfoValue ->
                VocabReadingInfo.entries.firstOrNull { it.jmDictValue == jmDictInfoValue }
                    ?: error("No info with value[$jmDictInfoValue]")
            }
            ?.toSet()
            ?: emptySet()
    }

    companion object {

        private const val DELIMITER = "|||"

        private val readingInfoSetWithLowerPriority = setOf(
            VocabReadingInfo.IrregularKanaUsage,
            VocabReadingInfo.IrregularKanjiUsage,
            VocabReadingInfo.OutdatedKana,
            VocabReadingInfo.OutdatedKanji,
            VocabReadingInfo.SearchOnlyKanaForm,
            VocabReadingInfo.SearchOnlyKanjiForm,
            VocabReadingInfo.RarelyUsedKanjiForm,
            VocabReadingInfo.RarelyUsedKanaForm
        )

        // asc order -> false - 0, true - 1
        private val vocabReadingsComparator = compareBy<DetailedVocabReading>(
            { it.noKanji },
            { it.kanji == null || it.info.intersect(readingInfoSetWithLowerPriority).isNotEmpty() },
            { it.elementId }
        )

    }

}


private class SearchSqlParameters(
    val written: String,
    val kana: String,
    val katakana: String,
    val kanaPrefix: String,
    val katakanaPrefix: String,
    val writtenPrefix: String,
    val writtenContained: String,
    val kanaContained: String,
    val katakanaContained: String,
    val meaning: String,
    val meaningPrefix: String,
    val meaningWord: String,
    val meaningWithNote: String,
    val toMeaning: String,
    val toMeaningWithNote: String,
    val meaningWholeWord: String
)

private const val WORDS_PER_QUERY = 200

/** Shorter readings are inside too many words to be worth listing. */
private const val MIN_CONTAINED_KANA = 2

/** How far an English gloss is from [meaning]: 0 for just it, as searchVocabEntries has it. */
internal fun glossDistance(gloss: String, meaning: String): Int {
    val bare = gloss.substringBefore(" (").removePrefix("to ")
    return when {
        bare.equals(meaning.removePrefix("to "), ignoreCase = true) -> 0
        " $gloss ".contains(" $meaning ", ignoreCase = true) -> 1
        " $gloss".contains(" $meaning", ignoreCase = true) -> 2
        else -> 3
    }
}

/** Escapes what LIKE treats as wildcards, for use with ESCAPE '\'. */
private fun String.escapedForLike(): String =
    replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

private fun WordSearchQuery.toSqlParameters(): SearchSqlParameters {
    val katakana = kana.hiraganaToKatakanaText()
    return SearchSqlParameters(
        written = written,
        kana = kana,
        katakana = if (kana.isEmpty()) "" else katakana,
        kanaPrefix = kana.escapedForLike() + "%",
        katakanaPrefix = katakana.escapedForLike() + "%",
        writtenPrefix = written.escapedForLike() + "%",
        writtenContained = if (containedInWritten) "%" + written.escapedForLike() + "%" else "",
        kanaContained = if (kana.length < MIN_CONTAINED_KANA) "" else "%" + kana.escapedForLike() + "%",
        katakanaContained = if (kana.length < MIN_CONTAINED_KANA) "" else "%" + katakana.escapedForLike() + "%",
        meaning = meaning,
        meaningPrefix = meaning.escapedForLike() + "%",
        meaningWord = "% " + meaning.escapedForLike() + "%",
        meaningWithNote = meaning.escapedForLike() + " (%",
        toMeaning = "to $meaning",
        toMeaningWithNote = "to " + meaning.escapedForLike() + " (%",
        meaningWholeWord = "% " + meaning.escapedForLike() + " %"
    )
}
