package ua.syt0r.kanji.presentation.screen.main.screen.info

import androidx.compose.ui.graphics.Path
import kotlinx.serialization.Serializable
import ua.syt0r.kanji.core.app_data.Sentence
import ua.syt0r.kanji.core.app_data.data.DetailedJapaneseWord
import ua.syt0r.kanji.core.app_data.data.DetailedVocabReading
import ua.syt0r.kanji.core.app_data.data.JapaneseWord
import ua.syt0r.kanji.core.japanese.CharacterClassification
import ua.syt0r.kanji.core.japanese.KanaReading
import ua.syt0r.kanji.core.notes.NoteTarget
import ua.syt0r.kanji.core.srs.SrsPracticeType
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardStatus
import kotlinx.datetime.LocalDate
import kotlin.time.Duration
import ua.syt0r.kanji.presentation.common.Paginateable
import ua.syt0r.kanji.presentation.common.ui.kanji.KanjiRadicalsSectionData

@Serializable
sealed interface InfoScreenData {

    @Serializable
    data class Letter(
        val letter: String
    ) : InfoScreenData

    @Serializable
    data class Vocab(
        val id: Long?,
        val kanjiReading: String?,
        val kanaReading: String?
    ) : InfoScreenData

}

/** Note key for a word referenced from a deck card (dictionary ID, else readings). */
fun InfoScreenData.Vocab.toNoteTarget(): NoteTarget =
    NoteTarget.word(id, kanjiReading, kanaReading.orEmpty())

fun JapaneseWord.toInfoScreenData() = InfoScreenData.Vocab(
    id = id,
    kanjiReading = reading.kanjiReading,
    kanaReading = reading.kanaReading
)

/** A word on a letter's screen. [kanjiReading] is the letter's reading it uses, if that could be told. */
data class LetterVocabItem(
    val word: JapaneseWord,
    val kanjiReading: String? = null
)

data class CardHistory(
    val practiceType: SrsPracticeType,
    val status: FsrsCardStatus?,
    val dueDate: LocalDate?,
    val lapses: Int,
    val reviewCount: Long,
    /** Hard, Good and Easy count as passes; null with no reviews. */
    val passRatePercent: Int?,
    /** Newest first */
    val recentReviews: List<RecentReview>
)

data class RecentReview(
    val date: LocalDate,
    val grade: Int,
    val answerTime: Duration
)

data class ItemDeckLink(
    val id: Long,
    val name: String,
    val isLetterDeck: Boolean
)

data class ItemHistoryData(
    val cards: List<CardHistory>,
    val decks: List<ItemDeckLink>
)

sealed interface LetterInfoData {

    val character: String
    val strokes: List<Path>

    val vocab: Paginateable<LetterVocabItem>
    val sentences: Paginateable<Sentence>
    val history: ItemHistoryData

    data class Kana(
        override val character: String,
        override val strokes: List<Path>,
        val kanaSystem: CharacterClassification.Kana,
        val reading: KanaReading,
        override val vocab: Paginateable<LetterVocabItem>,
        override val sentences: Paginateable<Sentence>,
        override val history: ItemHistoryData
    ) : LetterInfoData

    data class Kanji(
        override val character: String,
        override val strokes: List<Path>,
        val on: List<String>,
        val kun: List<String>,
        val meanings: List<String>,
        val grade: Int?,
        val jlptLevel: Int?,
        val frequency: Int?,
        val radicalsSectionData: KanjiRadicalsSectionData,
        val displayRadicals: List<String>,
        val lookalikes: List<String>,
        override val vocab: Paginateable<LetterVocabItem>,
        override val sentences: Paginateable<Sentence>,
        override val history: ItemHistoryData
    ) : LetterInfoData

}

data class VocabInfoData(
    val word: JapaneseWord,
    val senseList: List<Sense>,
    val detailedJapaneseWord: DetailedJapaneseWord,
    val sentences: Paginateable<Sentence>,
    val noteTarget: NoteTarget,
    val history: ItemHistoryData
) {

    data class Sense(
        val glossary: String,
        val otherReadings: List<DetailedVocabReading>,
        val pos: String?
    )

}
