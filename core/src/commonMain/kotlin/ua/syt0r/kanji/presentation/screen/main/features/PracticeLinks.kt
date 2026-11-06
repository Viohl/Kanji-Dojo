package ua.syt0r.kanji.presentation.screen.main.features

import ua.syt0r.kanji.core.srs.LetterPracticeType
import ua.syt0r.kanji.core.srs.VocabPracticeType
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.core.widget.DueSummaryProvider
import ua.syt0r.kanji.presentation.common.ScreenLetterPracticeType
import ua.syt0r.kanji.presentation.common.ScreenVocabPracticeType
import ua.syt0r.kanji.presentation.screen.main.MainDestination
import ua.syt0r.kanji.presentation.screen.main.screen.deck_details.data.DeckDetailsScreenConfiguration
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.general_dashboard.StudyTarget
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.data.LetterPracticeScreenConfiguration
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeScreenConfiguration

/** What a widget tap, app shortcut or pinned shortcut asks the app to start. */
sealed interface PracticeLink {

    /** A due-only review across all decks; [target] null is the first practice type with any due. */
    data class Due(val target: StudyTarget?) : PracticeLink

    /** Today's graded sentences. */
    data object Sentences : PracticeLink

    /** A deck's practice, in the practice type its dashboard is set to. */
    data class Deck(val isLetterDeck: Boolean, val deckId: Long) : PracticeLink

}

/** The `kanji-dojo://practice/...` links used by the widget and shortcuts. */
object PracticeLinks {

    const val Prefix = "kanji-dojo://practice/"
    private const val DuePath = Prefix + "due"
    private const val DeckPath = Prefix + "deck"
    private const val SentencesPath = Prefix + "sentences"

    fun toUri(link: PracticeLink): String = when (link) {
        is PracticeLink.Due -> link.target?.let { "$DuePath?target=${it.name}" } ?: DuePath
        PracticeLink.Sentences -> SentencesPath
        is PracticeLink.Deck -> {
            "$DeckPath?kind=${if (link.isLetterDeck) "letter" else "vocab"}&id=${link.deckId}"
        }
    }

    fun parse(uri: String): PracticeLink? {
        if (!uri.startsWith(Prefix)) return null
        val path = uri.substringBefore('?')
        val params = uri.substringAfter('?', "").split('&')
            .filter { it.contains('=') }
            .associate { it.substringBefore('=') to it.substringAfter('=') }

        return when (path) {
            DuePath -> {
                val name = params["target"]
                val target = name?.let { n -> StudyTarget.entries.find { it.name == n } }
                // An unknown target is a broken link, not "any"
                if (name != null && target == null) null else PracticeLink.Due(target)
            }

            SentencesPath -> PracticeLink.Sentences

            DeckPath -> {
                val isLetter = when (params["kind"]) {
                    "letter" -> true
                    "vocab" -> false
                    else -> return null
                }
                val id = params["id"]?.toLongOrNull() ?: return null
                PracticeLink.Deck(isLetter, id)
            }

            else -> null
        }
    }

}

/** Turns a [PracticeLink] into the screen to open; null when there is nothing to open. */
class PracticeLinkResolver(
    private val provider: DueSummaryProvider,
    private val appPreferences: PreferencesContract.AppPreferences
) {

    suspend fun resolve(uri: String): MainDestination? {
        return when (val link = PracticeLinks.parse(uri) ?: return null) {
            is PracticeLink.Due -> resolveDue(link.target)
            is PracticeLink.Deck -> resolveDeck(link)
            PracticeLink.Sentences ->
                MainDestination.SentencePractice.takeIf { provider.sentencePlan().let { it.dueCount + it.newCount > 0 } }
        }
    }

    private suspend fun resolveDue(target: StudyTarget?): MainDestination? {
        val candidates = if (target != null) listOf(target) else provider.shownTargets()
        candidates.forEach {
            val cards = provider.dueCards(it)
            if (cards.isEmpty()) return@forEach
            return when (val type = it.practiceType) {
                is LetterPracticeType -> MainDestination.LetterPractice(
                    LetterPracticeScreenConfiguration(
                        cards = cards.filterIsInstance<LetterPracticeScreenConfiguration.Card>(),
                        practiceType = ScreenLetterPracticeType.from(type)
                    )
                )

                is VocabPracticeType -> MainDestination.VocabPractice(
                    VocabPracticeScreenConfiguration(
                        cards = cards.filterIsInstance<VocabPracticeScreenConfiguration.Card>(),
                        practiceType = ScreenVocabPracticeType.from(type)
                    )
                )
            }
        }
        return null
    }

    /** Falls back to the deck's details when nothing is left to review in it today. */
    private suspend fun resolveDeck(link: PracticeLink.Deck): MainDestination? {
        return if (link.isLetterDeck) {
            val type = ScreenLetterPracticeType.from(appPreferences.letterDashboardPracticeType.get())
            val cards = provider.deckCards(true, link.deckId, type.dataType)
                .filterIsInstance<LetterPracticeScreenConfiguration.Card>()
            if (cards.isEmpty()) {
                MainDestination.DeckDetails(DeckDetailsScreenConfiguration.LetterDeck(link.deckId))
            } else {
                MainDestination.LetterPractice(LetterPracticeScreenConfiguration(cards = cards, practiceType = type))
            }
        } else {
            val type = ScreenVocabPracticeType.from(appPreferences.vocabDashboardPracticeType.get())
            val cards = provider.deckCards(false, link.deckId, type.dataType)
                .filterIsInstance<VocabPracticeScreenConfiguration.Card>()
            if (cards.isEmpty()) {
                MainDestination.DeckDetails(DeckDetailsScreenConfiguration.VocabDeck(link.deckId))
            } else {
                MainDestination.VocabPractice(VocabPracticeScreenConfiguration(cards = cards, practiceType = type))
            }
        }
    }

}
