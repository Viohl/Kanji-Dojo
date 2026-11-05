package ua.syt0r.kanji.core.widget

import ua.syt0r.kanji.presentation.screen.main.features.PracticeLink
import ua.syt0r.kanji.presentation.screen.main.features.PracticeLinks
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PracticeLinksTest {

    @Test
    fun deckLinkRoundTrips() {
        listOf(true, false).forEach {
            val link = PracticeLink.Deck(it, 42)
            assertEquals(link, PracticeLinks.parse(PracticeLinks.toUri(link)))
        }
    }

    @Test
    fun dueLinkWithoutTargetRoundTrips() {
        val link = PracticeLink.Due(null)
        assertEquals(link, PracticeLinks.parse(PracticeLinks.toUri(link)))
    }

    @Test
    fun brokenLinksAreRejected() {
        assertNull(PracticeLinks.parse("kanji-dojo://practice/due?target=Nope"))
        assertNull(PracticeLinks.parse("kanji-dojo://practice/deck?kind=letter"))
        assertNull(PracticeLinks.parse("https://example.com"))
    }

}
