package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case

import androidx.compose.runtime.mutableStateOf
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeConfigurationCardsSelectorState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.VocabPracticeScreenContract.ScreenState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeConfiguration
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeScreenConfiguration
import kotlin.time.Duration.Companion.seconds

/** The options of a vocab practice as last saved, before the learner changes any. */
interface GetVocabPracticeConfigurationUseCase {
    suspend operator fun invoke(configuration: VocabPracticeScreenConfiguration): ScreenState.Configuration
}

class DefaultGetVocabPracticeConfigurationUseCase(
    private val practicePreferences: PreferencesContract.PracticePreferences
) : GetVocabPracticeConfigurationUseCase {

    override suspend fun invoke(configuration: VocabPracticeScreenConfiguration): ScreenState.Configuration {
        val selectorState = PracticeConfigurationCardsSelectorState(
            cardsCount = configuration.cards.size,
            shuffle = mutableStateOf(practicePreferences.shuffle.get()),
            newCardsOrder = mutableStateOf(practicePreferences.newCardsOrder.get())
        )

        val sessionDeckIds = configuration.cards.map { it.deckId }.toSet()
        val typedDeckIds = practicePreferences.vocabReadingPickerTypedDeckIds.get()

        return ScreenState.Configuration(
            practiceType = configuration.practiceType,
            cardsSelectorState = selectorState,
            flashcard = VocabPracticeConfiguration.Flashcard(
                translationInFront = mutableStateOf(
                    practicePreferences.vocabFlashcardMeaningInFront.get()
                )
            ),
            readingPicker = VocabPracticeConfiguration.ReadingPicker(
                showMeaning = mutableStateOf(
                    practicePreferences.vocabReadingPickerShowMeaning.get()
                ),
                typing = mutableStateOf(
                    VocabPracticeConfiguration.ReadingPicker
                        .initialChoice(sessionDeckIds, typedDeckIds)
                ),
                sessionDeckIds = sessionDeckIds,
                savedTypedDeckIds = typedDeckIds,
                typedRecallKnown = practicePreferences.typedRecallKnown.get(),
                narrowOptionsAfter = practicePreferences.narrowOptionsDelay.get().seconds?.seconds
            ),
            writing = VocabPracticeConfiguration.Writing(
                showKanaReading = mutableStateOf(
                    practicePreferences.vocabWritingShowKanaReading.get()
                )
            )
        )
    }

}
