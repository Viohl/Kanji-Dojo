import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import ua.syt0r.kanji.core.srs.DailyLimitConfiguration
import ua.syt0r.kanji.core.srs.DefaultPracticeLimit
import ua.syt0r.kanji.core.srs.PracticeLimit
import ua.syt0r.kanji.core.srs.SrsPracticeType
import ua.syt0r.kanji.core.srs.VocabDeckSettings
import ua.syt0r.kanji.core.srs.VocabPracticeType
import ua.syt0r.kanji.core.srs.withEveryPracticeType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VocabDeckSettingsTest {

    @Test
    fun theNewPracticeTypesHaveTheNumbersFromTheBrief() {
        assertEquals(13L, SrsPracticeType.VocabMeaningQuiz.value)
        assertEquals(14L, SrsPracticeType.VocabReverseQuiz.value)
        // The existing ones never change
        assertEquals(listOf(0L, 1L, 10L, 11L, 12L), SrsPracticeType.entries.take(5).map { it.value })
        assertTrue(VocabPracticeType.srsPracticeTypeValues.containsAll(listOf(13L, 14L)))
    }

    @Test
    fun quizzesAreOffByDefaultAndTheOriginalModesAlwaysOn() {
        val settings = VocabDeckSettings()
        assertFalse(settings.isEnabled(VocabPracticeType.MeaningQuiz))
        assertFalse(settings.isEnabled(VocabPracticeType.ReverseQuiz))
        assertFalse(settings.meaningQuizFurigana)
        assertTrue(settings.isEnabled(VocabPracticeType.Flashcard))
        assertTrue(settings.isEnabled(VocabPracticeType.ReadingPicker))
        assertTrue(settings.isEnabled(VocabPracticeType.Writing))
    }

    @Test
    fun settingsSurviveJsonAndTolerateMissingFields() {
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
        val saved = mapOf(3L to VocabDeckSettings(meaningQuizEnabled = true, meaningQuizFurigana = true))
        val decoded = json.decodeFromString<Map<Long, VocabDeckSettings>>(json.encodeToString(saved))
        assertEquals(saved, decoded)
        assertEquals(
            VocabDeckSettings(reverseQuizEnabled = true),
            json.decodeFromString<VocabDeckSettings>("""{"reverseQuizEnabled":true,"later":1}""")
        )
    }

    @Test
    fun limitsSavedBeforeTheQuizzesGetDefaultsForThem() {
        val old = Json.decodeFromString<DailyLimitConfiguration>(
            """{"isVocabLimitCombined":false,"vocabSeparatedLimit":{"Flashcard":{"new":9,"due":99},"ReadingPicker":{"new":1,"due":2},"Writing":{"new":3,"due":4}}}"""
        ).withEveryPracticeType()
        assertEquals(PracticeLimit(9, 99), old.vocabSeparatedLimit.getValue(VocabPracticeType.Flashcard))
        assertEquals(DefaultPracticeLimit, old.vocabSeparatedLimit.getValue(VocabPracticeType.MeaningQuiz))
        assertEquals(DefaultPracticeLimit, old.vocabSeparatedLimit.getValue(VocabPracticeType.ReverseQuiz))
    }
}
