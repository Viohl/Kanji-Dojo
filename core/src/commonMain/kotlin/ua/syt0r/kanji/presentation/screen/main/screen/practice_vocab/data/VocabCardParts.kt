package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data

import ua.syt0r.kanji.presentation.common.resources.string.StringResolveScope
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.DisplayableEnum

/** What a word card can show on one of its sides. The names are saved in the preferences. */
enum class VocabCardPart(
    override val titleResolver: StringResolveScope<String>
) : DisplayableEnum {
    Word({ vocabCardSides.word }),
    Kana({ vocabCardSides.kana }),
    Romaji({ vocabCardSides.romaji }),
    Meaning({ vocabCardSides.meaning })
}

/**
 * A side of a word card whose parts can be chosen, for each kind of practice. The idea of choosing
 * what a question shows comes from Benkyou Shiro. The answers of a quiz and the reading picker's
 * question aren't here: showing anything else there would answer the question or change what it asks.
 */
enum class VocabCardSide(
    /** In the order they are offered. */
    val choices: List<VocabCardPart>,
    val default: Set<VocabCardPart>
) {
    FlashcardFront(
        choices = VocabCardPart.entries,
        default = setOf(VocabCardPart.Word)
    ),

    /** What revealing adds: the front stays on show. */
    FlashcardBack(
        choices = VocabCardPart.entries,
        default = setOf(VocabCardPart.Word, VocabCardPart.Kana, VocabCardPart.Meaning)
    ),
    MeaningQuizQuestion(
        choices = listOf(VocabCardPart.Word, VocabCardPart.Kana, VocabCardPart.Romaji),
        default = setOf(VocabCardPart.Word)
    ),
    ReverseQuizQuestion(
        choices = listOf(VocabCardPart.Meaning, VocabCardPart.Kana, VocabCardPart.Romaji),
        default = setOf(VocabCardPart.Meaning, VocabCardPart.Kana)
    ),
    WritingQuestion(
        choices = listOf(VocabCardPart.Meaning, VocabCardPart.Kana, VocabCardPart.Romaji),
        default = setOf(VocabCardPart.Meaning)
    );

    /**
     * The parts [saved] by name. Nothing usable, as before the first choice, gives [initial], which
     * carries over the switch the choice replaced.
     */
    fun read(saved: Set<String>, initial: Set<VocabCardPart> = default): Set<VocabCardPart> =
        choices.filter { it.name in saved }.toSet().ifEmpty { initial }

    /** [selected] with [part] added or taken off. A side never ends up empty: its last part stays. */
    fun toggled(selected: Set<VocabCardPart>, part: VocabCardPart): Set<VocabCardPart> = when {
        part !in selected -> selected + part
        selected.size > 1 -> selected - part
        else -> selected
    }

}

fun Set<VocabCardPart>.toSavedNames(): Set<String> = map { it.name }.toSet()
