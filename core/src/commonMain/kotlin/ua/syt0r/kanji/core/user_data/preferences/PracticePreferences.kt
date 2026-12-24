package ua.syt0r.kanji.core.user_data.preferences

import androidx.compose.ui.text.intl.Locale
import ua.syt0r.kanji.core.mixed_review.MixedReviewMode
import ua.syt0r.kanji.core.suspended_property.BooleanSuspendedPropertyType
import ua.syt0r.kanji.core.suspended_property.EnumSuspendedPropertyType.Companion.enumSuspendedPropertyType
import ua.syt0r.kanji.core.suspended_property.SuspendedProperty
import ua.syt0r.kanji.core.suspended_property.SuspendedPropertyCreatorScope
import ua.syt0r.kanji.core.suspended_property.jsonPojoSuspendedPropertyType

class PracticePreferences(
    suspendedPropertyCreatorScope: SuspendedPropertyCreatorScope,
    private val isSystemLanguageJapanese: Boolean = Locale.current.language == "ja"
) : PreferencesContract.PracticePreferences,
    SuspendedPropertyCreatorScope by suspendedPropertyCreatorScope {

    override val shuffle: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "shuffle",
        initialValue = { true }
    )

    override val newCardsOrder: SuspendedProperty<PreferencesNewCardsOrder> = createProperty(
        type = enumSuspendedPropertyType<PreferencesNewCardsOrder>(),
        key = "new_cards_order",
        initialValue = { PreferencesNewCardsOrder.First }
    )

    override val noTranslationLayout: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "no_trans_layout_enabled",
        initialValue = { isSystemLanguageJapanese }
    )

    override val leftHandMode: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "left_handed_mode",
        initialValue = { false }
    )

    override val altStrokeEvaluator: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "use_alt_stroke_evaluator",
        initialValue = { false }
    )

    override val kanaAutoPlay: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "practice_kana_auto_play",
        initialValue = { true }
    )

    override val highlightRadicals: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "highlight_radicals",
        initialValue = { true }
    )

    override val writingInputMethod = createProperty(
        type = enumSuspendedPropertyType<PreferencesLetterPracticeWritingInputMode>(),
        key = "writing_input_method",
        initialValue = { PreferencesLetterPracticeWritingInputMode.Stroke }
    )

    override val writingRomajiInsteadOfKanaWords: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "writing_kana_words_romaji",
        initialValue = { true }
    )

    override val readingRomajiFuriganaForKanaWords: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "reading_kana_words_romaji",
        initialValue = { true }
    )

    override val vocabFlashcardMeaningInFront: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "vocab_flashcard_meaning_in_front",
        initialValue = { false }
    )

    override val vocabReadingPickerShowMeaning: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "vocab_show_meaning",
        initialValue = { true }
    )

    override val vocabReadingPickerTypedDeckIds: SuspendedProperty<Set<Long>> = createProperty(
        type = jsonPojoSuspendedPropertyType(),
        key = "vocab_reading_typed_deck_ids",
        initialValue = { emptySet() }
    )

    override val vocabWritingShowKanaReading: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "vocab_writing_show_kana_reading",
        initialValue = { false }
    )

    override val vocabFlashcardFront: SuspendedProperty<Set<String>> = createProperty(
        type = jsonPojoSuspendedPropertyType(),
        key = "vocab_flashcard_front",
        initialValue = { emptySet() }
    )

    override val vocabFlashcardBack: SuspendedProperty<Set<String>> = createProperty(
        type = jsonPojoSuspendedPropertyType(),
        key = "vocab_flashcard_back",
        initialValue = { emptySet() }
    )

    override val vocabMeaningQuizQuestion: SuspendedProperty<Set<String>> = createProperty(
        type = jsonPojoSuspendedPropertyType(),
        key = "vocab_meaning_quiz_question",
        initialValue = { emptySet() }
    )

    override val vocabReverseQuizQuestion: SuspendedProperty<Set<String>> = createProperty(
        type = jsonPojoSuspendedPropertyType(),
        key = "vocab_reverse_quiz_question",
        initialValue = { emptySet() }
    )

    override val vocabWritingQuestion: SuspendedProperty<Set<String>> = createProperty(
        type = jsonPojoSuspendedPropertyType(),
        key = "vocab_writing_question",
        initialValue = { emptySet() }
    )

    override val vocabSentenceFurigana: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "vocab_sentence_furigana",
        initialValue = { true }
    )

    override val vocabAutoPlayAudio: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "vocab_auto_play_audio",
        initialValue = { false }
    )

    override val cardTypefaceMode: SuspendedProperty<PreferencesCardTypefaceMode> = createProperty(
        type = enumSuspendedPropertyType<PreferencesCardTypefaceMode>(),
        key = CARD_TYPEFACE_MODE_KEY,
        initialValue = { PreferencesCardTypefaceMode.Off }
    )

    /**
     * The on/off switch [cardTypefaceMode] replaced. Never read: it is only here so that restoring
     * an older backup brings its value in, for [VaryTypefaceDataMigration] to turn into a mode.
     */
    @Suppress("unused")
    private val legacyVaryCardTypeface: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = LEGACY_VARY_CARD_TYPEFACE_KEY,
        initialValue = { false }
    )

    override val expandNotesByDefault: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "expand_notes_by_default",
        initialValue = { false }
    )

    override val onReadingsInKatakana: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "on_readings_katakana",
        initialValue = { false }
    )

    override val showAskedReadingKind: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "show_asked_reading_kind",
        initialValue = { true }
    )

    override val typedRecallKnown: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "typed_recall_known",
        initialValue = { false }
    )

    override val narrowOptionsDelay: SuspendedProperty<PreferencesNarrowOptionsDelay> = createProperty(
        type = enumSuspendedPropertyType<PreferencesNarrowOptionsDelay>(),
        key = "narrow_options_delay",
        initialValue = { PreferencesNarrowOptionsDelay.Off }
    )

    override val mixedReviewSize: SuspendedProperty<PreferencesMixedReviewSize> = createProperty(
        type = enumSuspendedPropertyType<PreferencesMixedReviewSize>(),
        key = "mixed_review_size",
        initialValue = { PreferencesMixedReviewSize.Twenty }
    )

    override val mixedReviewTypes: SuspendedProperty<Set<String>> = createProperty(
        type = jsonPojoSuspendedPropertyType(),
        key = "mixed_review_types",
        initialValue = { MixedReviewMode.entries.map { it.name }.toSet() }
    )

    override val showPitchAccent: SuspendedProperty<Boolean> = createProperty(
        type = BooleanSuspendedPropertyType,
        key = "show_pitch_accent",
        initialValue = { true }
    )

    companion object {
        const val CARD_TYPEFACE_MODE_KEY = "card_typeface_mode"
        const val LEGACY_VARY_CARD_TYPEFACE_KEY = "vary_card_typeface"
    }

}
